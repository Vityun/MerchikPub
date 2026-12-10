package ua.com.merchik.merchik.features.main.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.TextField
import ua.com.merchik.merchik.features.main.Main.buildGroupSummaryItem
import java.io.File

class ChatGroupsTest {
    @Test
    fun chatScreenUsesTheWorkPlanCoverForSingletonsAndItsChatCardForExpandedMembers() {
        val source = sequenceOf(File("app/src/main/java"), File("src/main/java")).first { it.isDirectory }
        val main = File(source, "ua/com/merchik/merchik/features/main/Main")
        val chatScreen = File(main, "ChatItemsUI.kt").readText()
        val groupedList = chatScreen.substringAfter("items(groups,").substringBefore("if (loading)")
        assertTrue(groupedList.contains("GroupDeck("))
        assertTrue(groupedList.contains("showSummaryDeckForSingleItem = true"))
        assertTrue(groupedList.contains("itemContent = chatCard"))

        val deck = File(main, "ItemsMainUI.kt").readText().substringAfter("fun GroupDeck(")
        assertTrue(deck.contains("val hasDeck = items.size > 1 || showSummaryDeckForSingleItem"))
        val cover = deck.substringAfter("if (hasDeck && showTopCardBlock)").substringBefore("else if (!hasDeck")
        assertTrue(cover.contains("item = topItem"))
        assertTrue(cover.substringAfter("onClickItem =").substringBefore("onLongClickItem =")
            .contains("expanded = !expanded"))
        val expandedList = deck.substringAfter("AnimatedVisibility(")
        assertTrue(expandedList.contains("visible = expanded"))
        assertTrue(expandedList.contains("items.forEach { itemContent(it) }"))
    }

    @Test
    fun singleChatHasAWorkPlanSummaryAndItsOwnOriginalCard() {
        val salary = chat(356, "Зарплата")
        val group = groupChats(listOf(salary), "theme").single()
        val summary = buildGroupSummaryItem(group.items, forceColumnName = true)

        assertEquals("Зарплата", group.meta.title)
        assertEquals("Зарплата", summary.fields.single { it.key == "theme" }.value.value)
        assertEquals("Повідомлення 356", summary.fields.single { it.key == "lastMsg" }.value.value)
        assertNotSame(summary, group.items.single())
        assertSame(salary, group.items.single())
        assertEquals(356, (group.items.single().rawObj.single() as ChatListItem).id)
    }

    @Test
    fun tenChatSummaryUsesTheSharedCountHintAndKeepsAllTenConversations() {
        val title = "Відповіді на запитання (виконавців)"
        val chats = (1..10).map { chat(it, title) }
        val group = groupChats(chats, "theme").single()
        val summary = buildGroupSummaryItem(group.items, forceColumnName = true)
        val fields = summary.fields.associate { it.key to it.value.value }

        assertEquals(title, group.meta.title)
        assertEquals(title, fields["theme"])
        assertEquals("Повідомлення 1, Повідомлення 2.. (усього 10 елементів)", fields["lastMsg"])
        assertEquals("0", fields["kolUnread"])
        assertEquals((1..10).toList(), group.items.map { (it.rawObj.single() as ChatListItem).id })
        group.items.forEachIndexed { index, item -> assertSame(chats[index], item) }
    }

    @Test
    fun filteringToOneMemberKeepsTheDeckAndUpdatesItsSummary() {
        val chats = listOf(chat(1, "А"), chat(2, "Б"), chat(3, "Б"))
        val group = groupChats(chats, "theme").single { it.meta.title == "Б" }
        val filtered = groupChats(listOf(chats.last()), "theme").single()

        assertEquals(group.meta.groupKey, filtered.meta.groupKey)
        assertSame(chats.last(), filtered.items.single())
        val preview = buildGroupSummaryItem(filtered.items).fields.single { it.key == "lastMsg" }
        assertEquals("Повідомлення 3", preview.value.value)
        assertTrue(groupChats(emptyList(), "theme").isEmpty())
    }

    @Test
    fun distinctTimestampsDisplayedInTheSameMinuteKeepTheirOwnDecks() {
        val items = listOf(1, 2).map { id ->
            val timestamp = FieldValue("lastUpdate", TextField("lastUpdate", "Останнє повідомлення"),
                TextField(1_800_000_000L + id, "08:00 15.01.2027"))
            chat(id, "А").copy(fields = listOf(timestamp), rawFields = listOf(timestamp))
        }
        val groups = groupChats(items, "lastUpdate")
        assertEquals(listOf(1, 1), groups.map { it.items.size })
        assertEquals(2, groups.map { it.meta.groupKey }.distinct().size)
    }

    private fun chat(id: Int, theme: String): DataItemUI {
        val chat = ChatListItem().copy(id = id, nm = "Чат $id", theme = theme, lastMsg = "Повідомлення $id")
        val fields = listOf("theme" to theme, "lastMsg" to chat.lastMsg, "kolUnread" to chat.kolUnread)
            .map { (key, value) ->
                FieldValue(key, TextField(key, chat.fieldTitle(key)), TextField(value, chat.getValueUI(key, value)))
            }
        return DataItemUI(listOf(chat), fields, fields, selected = false, stableId = id.toLong())
    }
}
