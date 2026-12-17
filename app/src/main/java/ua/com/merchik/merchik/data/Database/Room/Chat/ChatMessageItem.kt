package ua.com.merchik.merchik.data.Database.Room.Chat

import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.dataLayer.DataObjectUI
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.TextField
import ua.com.merchik.merchik.features.main.chat.ChatDateFormatter

// Projection for MainUI, not a Room entity. Only the two metadata fields are configurable.
data class ChatMessageItem(
    val id: Int = 0,
    val dt: Long = 0,
    val chatId: Int = 0,
    val text: String = "",
    val readAt: Long = 0
) : DataObjectUI {
    @delegate:Transient val content by lazy { NativeTextParser.parse(text) }
    @delegate:Transient val timeLabel by lazy { ChatDateFormatter.formatMessage(dt) }

    override fun getHidedFieldsOnUI() = "text,chatId,readAt,column_name,group_header,filter_select"
    override fun getPreferredFieldOrder() = listOf("id", "dt")

    fun fieldTitle(key: String) = when (key) {
        "id" -> "ID повідомлення"
        "dt" -> "Дата й час"
        else -> key
    }

    fun toDataItem(): DataItemUI {
        fun field(key: String, raw: Any, display: String = raw.toString()) =
            FieldValue(key, TextField(key, fieldTitle(key)), TextField(raw, display))

        val fields = listOf(field("id", id), field("dt", dt, timeLabel),
            field("text", content.text))
        return DataItemUI(listOf(this), rawFields = fields + field("chatId", chatId), fields = fields,
            selected = false, stableId = id.toLong())
    }
}
