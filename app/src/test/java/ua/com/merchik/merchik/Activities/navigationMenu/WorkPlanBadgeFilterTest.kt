package ua.com.merchik.merchik.Activities.navigationMenu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.SelectedMode
import ua.com.merchik.merchik.dataLayer.common.filterAndSortDataItems
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.TextField
import ua.com.merchik.merchik.features.main.DBViewModels.forPlanBadge
import ua.com.merchik.merchik.features.main.DBViewModels.preparePlanStatus
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.ItemFilter
import ua.com.merchik.merchik.features.main.Main.RangeDate
import java.time.LocalDate
import java.time.ZoneOffset

class WorkPlanBadgeFilterTest {
    private val today = LocalDate.of(2026, 12, 21)
    private val defaults = Filters(
        rangeDataByKey = RangeDate("dt", today.minusDays(1), today.plusDays(1), enabled = true),
        searchText = "store",
        selectedMode = SelectedMode.ONLY_SELECTED,
        items = listOf("status", "user_id", "addr_txt", "client_txt", "pause_work_state").map { key ->
            val values = if (key == "status") emptyList() else listOf("1")
            ItemFilter(key, WpDataDB::class, modeUI = ModeUI.MULTI_SELECT,
                titleContext = "", subTitleContext = "", leftField = key, rightField = key,
                rightValuesRaw = values, rightValuesUI = values, enabled = true)
        }
    )
    private val visits = listOf(
        visit(1, 0), visit(2, 1), visit(3, 2), visit(4, 3),
        visit(5, 1, user = 2), visit(6, 0, user = 14041),
        visit(7, 0, day = today.minusDays(1)), visit(8, 1, day = today.plusDays(1)),
        visit(9, 1, day = today.plusDays(2)), visit(10, 1, title = "other"),
        visit(11, 0, address = 2)
    )

    @Test fun totalKeepsSearchDatesAndOtherFilters() {
        assertEquals(listOf(1L, 2L, 3L, 4L, 7L, 8L), visible(WorkPlanTarget.ALL))
        val completed = defaults.forPlanBadge(WorkPlanTarget.COMPLETED)
        assertEquals(defaults, completed.forPlanBadge(WorkPlanTarget.ALL))
    }

    @Test fun hidingTheDateOnTheCardDoesNotChangeThePeriod() {
        val hiddenDates = visits.map { row -> row.copy(fields = row.fields.filterNot { it.key == "dt" }) }
        assertEquals(listOf(1L, 2L, 3L, 4L, 7L, 8L), visible(WorkPlanTarget.ALL, hiddenDates))
    }

    @Test fun completedAndRemainingSplitTheFilteredPeriodByReportStatus() {
        assertEquals(listOf(2L, 8L), visible(WorkPlanTarget.COMPLETED))
        assertEquals(listOf(1L, 3L, 4L, 7L), visible(WorkPlanTarget.REMAINING))
    }

    @Test fun drawerCountsOnlyFilteredVisitsAndDoesNotReuseAnotherUsersPlan() {
        val visibleIds = visible(WorkPlanTarget.ALL)
        val filtered = visits.filter { it.stableId in visibleIds }
        val header = visit(12, 1).copy(rawObj = emptyList())
        WorkPlanDrawer.publish(1, filtered + header, defaults, automaticDates = false)
        val plan = requireNotNull(WorkPlanDrawer.forUser(1))
        assertEquals(listOf("33%", "2", "6"), plan.counts.badges().map { it.text })
        assertEquals(null, WorkPlanDrawer.forUser(2))
        WorkPlanDrawer.publish(1, emptyList(), defaults, automaticDates = false)
        assertEquals(PlanCounts(0, 0), WorkPlanDrawer.forUser(1)?.counts)
    }

    @Test fun noWorkTodayDoesNotZeroOutTheSelectedPeriod() {
        val otherDays = visits.filter { it.stableId == 7L || it.stableId == 8L }
        WorkPlanDrawer.publish(1, otherDays, defaults, automaticDates = true)
        assertEquals(listOf("50%", "1", "2"), WorkPlanDrawer.forUser(1)?.counts?.badges()?.map { it.text })
    }

    @Test fun finishingWorkDoesNotMeanTheReportWasPosted() {
        val rows = listOf(
            WpDataDB(),
            WpDataDB().apply { visit_start_dt = 1L },
            WpDataDB().apply { visit_start_dt = 1L; visit_end_dt = 2L },
            WpDataDB().apply { visit_start_dt = 1L; visit_end_dt = 2L; status = 1 }
        ).mapIndexed { index, row ->
            row.preparePlanStatus()
            visit(index.toLong(), row.status)
        }
        assertEquals(listOf(0L, 1L, 2L), visible(WorkPlanTarget.REMAINING, rows))
        assertEquals(listOf(3L), visible(WorkPlanTarget.COMPLETED, rows))
    }

    @Test fun noReportsDoesNotClearTheCompletedFilter() {
        assertEquals(emptyList<Long>(), visible(WorkPlanTarget.COMPLETED, listOf(visit(1, 3))))
        assertEquals(emptyList<Long>(), visible(WorkPlanTarget.REMAINING, listOf(visit(1, 1))))
    }

    @Test fun regularTabsDoNotReceiveTheBadgeFilter() {
        assertSame(defaults, defaults.forPlanBadge(WorkPlanTarget.PLAN))
        assertSame(defaults, defaults.forPlanBadge(WorkPlanTarget.ADDITIONAL))
    }

    private fun visible(target: WorkPlanTarget, rows: List<DataItemUI> = visits): List<Long> {
        val filters = defaults.forPlanBadge(target)
        val range = requireNotNull(filters.rangeDataByKey)
        assertEquals(defaults.selectedMode, filters.selectedMode)
        assertEquals(defaults.rangeDataByKey, range)
        return filterAndSortDataItems(rows, filters, emptyList(), emptyList(), range.start, range.end,
            filters.searchText, ZoneOffset.UTC).items.map { it.stableId }
    }

    private fun visit(id: Long, status: Int, user: Int = 1, day: LocalDate = today,
                      title: String = "store", address: Int = 1): DataItemUI {
        fun field(key: String, value: Any) = FieldValue(key, TextField(key, key), TextField(value, value.toString()))
        val date = field("dt", day.atTime(23, 59, 59).toEpochSecond(ZoneOffset.UTC))
        val visit = WpDataDB().also { it.status = status }
        return DataItemUI(listOf(visit), listOf(date, field("status", status), field("user_id", user),
            field("addr_txt", address), field("client_txt", 1), field("pause_work_state", 1)),
            listOf(date, field("title", title)), selected = true, stableId = id)
    }
}
