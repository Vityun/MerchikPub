package ua.com.merchik.merchik.features.main.DBViewModels

import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.features.main.Main.Filters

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

internal fun Filters.forPlanBadge(target: WorkPlanTarget): Filters {
    val statuses = when (target) {
        WorkPlanTarget.ALL -> emptyList()
        WorkPlanTarget.COMPLETED -> listOf("1")
        WorkPlanTarget.REMAINING -> planStatusTitles.keys.filterNot { it == "1" }
        else -> return this
    }
    return copy(items = items.map { filter ->
        if (filter.leftField != "status") filter else filter.copy(
            rightValuesRaw = statuses,
            rightValuesUI = statuses.map(planStatusTitles::getValue),
            excludeMode = false
        )
    })
}
