package ua.com.merchik.merchik.features.main.chat

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.dataLayer.common.filterAndSortDataItems
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.TextField
import ua.com.merchik.merchik.database.room.DaoInterfaces.ChatGrpDao
import ua.com.merchik.merchik.features.main.DBViewModels.withChatReadFilter
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.GroupingField
import ua.com.merchik.merchik.features.main.Main.SortingField
import java.sql.Connection
import java.sql.DriverManager

class ChatThemeTest {
    private lateinit var db: Connection

    @Before fun setUp() {
        db = DriverManager.getConnection("jdbc:sqlite::memory:")
        db.createStatement().use { sql ->
            sql.execute("CREATE TABLE chat_grp (id INTEGER PRIMARY KEY, nm TEXT, dt INTEGER, dt_last_update INTEGER, last_msg TEXT, theme_id INTEGER)")
            sql.execute("CREATE TABLE chat (id INTEGER PRIMARY KEY, chat_id INTEGER, dt INTEGER, dt_read INTEGER, msg TEXT)")
            sql.execute("CREATE TABLE theme_list (id TEXT PRIMARY KEY, nm TEXT)")
            sql.execute("INSERT INTO theme_list VALUES ('2', 'Якість'), ('90', ' Акції '), ('91', 'Акції'), ('3', '   '), ('0', 'Нуль')")
            sql.execute("INSERT INTO chat_grp (id, theme_id) VALUES (1, 2), (2, 90), (3, 91), (4, NULL), (5, 0), (6, 777), (7, 3)")
            sql.execute("INSERT INTO chat (id, chat_id, dt) SELECT id, id, id FROM chat_grp")
        }
    }

    @After fun close() = db.close()

    @Test fun drawerCountsUnreadConversationsLikeTheChatList() {
        db.createStatement().use { sql ->
            val filter = Filters().withChatReadFilter(unreadOnly = true)
            assertEquals("unread", filter.items.single().selectedChoice?.key)
            assertEquals(filter, filter.withChatReadFilter())
            fun checkCount(expected: Int) {
                val badge = sql.executeQuery(ChatGrpDao.UNREAD_CHAT_COUNT_QUERY).use { rows ->
                    assertTrue(rows.next())
                    rows.getInt(1)
                }
                val chats = sql.executeQuery(ChatGrpDao.CHAT_LIST_QUERY).use { rows ->
                    buildList {
                        while (rows.next()) {
                            val field = FieldValue("readState", TextField("readState", ""),
                                TextField(rows.getInt("readState"), ""))
                            add(DataItemUI(emptyList(), listOf(field), emptyList(), selected = false,
                                stableId = rows.getLong("id")))
                        }
                    }
                }
                fun visible(filters: Filters) = filterAndSortDataItems(
                    chats, filters, emptyList(), emptyList(), null, null, null
                ).items.size
                assertEquals(expected, badge)
                assertEquals(badge, visible(filter))
                assertEquals(7, visible(Filters().withChatReadFilter()))
                assertEquals(7, visible(filter.copy(items = filter.items.map { it.clearValues() })))
            }

            sql.execute("UPDATE chat SET dt_read = 100")
            sql.execute("INSERT INTO chat (id, chat_id, dt_read) VALUES (8, 1, NULL), (9, 1, 0), (10, 2, -1), (11, 99, 0)")
            checkCount(2)
            sql.execute("UPDATE chat SET dt_read = 101 WHERE id = 8")
            checkCount(2)
            sql.execute("UPDATE chat SET dt_read = 102 WHERE id = 9")
            checkCount(1)
            sql.execute("UPDATE chat SET dt_read = 103 WHERE id = 10")
            checkCount(0)
        }
    }

    @Test fun sortsByDisplayNameInBothDirections() {
        val ascending = listOf("Акції", "Акції", "Без теми", "Без теми", "Без теми", "Без теми", "Якість")
        for (order in listOf(1, -1)) {
            val result = sorted(order, group = false)
            assertTrue(result.groups.isEmpty())
            assertEquals(if (order == 1) ascending else ascending.reversed(),
                result.items.map { it.fields.single().value.value })
        }
    }

    @Test fun groupsByNameAndKeepsAllChatsWithoutAUsableThemeTogether() {
        for (order in listOf(1, -1)) {
            val result = sorted(order, group = true)
            val titles = listOf("Акції", "Без теми", "Якість")
            val expectedTitles = if (order == 1) titles else titles.reversed()
            assertEquals(expectedTitles, result.groups.map { it.title })
            val decks = groupChats(result.items, "theme")
            assertEquals(expectedTitles, decks.map { it.meta.title })
            assertEquals(4, decks.single { it.meta.title == "Без теми" }.items.size)
            assertEquals(result.items, decks.flatMap { it.items })
            val members = result.groups.associate { group ->
                group.title to result.items.subList(group.startIndex, group.endIndexExclusive).map { it.stableId }.toSet()
            }
            assertEquals(setOf(2L, 3L), members["Акції"])
            assertEquals(setOf(4L, 5L, 6L, 7L), members["Без теми"])
            assertEquals(setOf(1L), members["Якість"])
        }
    }

    @Test fun resolvesThemeWhenItsDictionaryEntryArrives() {
        db.createStatement().use { it.execute("INSERT INTO theme_list VALUES ('777', 'Доставка')") }
        val result = sorted(1, group = true)
        val delivery = result.groups.single { it.title == "Доставка" }
        assertEquals(listOf(6L), result.items.subList(delivery.startIndex, delivery.endIndexExclusive).map { it.stableId })
    }

    @Test fun searchPreservesTheKeyAndMembersOfTheMatchingDeck() {
        val initial = groupChats(sorted(1, group = true).items, "theme")
        val noTheme = initial.single { it.meta.title == "Без теми" }
        val result = sorted(1, group = true, search = "без теми")
        val deck = groupChats(result.items, "theme").single()
        assertEquals(noTheme.meta.groupKey, deck.meta.groupKey)
        assertEquals(setOf(4L, 5L, 6L, 7L), deck.items.map { it.stableId }.toSet())
    }

    @Test fun themeIsAvailableInTheChatFieldList() {
        val chat = ChatListItem()
        assertEquals("Тема", chat.fieldTitle("theme"))
        assertTrue("theme" in chat.getPreferredFieldOrder())
        assertFalse("theme" in chat.getHidedFieldsOnUI().split(','))
    }

    private fun sorted(order: Int, group: Boolean, search: String? = null) = filterAndSortDataItems(
        items = db.createStatement().use { sql ->
            sql.executeQuery(ChatGrpDao.CHAT_LIST_QUERY).use { rows ->
                buildList {
                    while (rows.next()) {
                        val chat = ChatListItem().copy(id = rows.getInt("id"), theme = rows.getString("theme"))
                        val field = FieldValue("theme", TextField("theme", chat.fieldTitle("theme")),
                            TextField(chat.theme, chat.getValueUI("theme", chat.theme)))
                        val fields = listOf(field)
                        add(DataItemUI(listOf(chat), fields, fields, selected = false, stableId = chat.id.toLong()))
                    }
                }
            }
        },
        filters = null,
        sortingFields = listOf(SortingField(key = "theme", order = order, group = group)),
        groupingFields = if (group) listOf(GroupingField(key = "theme")) else emptyList(),
        rangeStart = null, rangeEnd = null, searchText = search
    )
}
