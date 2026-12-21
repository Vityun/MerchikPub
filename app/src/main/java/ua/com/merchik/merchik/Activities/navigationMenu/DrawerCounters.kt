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
    val chatBadgeOwnerId: Int = CHATS
) {
    fun badges(id: Int, parentId: Int? = null): List<DrawerBadge> = when (id) {
        chatBadgeOwnerId -> if (unreadChats > 0) listOf(DrawerBadge(unreadChats.toString())) else emptyList()
        TASKS -> listOf(DrawerBadge(activeTasks.toString()))
        RECLAMATIONS -> listOf(DrawerBadge(activeReclamations.toString()))
        PLAN -> plan?.badges().orEmpty()
        PLAN_SUBMENU -> if (parentId == PLAN) emptyList() else plan?.badges().orEmpty()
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
