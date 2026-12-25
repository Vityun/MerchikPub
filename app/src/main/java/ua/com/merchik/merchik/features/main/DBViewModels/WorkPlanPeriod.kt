package ua.com.merchik.merchik.features.main.DBViewModels

import ua.com.merchik.merchik.Options.OvertimeOfferPolicy.SUPPR_THEME
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import java.time.LocalDate
import java.time.ZoneId

internal class WorkPlanPeriod(
    visits: List<WpDataDB>,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault()
) {
    private val onlySuppr = visits.isNotEmpty() && visits.all { it.theme_id == SUPPR_THEME }
    val start: LocalDate = if (onlySuppr) today else today.minusDays(1)
    val end: LocalDate = today.plusDays(4)
    private val extraDay = start.atStartOfDay(zone).toInstant().toEpochMilli() until
        today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val dateRange = extraDay.first until end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun contains(visit: WpDataDB): Boolean {
        val date = visit.dt ?: return false
        return date.time in dateRange && !excludeFromMixedPlan(visit)
    }

    // In mixed plans only regular visits use the extra day. The common calendar handles the rest.
    fun excludeFromMixedPlan(visit: WpDataDB): Boolean {
        if (visit.theme_id != SUPPR_THEME) return false
        val date = visit.dt ?: return false
        return date.time in extraDay
    }

    val hasHiddenVisits = !onlySuppr && visits.any(::excludeFromMixedPlan)
}
