package ua.com.merchik.merchik.features.main.DBViewModels

import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.SelectedMode
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.RangeDate
import java.time.LocalDate

private val planStatusTitles = mapOf(
    "0" to "Робота не розпочата (звiт не проведено)",
    "1" to "Роботу виконано (звiт проведено)",
    "2" to "Роботу виконано (звiт не проведено)",
    "3" to "Робота виконується (звiт не проведено)"
)

// Both the filter options and the detached visit rows use the same display statuses.
internal fun WpDataDB.preparePlanStatus() {
    statusComment = try {
        val displayStatus = when {
            status == 1 -> 1
            visit_start_dt <= 0 -> 0
            visit_end_dt > 0 -> 2
            else -> 3
        }
        if (status == 0 && displayStatus != 0) status = displayStatus
        planStatusTitles.getValue(displayStatus.toString())
    } catch (_: Exception) {
        "Дані відсутні"
    }
}

internal fun Filters.forPlanDay(target: WorkPlanTarget, day: LocalDate, userId: Int): Filters {
    val statuses = when (target) {
        WorkPlanTarget.TODAY -> emptyList()
        WorkPlanTarget.COMPLETED -> listOf("1")
        WorkPlanTarget.REMAINING -> planStatusTitles.keys.filterNot { it == "1" }
        else -> return this
    }
    return copy(
        rangeDataByKey = RangeDate("dt", day, day, enabled = true),
        searchText = "",
        selectedMode = SelectedMode.ALL,
        items = items.map { filter ->
            when (filter.leftField) {
                "user_txt" -> filter.copy(
                    leftField = "user_id", rightField = "id",
                    key = "${filter.clazz.java.name}:user_id",
                    rightValuesRaw = listOf(userId.toString()),
                    rightValuesUI = listOf(filter.rightValuesUI.firstOrNull() ?: userId.toString())
                )
                "status" -> filter.copy(
                    rightValuesRaw = statuses,
                    rightValuesUI = statuses.map(planStatusTitles::getValue)
                )
                else -> filter.clearValues()
            }
        }
    )
}
