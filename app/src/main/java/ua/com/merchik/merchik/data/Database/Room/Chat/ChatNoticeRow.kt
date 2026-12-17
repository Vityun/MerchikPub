package ua.com.merchik.merchik.data.Database.Room.Chat

// The group may arrive in a separate exchange after the WebSocket message.
data class ChatNoticeRow(
    val id: Int,
    val chatId: Int,
    val title: String?,
    val body: String?,
    val timestamp: Long,
    val readAt: Long
)
