package ua.com.merchik.merchik.features.main.chat

import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.features.main.Main.GroupMeta

internal data class ChatGroup(val meta: GroupMeta, val items: List<DataItemUI>)

internal fun groupChats(items: List<DataItemUI>, fieldKey: String): List<ChatGroup> {
    val groups = items.groupBy { item ->
        val value = item.rawFields.firstOrNull { it.key.equals(fieldKey, ignoreCase = true) }?.value
        val title = value?.value?.trim().orEmpty()
        // Distinct timestamps can have the same formatted minute.
        val id = if (value?.rawValue is Number) value.rawValue.toString() else title
        id to title
    }
    return groups.map { (value, members) ->
        val (id, title) = value
        ChatGroup(GroupMeta("$fieldKey:$id", title.ifEmpty { "—" }, 0, members.size), members)
    }
}
