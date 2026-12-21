package ua.com.merchik.merchik.features.main.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatNoticeRow
import ua.com.merchik.merchik.database.room.DaoInterfaces.ChatDao
import java.sql.DriverManager
import java.sql.Statement

class ChatNoticeQueueTest {
    private val queue = ChatNoticeQueue()
    private fun receive(id: Int, chat: Int = 10) = queue.receive(id, chat, 7, 8, 7, 0, false)
    private fun row(id: Int, chat: Int = 10) = ChatNoticeRow(id, chat, "chat $chat", "text $id", id.toLong(), 0)

    @Test fun previewSelectsRealChatSizesAndFallsBackToOtherDistinctChats() {
        fun chat(id: Int, text: String, count: Int) = ChatListItem().copy(
            id = id, nm = "group $id", lastUpdate = id.toLong(), lastMsg = text, kolVsego = count
        )
        val chats = listOf(chat(3, "three", 1), chat(2, "two", 5), chat(4, "three", 2),
            chat(1, "one", 1), chat(6, " ", 2), chat(5, "five", 30))
        assertEquals(listOf(1, 4, 2), previewChatIds(chats))
        assertEquals(listOf(4, 2, 5), previewChatIds(chats.filterNot { it.id == 1 }))
        assertTrue(previewChatIds(emptyList()).isEmpty())
        assertEquals(listOf(5), previewChatIds(chats.takeLast(1)))
        assertEquals(listOf(9, 8), previewChatIds(listOf(chat(9, "same", 1), chat(8, "same", 4))))
    }

    @Test fun previewWaitsSevenSecondsThenInterleavesRealMessagesEveryTwoSeconds() {
        val sequence = ChatNoticePreview(listOf(row(6), row(5, 20), row(4), row(3, 30), row(2, 20), row(1)), 700L)
        assertEquals(7_000L, sequence.delayMillis(700L))
        assertEquals(null, sequence.takeNext(7_699L))
        var cards = emptyList<ChatNotice>()
        listOf(1, 2, 3, 4, 5, 6).forEachIndexed { index, expectedId ->
            val now = 7_700L + index * 2_000L
            val message = sequence.takeNext(now)!!
            assertEquals(expectedId, message.id)
            cards = cards.addPreview(message, now / 1000)
            assertEquals(index + 1, cards.sumOf { it.count })
            assertEquals(message, cards.first().top)
            assertEquals(null, sequence.takeNext(now + 1_999L))
        }
        assertEquals(listOf(10, 20, 30), cards.map { it.chatId })
        assertEquals(listOf(3, 2, 1), cards.map { it.count })
        assertTrue(cards.all { it.preview })
        assertEquals(4, cards.first().withoutTop()!!.top.id)
        assertTrue(sequence.finished)
    }

    @Test fun delayedPreviewResumesWithoutCatchingUpOrRestoringSwipedMessages() {
        val sequence = ChatNoticePreview((7 downTo 1).map { row(it) }, 0L)
        assertEquals(1_000L, sequence.delayMillis(6_000L))
        assertEquals(0L, sequence.delayMillis(18_000L))
        val first = sequence.takeNext(18_000L)!!
        assertEquals(3, first.id)
        assertEquals(null, sequence.takeNext(18_000L))
        assertEquals(2_000L, sequence.delayMillis(18_000L))
        val second = sequence.takeNext(20_000L)!!
        val stack = emptyList<ChatNotice>().addPreview(first, 18).addPreview(second, 20)
        val remaining = listOf(stack.single().withoutTop()!!)
        val next = remaining.addPreview(sequence.takeNext(22_000L)!!, 22)
        assertEquals(listOf(5, 3), next.single().messages.map { it.id })
        assertTrue(ChatNoticePreview(emptyList(), 0L).finished)
    }

    @Test fun previewExpiresInArrivalOrderNotByHistoricalDates() {
        val cards = emptyList<ChatNotice>().addPreview(row(45), 100L).addPreview(row(2, 20), 102L)
        assertEquals(45, cards.minWith(noticeOrder).top.id)
        assertEquals(2L, cards.first().top.timestamp)
    }

    @Test fun previewSimulatesAnUnreadMessageWithoutChangingTheOriginal() {
        val original = row(42).copy(readAt = 99L)
        val preview = emptyList<ChatNotice>().addPreview(original, 100L).single()
        assertTrue(preview.preview)
        assertEquals(original.copy(readAt = 0L), preview.top)
        assertEquals(99L, original.readAt)
        assertFalse(queue.receive(original.id, original.chatId, 7, 8, 7, original.readAt, false))
    }

