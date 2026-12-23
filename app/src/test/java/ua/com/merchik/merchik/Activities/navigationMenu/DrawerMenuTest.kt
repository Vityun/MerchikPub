package ua.com.merchik.merchik.Activities.navigationMenu

import io.realm.RealmList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.data.RealmModels.MenuItemFromWebDB

class DrawerMenuTest {
    private fun item(id: Int, parentId: Int = 0, vararg children: Int) = MenuItemFromWebDB().apply {
        setID(id)
        parent = parentId
        submenu = RealmList(*children.toTypedArray())
    }

    @Test fun emptyLoginThenMenuAndChildrenArrive() {
        val empty = DrawerMenu(emptyList())
        assertTrue(empty.headers.isEmpty())
        assertFalse(empty.hasPlan)
        assertNull(empty.chatSectionId)

        val section = item(901, 0, CHATS, 143)
        val partial = DrawerMenu(listOf(section))
        assertTrue(partial.headers.single().items.isEmpty())
        assertNull(partial.chatSectionId)

        val loaded = DrawerMenu(listOf(item(143, 901), item(CHATS, 901), section, item(PLAN)))
        assertEquals(listOf(901, PLAN), loaded.headers.map { it.menuItemFromWebDB.getID() })
        assertEquals(listOf(143, CHATS), loaded.headers.first().items.map { it.getID() })
        assertEquals(901, loaded.chatSectionId)
        assertTrue(loaded.hasPlan)
    }

    @Test fun refreshedMenuUsesOnlyCurrentLinksAndRecognizesNestedPlan() {
        val root = item(902, 0, PLAN_SUBMENU)
        val menu = DrawerMenu(listOf(root, item(CHATS, 902), item(PLAN_SUBMENU, 902)))
        assertEquals(PLAN_SUBMENU, menu.headers.single().items.single().getID())
        assertTrue(menu.hasPlan)
        assertNull(menu.chatSectionId)

        val replaced = DrawerMenu(listOf(item(902, 0, CHATS), item(CHATS, 902)))
        assertFalse(replaced.hasPlan)
        assertEquals(902, replaced.chatSectionId)
    }
}
