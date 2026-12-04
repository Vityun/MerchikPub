package ua.com.merchik.merchik.features.rno

import androidx.annotation.Keep
import ua.com.merchik.merchik.Clock
import ua.com.merchik.merchik.data.Database.Room.WPDataAdditional
import ua.com.merchik.merchik.dataLayer.DataObjectUI

// MainUI reads these field names through Gson, including the "id" used by the chat filter.
@Keep
data class WorkRequestItem(
    val id: Long = 0,
    val date: String = "",
    val customer: String = "",
    val address: String = "",
    val status: String = "",
    val comment: String = ""
) : DataObjectUI {
    override fun getPreferredFieldOrder() = listOf("id", "date", "customer", "address", "status", "comment")

    fun fieldTitle(key: String) = when (key) {
        "id" -> "Номер заявки"
        "date" -> "Дата"
        "customer" -> "Клієнт"
        "address" -> "Адреса"
        "status" -> "Статус"
        "comment" -> "Коментар"
        else -> key
    }

    companion object {
        fun from(row: WPDataAdditional, customer: String?, address: String?) = WorkRequestItem(
            id = row.ID,
            date = if (row.dt > 0) Clock.getHumanTimeDDMMYYYY(row.dt) else "",
            customer = customer.orEmpty().ifBlank { row.clientId.takeIf { it > 0 }?.toString().orEmpty() },
            address = address.orEmpty().ifBlank { row.addrId.takeIf { it > 0 }?.toString().orEmpty() },
            status = when {
                row.action == 2 -> "Відхилено"
                row.action == 1 && row.confirmDecision == 1 -> "Підтверджено"
                row.uploadStatus == 1 -> "Очікує відправлення"
                else -> "Очікує рішення"
            },
            comment = row.comment.orEmpty()
        )
    }
}
