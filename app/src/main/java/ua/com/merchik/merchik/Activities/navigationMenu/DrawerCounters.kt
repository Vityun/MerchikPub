package ua.com.merchik.merchik.Activities.navigationMenu

import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget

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
    fun badges(): List<DrawerBadge> {
        val percent = if (planned == 0) 0 else completed * 100 / planned
        return listOf(
            DrawerBadge("$percent%", WorkPlanTarget.REMAINING),
            DrawerBadge(completed.toString(), WorkPlanTarget.COMPLETED),
            DrawerBadge(planned.toString(), WorkPlanTarget.TODAY)
        )
    }
}
