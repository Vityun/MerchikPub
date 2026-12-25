package ua.com.merchik.merchik.features.main.chat

import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatNoticeRow

private const val PREVIEW_MESSAGE_LIMIT = 3

internal data class ChatNotice(
    val message: ChatNoticeRow,
    val preview: Boolean,
    val previewArrival: Long? = null
) {
    val id get() = message.id
    val chatId get() = message.chatId
}

internal fun previewChatIds(chats: List<ChatListItem>): List<Int> {
    val recent = chats.filter { it.id > 0 && it.kolVsego > 0 && it.nm.isNotBlank() && it.lastMsg.isNotBlank() }
        .sortedByDescending { it.lastUpdate }
    val distinct = recent.distinctBy { NativeTextParser.parse(it.lastMsg).text.trim() }
    // These are preferences for selecting real chats, never values for the badge.
    val sizes = distinct.distinctBy { it.kolVsego }
    val preferred = listOf(1, 2, 5).mapNotNull { size -> sizes.firstOrNull { it.kolVsego == size } }
    val repeated = if (sizes.none { it.kolVsego > 1 }) recent.firstOrNull { it.kolVsego > 1 } else null
    return (preferred + listOfNotNull(repeated) + sizes + distinct + recent)
        .distinctBy { it.id }.take(PREVIEW_MESSAGE_LIMIT).map { it.id }
}

private fun ChatNoticeRow.hasContent() = !title.isNullOrBlank() && !body.isNullOrBlank()

private val noticeOrder = compareByDescending<ChatNotice> { it.previewArrival ?: it.message.timestamp }
    .thenByDescending { it.id }

internal fun List<ChatNotice>.visibleMessages(limit: Int): List<ChatNotice> =
    sortedWith(noticeOrder).take(limit)

// Visible timers keep their turn. Backlogged messages entering at the bottom start last.
internal fun List<ChatNotice>.expiryOrder(previous: List<Int>): List<Int> {
    val oldestFirst = asReversed().map { it.id }
    return (previous.filter { it in oldestFirst } + oldestFirst).distinct()
}

internal class ChatNoticePreview(rows: List<ChatNoticeRow>, startedAt: Long) {
    // Interleave the recent messages, oldest first within each conversation.
    private val pending = ArrayDeque<ChatNoticeRow>()
    private val receivedChats = mutableSetOf<Int>()
    private var nextAt = startedAt + 5_000L
    val finished get() = pending.isEmpty()

    init {
        val chats = rows.filter { it.hasContent() }.groupBy { it.chatId }.values
            .map { it.take(PREVIEW_MESSAGE_LIMIT).asReversed() }
            .sortedByDescending { it.size }
        rounds@ for (index in 0 until PREVIEW_MESSAGE_LIMIT) {
            for (chat in chats) {
                chat.getOrNull(index)?.let(pending::addLast)
                if (pending.size == PREVIEW_MESSAGE_LIMIT) break@rounds
            }
        }
    }

    fun delayMillis(now: Long) = (nextAt - now).coerceAtLeast(0L)

    // The toolbar counts chats even though every message has its own notification.
    fun recordArrival(chatId: Int): Int {
        receivedChats.add(chatId)
        return receivedChats.size
    }

    fun takeNext(now: Long): ChatNoticeRow? {
        if (finished || now < nextAt) return null
        // After a screen transition or a dialog, resume with one card, never a burst.
        nextAt = now + 4_000L
        return pending.removeFirst()
    }
}

internal fun List<ChatNotice>.addPreview(row: ChatNoticeRow, arrival: Long): List<ChatNotice> =
    this + ChatNotice(row.copy(readAt = 0L), preview = true, previewArrival = arrival)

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

    fun cards(rows: List<ChatNoticeRow>): List<ChatNotice> =
        rows.mapNotNull { row ->
            if (pending[row.id]?.chatId != row.chatId) return@mapNotNull null
            if (row.readAt > 0) pending.remove(row.id)
            if (row.readAt <= 0 && row.hasContent()) ChatNotice(row, preview = false) else null
        }

    // Test runs reuse real message IDs, but must never consume their live feedback.
    fun resetPreviewFeedback() = announcedPreviewIds.clear()

    fun takeFeedback(visible: List<ChatNotice>): Boolean {
        var fresh = false
        for (notice in visible) {
            val row = notice.message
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
        return fresh
    }

    // A later WebSocket event can still be waiting for its transaction when the old card expires.
    fun dismiss(card: ChatNotice) {
        if (!card.preview) pending.remove(card.id)
    }

    fun dismissChat(chatId: Int) {
        pending.values.removeAll { it.chatId == chatId }
    }

    fun dismissAll() = pending.clear()
}
