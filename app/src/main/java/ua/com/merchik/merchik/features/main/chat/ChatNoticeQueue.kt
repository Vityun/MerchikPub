package ua.com.merchik.merchik.features.main.chat

import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatNoticeRow

internal data class ChatNotice(
    val messages: List<ChatNoticeRow>,
    val preview: Boolean,
    val previewArrival: Long? = null
) {
    val top get() = messages.first()
    val chatId get() = top.chatId
    val count get() = messages.size

    fun withoutTop(): ChatNotice? = if (count == 1) null else copy(messages = messages.subList(1, count))
}

internal fun previewChatIds(chats: List<ChatListItem>): List<Int> {
    val recent = chats.filter { it.id > 0 && it.kolVsego > 0 && it.nm.isNotBlank() && it.lastMsg.isNotBlank() }
        .sortedByDescending { it.lastUpdate }
    val distinct = recent.distinctBy { NativeTextParser.parse(it.lastMsg).text.trim() }
    // These are preferences for selecting real chats, never values for the badge.
    val sizes = distinct.distinctBy { it.kolVsego }
    val preferred = listOf(1, 2, 5).mapNotNull { size -> sizes.firstOrNull { it.kolVsego == size } }
    val repeated = if (sizes.none { it.kolVsego > 1 }) recent.firstOrNull { it.kolVsego > 1 } else null
    return (preferred + listOfNotNull(repeated) + sizes + distinct + recent).distinctBy { it.id }.take(3).map { it.id }
}

// Both DAO queries order the most recent message first, breaking timestamp ties by id.
internal fun groupNotices(rows: List<ChatNoticeRow>, preview: Boolean): List<ChatNotice> =
    rows.filter { !it.title.isNullOrBlank() && !it.body.isNullOrBlank() }
        .groupBy { it.chatId }.values.map { ChatNotice(it, preview) }

internal val noticeOrder = compareBy<ChatNotice> { it.previewArrival ?: it.top.timestamp }.thenBy { it.top.id }

internal class ChatNoticePreview(rows: List<ChatNoticeRow>, startedAt: Long) {
    // Interleave the recent messages, oldest first within each conversation.
    private val pending = ArrayDeque<ChatNoticeRow>()
    private var nextAt = startedAt + 7_000L
    val finished get() = pending.isEmpty()

    init {
        val chats = groupNotices(rows, preview = true)
            .map { it.messages.take(5).asReversed() }
            .sortedByDescending { it.size }
        for (index in 0 until (chats.firstOrNull()?.size ?: 0)) {
            chats.forEach { chat -> chat.getOrNull(index)?.let(pending::addLast) }
        }
    }

    fun delayMillis(now: Long) = (nextAt - now).coerceAtLeast(0L)

    fun takeNext(now: Long): ChatNoticeRow? {
        if (finished || now < nextAt) return null
        // After a screen transition or a dialog, resume with one card, never a burst.
        nextAt = now + 2_000L
        return pending.removeFirst()
    }
}

internal fun List<ChatNotice>.addPreview(row: ChatNoticeRow, arrival: Long): List<ChatNotice> {
    val previous = firstOrNull { it.chatId == row.chatId }
    val card = ChatNotice(listOf(row.copy(readAt = 0L)) + previous?.messages.orEmpty(),
        preview = true, previewArrival = arrival)
    return listOf(card) + filterNot { it.chatId == row.chatId }
}

// Only live events are candidates. Room decides when each one is ready and still unread.
internal class ChatNoticeQueue {
    private class Pending(val chatId: Int, var announced: Boolean = false)

    private val seen = linkedSetOf<Int>()
    private val pending = linkedMapOf<Int, Pending>()
    private val announcedPreviewIds = mutableSetOf<Int>()
    val ids get() = pending.keys.toList()
    val isEmpty get() = pending.isEmpty()

    fun receive(
        id: Int, chatId: Int, userId: Int, sender: Int, recipient: Int, readAt: Long, open: Boolean
    ): Boolean {
        if (id <= 0 || chatId <= 0 || userId <= 0 || sender == userId ||
            (recipient > 0 && recipient != userId) || !seen.add(id)) return false
        if (seen.size > 1024) seen.remove(seen.first())
        if (open || readAt > 0) return false
        pending[id] = Pending(chatId)
        // Keep the Room IN clause bounded even if some groups never sync.
        if (pending.size > 500) pending.remove(pending.keys.first())
        return true
    }

    fun cards(rows: List<ChatNoticeRow>): List<ChatNotice> {
        val ready = rows.filter { row ->
            if (pending[row.id]?.chatId != row.chatId) return@filter false
            if (row.readAt > 0) pending.remove(row.id)
            row.readAt <= 0
        }
        return groupNotices(ready, preview = false)
    }

    // Test runs reuse real message IDs, but must never consume their live feedback.
    fun resetPreviewFeedback() = announcedPreviewIds.clear()

    // A visible deck announces its whole batch once, not each card revealed by a swipe.
    fun takeFeedback(visible: List<ChatNotice>): Boolean {
        var fresh = false
        for (notice in visible) {
            for (row in notice.messages) {
                if (row.readAt > 0) continue
                if (notice.preview) {
                    if (announcedPreviewIds.add(row.id)) fresh = true
                    continue
                }
                val entry = pending[row.id] ?: continue
                if (entry.chatId != row.chatId || entry.announced) continue
                entry.announced = true
                fresh = true
            }
        }
        return fresh
    }

    // A later WebSocket event can still be waiting for its transaction when the old card expires.
    fun dismiss(card: ChatNotice, onlyTop: Boolean = false) {
        if (card.preview) return
        if (onlyTop) pending.remove(card.top.id) else card.messages.forEach { pending.remove(it.id) }
    }

    fun dismissChat(chatId: Int) {
        pending.values.removeAll { it.chatId == chatId }
    }

    fun dismissAll() = pending.clear()
}
