package ua.com.merchik.merchik.dataLayer.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextMenuLayoutTest {
    @Test fun emptyOrHiddenHeaderDoesNotHaveADivider() {
        assertFalse(ContextMenuHeaderUi().hasContent)
        assertFalse(ContextMenuHeaderUi(title = " ").hasContent)
        assertFalse(ContextMenuHeaderUi(visible = false, title = "Title").hasContent)
        assertTrue(ContextMenuHeaderUi(title = "Title").hasContent)
        assertTrue(ContextMenuHeaderUi(rows = listOf(ContextMenuHeaderRow("Label", "Value"))).hasContent)
    }

    @Test fun onlyVisibleGroupsAreSeparated() {
        val first = ContextMenuEntry.Action("a", "a", "A", MenuLeading.None)
        val second = first.copy(id = "b")
        val hidden = first.copy(id = "c", visible = false)
        val line = ContextMenuEntry.Divider("divider")
        val entries = listOf(hidden, line, first, line, hidden, line, second, line, hidden)

        assertEquals(listOf(first, line, second), entries.visibleMenuEntries())
        assertTrue(listOf(line, hidden, line).visibleMenuEntries().isEmpty())
    }
}
