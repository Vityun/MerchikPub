package ua.com.merchik.merchik.Activities.navigationMenu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanTarget

class DrawerCountersTest {
    @Test fun onlyChatHidesZero() {
        val counters = DrawerCounters()
        assertTrue(counters.badges(160).isEmpty())
        assertEquals("0", counters.badges(143).single().text)
        assertEquals("0", counters.badges(144).single().text)
        assertTrue(counters.badges(131).isEmpty())
    }

    @Test fun countsStayIndependentAndUncapped() {
        val counters = DrawerCounters(unreadChats = 187, activeTasks = 22, activeReclamations = 34)
        assertEquals("187", counters.badges(160).single().text)
        assertEquals("22", counters.badges(143).single().text)
        assertEquals("34", counters.badges(144).single().text)
        assertTrue(counters.copy(unreadChats = 0).badges(160).isEmpty())
    }

    @Test fun onlyTheNotificationsSectionShowsTheUnreadChatBadge() {
        val notifications = 901
        val counters = DrawerCounters(chatBadgeOwnerId = notifications).copy(unreadChats = 18)
        assertEquals("18", counters.badges(notifications).single().text)
        assertTrue(counters.badges(CHATS, parentId = notifications).isEmpty())
        assertTrue(counters.copy(unreadChats = 0).badges(notifications).isEmpty())
    }

    @Test fun eitherPlanEntryCanShowTheSameDailyPercentageAndOpenTheSameFilters() {
        val counters = DrawerCounters(plan = PlanCounts(planned = 54, completed = 8))
        val expected = listOf(
            DrawerBadge("14%", WorkPlanTarget.REMAINING),
            DrawerBadge("8", WorkPlanTarget.COMPLETED),
            DrawerBadge("54", WorkPlanTarget.TODAY)
        )
        assertEquals(expected, counters.badges(129))
        assertEquals(expected, counters.badges(135))
    }

    @Test fun expandedPlanDoesNotRepeatTheCountersInItsSubmenu() {
        val counters = DrawerCounters(plan = PlanCounts(54, 8))
        assertEquals(3, counters.badges(129).size)
        assertTrue(counters.badges(135, parentId = 129).isEmpty())
    }

    @Test fun emptyPlanShowsZeroPercent() {
        val counters = DrawerCounters(plan = PlanCounts(0, 0))
        assertEquals(listOf("0%", "0", "0"), counters.badges(129).map { it.text })
    }
}
