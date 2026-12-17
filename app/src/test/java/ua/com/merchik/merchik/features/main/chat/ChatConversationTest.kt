package ua.com.merchik.merchik.features.main.chat

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatMessageItem
import ua.com.merchik.merchik.dataLayer.common.filterAndSortDataItems
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.SortingField
import ua.com.merchik.merchik.features.main.Main.clearEditableValues

class ChatConversationTest {
    private val messages = listOf(
        ChatMessageItem(101, 1_800_000_001L, 7, "Старе повідомлення"),
        ChatMessageItem(102, 1_800_000_030L, 8, "Замовлення 12"),
        ChatMessageItem(100, 1_800_000_021L, 7, "Замовлення 12", readAt = 1_800_000_024L),
        ChatMessageItem(99, 1_800_000_021L, 7, "Замовлення 11")
    )

    private fun visible(filters: Filters, direction: Int = -1) = filterAndSortDataItems(
        items = messages.map { it.toDataItem() },
        filters = filters,
        sortingFields = listOf(SortingField("dt", order = direction)),
        groupingFields = emptyList(),
        rangeStart = null, rangeEnd = null, searchText = filters.searchText
    ).items.map { it.stableId }

    @Test fun searchAndResetNeverExposeMessagesFromAnotherConversation() {
        val filter = conversationFilters(7, "Чат", "замовлення 12")
        assertFalse(filter.items.single().enabled)
        assertEquals(listOf(100L), visible(filter))
        assertEquals(listOf(100L, 99L, 101L), visible(filter.clearEditableValues()))
        assertEquals(listOf(102L), visible(conversationFilters(8, "Чат")))
    }

    @Test fun sortUsesSecondsNotTheDisplayedMinuteAndPreservesRoomTieOrder() {
        assertEquals(messages[0].timeLabel, messages[2].timeLabel)
        val filter = conversationFilters(7, "Чат")
        assertEquals(listOf(100L, 99L, 101L), visible(filter))
        assertEquals(listOf(101L, 100L, 99L), visible(filter, direction = 1))
    }

    @Test fun onlyIdAndTimeAreConfigurableInMainUi() {
        val message = messages.first()
        val keys = Gson().toJsonTree(message).asJsonObject.keySet() + listOf("column_name", "group_header", "filter_select")
        assertEquals(setOf("id", "dt"), keys - message.getHidedFieldsOnUI().split(",").toSet())
    }
}
