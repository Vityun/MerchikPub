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
import ua.com.merchik.merchik.features.main.DBViewModels.forPlanDay
import ua.com.merchik.merchik.features.main.DBViewModels.preparePlanStatus
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.ItemFilter
import java.time.LocalDate
import java.time.ZoneOffset

class WorkPlanDayFilterTest {
    private val today = LocalDate.of(2026, 12, 21)
    private val defaults = Filters(
        searchText = "old search",
        selectedMode = SelectedMode.ONLY_SELECTED,
        items = listOf("status", "user_txt", "addr_txt", "client_txt", "pause_work_state").map { key ->
            ItemFilter(key, WpDataDB::class, modeUI = ModeUI.MULTI_SELECT,
                titleContext = "", subTitleContext = "", leftField = key, rightField = key,
                rightValuesRaw = listOf("old"), rightValuesUI = listOf("old"), enabled = true)
        }
    )
    private val visits = listOf(
        visit(1, 0), visit(2, 1), visit(3, 2), visit(4, 3),
        visit(5, 1, user = 2), visit(6, 0, user = 14041),
        visit(7, 0, day = today.minusDays(1)), visit(8, 1, day = today.plusDays(1))
    )

    @Test fun todayShowsAllStatusesOnlyForTheCurrentUser() {
        assertEquals(listOf(1L, 2L, 3L, 4L), visible(WorkPlanTarget.TODAY))
    }

    @Test fun hidingTheDateOnTheCardDoesNotChangeTheDayFilter() {
        val hiddenDates = visits.map { it.copy(fields = emptyList()) }
        assertEquals(listOf(1L, 2L, 3L, 4L), visible(WorkPlanTarget.TODAY, hiddenDates))
    }

    @Test fun completedAndRemainingSplitTheDayByReportStatus() {
        assertEquals(listOf(2L), visible(WorkPlanTarget.COMPLETED))
        assertEquals(listOf(1L, 3L, 4L), visible(WorkPlanTarget.REMAINING))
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

    @Test fun regularTabsDoNotReceiveTheDayFilter() {
        assertSame(defaults, defaults.forPlanDay(WorkPlanTarget.PLAN, today, 1))
        assertSame(defaults, defaults.forPlanDay(WorkPlanTarget.ADDITIONAL, today, 1))
    }

    private fun visible(target: WorkPlanTarget, rows: List<DataItemUI> = visits): List<Long> {
        val filters = defaults.forPlanDay(target, today, 1)
        val range = requireNotNull(filters.rangeDataByKey)
        assertEquals(SelectedMode.ALL, filters.selectedMode)
        return filterAndSortDataItems(rows, filters, emptyList(), emptyList(), range.start, range.end,
            filters.searchText, ZoneOffset.UTC).items.map { it.stableId }
    }

    private fun visit(id: Long, status: Int, user: Int = 1, day: LocalDate = today): DataItemUI {
        fun field(key: String, value: Any) = FieldValue(key, TextField(key, key), TextField(value, value.toString()))
        val date = field("dt", day.atTime(23, 59, 59).toEpochSecond(ZoneOffset.UTC))
        return DataItemUI(emptyList(), listOf(date, field("status", status), field("user_id", user)),
            listOf(date), selected = false, stableId = id)
    }
}