    private fun withChats(test: Statement.() -> Unit) {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use {
                it.execute("CREATE TABLE chat (id INTEGER PRIMARY KEY, chat_id INTEGER, msg TEXT, dt INTEGER, dt_read INTEGER)")
                it.execute("CREATE TABLE chat_grp (id INTEGER PRIMARY KEY, nm TEXT)")
                it.test()
            }
        }
    }

    private fun Statement.rows(query: String) = executeQuery(query).use { rows ->
        buildList {
            while (rows.next()) add(ChatNoticeRow(rows.getInt("id"), rows.getInt("chatId"),
                rows.getString("title"), rows.getString("body"), rows.getLong("timestamp"), rows.getLong("readAt")))
        }
    }

    @Test fun actualSqlWaitsForTheGroupAndReflectsReadStateWithoutShowingHistory() = withChats {
        receive(1)
        receive(2)
        fun snapshot() = queue.cards(rows(ChatDao.NOTICE_QUERY.replace(":ids", "1,2")))
        assertTrue(snapshot().isEmpty())
        execute("INSERT INTO chat VALUES (3,10,'old',1,0),(2,10,'second',2,NULL),(1,10,'first',2,0)")
        assertTrue(snapshot().isEmpty())
        execute("INSERT INTO chat_grp VALUES (10,'actual title')")
        val card = snapshot().single()
        assertEquals("actual title", card.top.title)
        assertEquals("second", card.top.body)
        assertEquals(2, card.count)
        execute("UPDATE chat SET dt_read = 3 WHERE id = 2")
        assertEquals("first", snapshot().single().top.body)
        execute("UPDATE chat SET dt_read = 4")
        assertTrue(snapshot().isEmpty())
        assertTrue(queue.ids.isEmpty())
    }

    @Test fun testDeckIncludesRealHistoryInConversationOrderAndNeverConsumesLiveIds() = withChats {
        execute("INSERT INTO chat_grp VALUES (10,'long'),(20,'single'),(30,'other')")
        execute("INSERT INTO chat VALUES (1,10,'first',2,3),(2,10,'previous',2,NULL)," +
            "(3,10,'latest',4,0),(4,20,'only',3,4),(5,30,'skip',6,0)")
        fun preview() = groupNotices(rows(ChatDao.PREVIEW_QUERY.replace(":chatIds", "10,20")), preview = true)
        val cards = preview()
        assertEquals(listOf(10, 20), cards.map { it.chatId })
        assertEquals(listOf(3, 1), cards.map { it.count })
        assertTrue(cards.all { it.preview })
        assertEquals("latest", cards.first().top.body)
        val next = cards.first().withoutTop()!!
        assertEquals("previous", next.top.body)
        assertEquals(2, next.count)
        assertEquals("first", next.withoutTop()!!.top.body)
        assertEquals(null, cards.last().withoutTop())
        receive(3)
        queue.dismiss(cards.first(), onlyTop = true)
        assertEquals(listOf(3), queue.ids)
        assertEquals(cards, preview())
    }

    @Test fun ignoresOwnForeignReadAndAlreadyOpenMessages() {
        assertFalse(queue.receive(1, 10, 7, 7, 7, 0, false))
        assertFalse(queue.receive(2, 10, 7, 8, 9, 0, false))
        assertFalse(queue.receive(3, 10, 7, 8, 7, 1, false))
        assertFalse(queue.receive(4, 10, 7, 8, 7, 0, true))
        assertFalse(receive(4))
        assertTrue(queue.ids.isEmpty())
        assertTrue(queue.receive(5, 10, 7, 8, 0, 0, false))
    }

    @Test fun previewFeedbackPlaysOncePerArrivalAndRestartsIndependentlyOfLiveMessages() {
        receive(1)
        val live = queue.cards(listOf(row(1)))
        val first = emptyList<ChatNotice>().addPreview(row(1), 100L)
        assertTrue(queue.takeFeedback(first))
        assertFalse(queue.takeFeedback(first))
        assertTrue(queue.takeFeedback(live))

        val updated = first.addPreview(row(2), 102L)
        assertTrue(queue.takeFeedback(updated))
        assertFalse(queue.takeFeedback(listOf(updated.single().withoutTop()!!)))
        queue.resetPreviewFeedback()
        assertTrue(queue.takeFeedback(first))
        assertFalse(queue.takeFeedback(live))
    }

    @Test fun feedbackWaitsForAVisibleLiveCardAndDoesNotRepeatOnRefresh() {
        receive(1)
        assertFalse(queue.takeFeedback(queue.cards(listOf(row(1).copy(title = " ")))))
        val cards = queue.cards(listOf(row(1)))
        assertTrue(queue.takeFeedback(cards))
        assertFalse(receive(1))
        assertFalse(queue.takeFeedback(cards))
        assertFalse(queue.takeFeedback(queue.cards(listOf(row(1).copy(body = "edited")))))
    }

    @Test fun newMessageInSameDeckTriggersFeedbackButRevealingPreviousCardsDoesNot() {
        receive(1)
        receive(2)
        val rows = listOf(row(2), row(1))
        assertTrue(queue.takeFeedback(queue.cards(rows)))
        receive(3)
        val updated = queue.cards(listOf(row(3)) + rows)
        assertTrue(queue.takeFeedback(updated))
        queue.dismiss(updated.single(), onlyTop = true)
        assertFalse(queue.takeFeedback(queue.cards(rows)))
        queue.dismiss(queue.cards(rows).single(), onlyTop = true)
        assertFalse(queue.takeFeedback(queue.cards(rows)))
    }

    @Test fun onlyVisibleChatsAreAnnouncedAndStaleCardsAreSilent() {
        val rows = (4 downTo 1).map { row(it, it * 10) }
        rows.forEach { receive(it.id, it.chatId) }
        val cards = queue.cards(rows)
        assertTrue(queue.takeFeedback(cards.take(3)))
        assertFalse(queue.takeFeedback(cards.take(3)))
        assertTrue(queue.takeFeedback(cards.drop(1)))
        assertFalse(queue.takeFeedback(cards))

        receive(5, 50)
        receive(6, 60)
        val stale = queue.cards(listOf(row(6, 60), row(5, 50)))
        queue.dismissChat(50)
        queue.cards(listOf(row(6, 60).copy(readAt = 100L)))
        assertFalse(queue.takeFeedback(stale))
    }

    @Test fun swipeOnlyPopsTheFrontAndRoomDoesNotResurrectIt() {
        receive(1)
        receive(2, 20)
        receive(3)
        val rows = listOf(row(3), row(2, 20), row(1))
        val cards = queue.cards(rows)
        val top = cards.first()
        assertEquals(20, cards.minWith(noticeOrder).chatId)
        queue.dismiss(top, onlyTop = true)
        val updated = queue.cards(rows)
        assertEquals(top.withoutTop(), updated.last())
        assertEquals("text 1", updated.last().top.body)
        assertEquals(1, updated.last().count)
        assertEquals(cards.last(), updated.first())
        assertFalse(receive(3))
        queue.dismiss(updated.last(), onlyTop = true)
        assertEquals(cards.last(), queue.cards(rows).single())
    }

    @Test fun timeoutDismissesOneChatAndCloseAllIncludesWaitingAndOverflow() {
        receive(1)
        assertFalse(receive(1))
        receive(2, 20)
        receive(3)
        receive(4, 40)
        receive(5, 50)
        receive(6, 60)
        val rows = listOf(row(5, 50), row(4, 40), row(3), row(2, 20), row(1))
        val cards = queue.cards(rows)
        assertEquals(listOf(50, 40, 10, 20), cards.map { it.chatId })
        assertEquals(2, cards[2].count)
        queue.dismiss(cards[2])
        assertEquals(listOf(50, 40, 20), queue.cards(rows).map { it.chatId })
        assertFalse(receive(3))
        queue.dismissAll()
        assertTrue(queue.cards(rows + row(6, 60)).isEmpty())
        assertFalse(receive(6, 60))
        assertTrue(receive(7))
        assertEquals(1, queue.cards(rows + row(7)).single().count)
    }

    @Test fun expiringAnOlderCardDoesNotDropALaterMessageWaitingForRoom() {
        receive(1)
        val first = queue.cards(listOf(row(1))).single()
        receive(2)
        queue.dismiss(first)
        assertEquals("text 2", queue.cards(listOf(row(2), row(1))).single().top.body)
        queue.dismissChat(10)
        assertTrue(queue.isEmpty)
    }

    @Test fun blankOrMismatchedDataDoesNotCreateAPlaceholder() {
        receive(1)
        assertTrue(queue.cards(listOf(row(1, 99))).isEmpty())
        assertTrue(queue.cards(listOf(row(1).copy(title = " "))).isEmpty())
        assertTrue(queue.cards(listOf(row(1).copy(body = null))).isEmpty())
        assertEquals(1, queue.cards(listOf(row(1))).size)
    }
}
