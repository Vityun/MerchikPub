package ua.com.merchik.merchik.features.main.DBViewModels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionIds
import ua.com.merchik.merchik.dataLayer.model.ContextMenuEntry
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.SubmenuPresentation

class AchievementMenusTest {
    private val item = DataItemUI(
        rawObj = emptyList(), rawFields = emptyList(), fields = emptyList(), selected = false, stableId = 42L
    )

    @Test fun rowUsesTheStandardSectionsWithOpeningFirst() {
        val menu = AchievementMenus.forItem(item, grouped = false, hasSelection = false)

        assertSame(item, menu.payload.selectedItems.single())
        assertEquals(
            listOf(ContextMenuActionIds.OPEN, "list_selection", ContextMenuActionIds.LIST_SETTINGS,
                "achievement_actions", ContextMenuActionIds.CLOSE),
            menu.entries.filterNot { it is ContextMenuEntry.Divider }.map { it.id }
        )
    }

    @Test fun selectionOnlyAllowsOneAchievementToBeMarked() {
        fun selection(marked: Boolean, hasSelection: Boolean) =
            AchievementMenus.forItem(item.copy(selected = marked), grouped = false, hasSelection = hasSelection)
                .entries.filterIsInstance<ContextMenuEntry.Submenu>().first().items
                .filterIsInstance<ContextMenuEntry.Action>().associate { it.actionId to it.enabled }

        assertEquals(mapOf(
            ContextMenuActionIds.MARK to true,
            ContextMenuActionIds.UNMARK to false,
            ContextMenuActionIds.UNMARK_ALL to false
        ), selection(marked = false, hasSelection = false))
        assertFalse(selection(marked = true, hasSelection = true).getValue(ContextMenuActionIds.MARK))
        assertTrue(selection(marked = true, hasSelection = true).getValue(ContextMenuActionIds.UNMARK))
        assertTrue(selection(marked = false, hasSelection = true).getValue(ContextMenuActionIds.UNMARK_ALL))
    }

    @Test fun groupedListOffersTheStandardExpandAndCollapseCommands() {
        val menu = AchievementMenus.forItem(item, grouped = true, hasSelection = false)
        val grouping = menu.entries.filterIsInstance<ContextMenuEntry.Submenu>().single { it.id == "list_grouping" }

        assertEquals(listOf(ContextMenuActionIds.COLLAPSE_LIST, ContextMenuActionIds.EXPAND_LIST), grouping.items.map { it.id })
    }

    @Test fun continuingShowsTheSameTwoActionsDirectly() {
        val marked = item.copy(selected = true)
        val menu = AchievementMenus.forActions(marked)
        val submenu = AchievementMenus.forItem(marked, grouped = false, hasSelection = true)
            .entries.filterIsInstance<ContextMenuEntry.Submenu>().single { it.id == "achievement_actions" }

        assertSame(marked, menu.payload.selectedItems.single())
        assertEquals(submenu.title, menu.header?.title)
        assertEquals(SubmenuPresentation.OVERLAY, submenu.presentation)
        assertEquals(
            listOf(AchievementMenus.CREATE, AchievementMenus.IMPROVE, ContextMenuActionIds.CLOSE),
            menu.entries.filterIsInstance<ContextMenuEntry.Action>().map { it.actionId }
        )
        assertEquals(submenu.items, menu.entries)
    }
}
