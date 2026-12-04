package ua.com.merchik.merchik.features.rno

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.com.merchik.merchik.data.Database.Room.WPDataAdditional

class WorkRequestItemTest {
    @Test
    fun displaysRequestIdInsteadOfVisitIdAndUsesDirectoryNames() {
        val row = WPDataAdditional().apply {
            ID = 2975702
            codeDad2 = 1041226038234061812L
            clientId = 9382
            addrId = 38234
            comment = "Прийнято"
        }
        val item = WorkRequestItem.from(row, "Клієнт А", "Повна адреса")
        assertEquals(2975702L, item.id)
        assertEquals("Клієнт А", item.customer)
        assertEquals("Повна адреса", item.address)
        assertEquals("Прийнято", item.comment)
        assertEquals("38234", WorkRequestItem.from(row, null, null).address)
    }

    @Test
    fun statusReflectsTheStoredDecision() {
        val row = WPDataAdditional()
        fun status() = WorkRequestItem.from(row, null, null).status
        row.uploadStatus = 1
        assertEquals("Очікує відправлення", status())
        row.uploadStatus = 0
        row.action = 1
        assertEquals("Очікує рішення", status())
        row.confirmDecision = 1
        assertEquals("Підтверджено", status())
        row.action = 2
        assertEquals("Відхилено", status())
    }
}
