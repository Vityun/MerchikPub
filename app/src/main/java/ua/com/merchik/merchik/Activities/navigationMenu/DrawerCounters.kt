package ua.com.merchik.merchik.Activities.navigationMenu

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.features.main.Main.Filters

internal const val PLAN = 129
internal const val PLAN_SUBMENU = 135
internal const val CHATS = 160
private const val TASKS = 143
private const val RECLAMATIONS = 144

internal data class DrawerBadge(val text: String, val target: WorkPlanTarget? = null)

internal data class DrawerCounters(
    val unreadChats: Long = 0,
    val activeTasks: Long = 0,
    val activeReclamations: Long = 0,
    val plan: PlanCounts? = null,
    val chatSectionId: Int? = null
) {
    fun isChatRow(id: Int) = id == CHATS || id == chatSectionId

    fun badges(id: Int): List<DrawerBadge> = when {
        isChatRow(id) -> if (unreadChats > 0) listOf(DrawerBadge(unreadChats.toString())) else emptyList()
        id == TASKS -> listOf(DrawerBadge(activeTasks.toString()))
        id == RECLAMATIONS -> listOf(DrawerBadge(activeReclamations.toString()))
        id == PLAN || id == PLAN_SUBMENU -> plan?.badges().orEmpty()
        else -> emptyList()
    }
}

internal data class PlanCounts(val planned: Int, val completed: Int) {
    companion object {
        fun fromVisits(visits: Sequence<WpDataDB>): PlanCounts {
            var planned = 0
            var completed = 0
            for (visit in visits) {
                planned++
                if (visit.status == 1) completed++
            }
            return PlanCounts(planned, completed)
        }
    }

    fun badges(): List<DrawerBadge> {
        val percent = if (planned == 0) 0 else completed * 100 / planned
        return listOf(
            DrawerBadge("$percent%", WorkPlanTarget.REMAINING),
            DrawerBadge(completed.toString(), WorkPlanTarget.COMPLETED),
            DrawerBadge(planned.toString(), WorkPlanTarget.ALL)
        )
    }
}

// Other activities have their own drawer. Keep the last plan filter, not the activity or Realm rows.
internal data class DrawerPlan(
    val userId: Int,
    val counts: PlanCounts,
    val filters: Filters,
    val automaticDates: Boolean
)

internal object WorkPlanDrawer {
    private val current = MutableStateFlow<DrawerPlan?>(null)
    val plan = current.asStateFlow()

    fun forUser(userId: Int) = plan.value?.takeIf { it.userId == userId }

    fun publish(userId: Int, visible: List<DataItemUI>, filters: Filters, automaticDates: Boolean) {
        val visits = visible.asSequence().flatMap { it.rawObj }.filterIsInstance<WpDataDB>()
        val counts = PlanCounts.fromVisits(visits)
        current.value = DrawerPlan(userId, counts, filters.copy(), automaticDates)
    }
}
