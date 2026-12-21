package ua.com.merchik.merchik.features.main.Main

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.TextField

class TovarGroupSummaryTest {
    @Test fun countsUseUkrainianEndings() {
        assertEquals(listOf("Усього 2 товари", "Змінено 1 товар"), counts(2, 1))
        assertEquals(listOf("Усього 5 товарів", "Змінено 0 товарів"), counts(5, 0))
        assertEquals(listOf("Усього 14 товарів", "Змінено 11 товарів"), counts(14, 11))
        assertEquals(listOf("Усього 22 товари", "Змінено 21 товар"), counts(22, 21))
    }

    @Test fun onlyTotalIsShownWithoutReportMarkers() {
        assertEquals(listOf("Усього 3 товари"), counts(3, null))
    }

    @Test fun shortenedProductValuesUseTheSameEnding() {
        val items = (1..4).map { id ->
            val fields = listOf(FieldValue("article", TextField("", ""), TextField(id, id.toString())))
            DataItemUI(listOf(TovarDB()), fields, fields, selected = false, stableId = id.toLong())
        }
        val articles = buildGroupSummaryItem(items).fields.single { it.key == "article" }
        assertEquals("1, 2.. (усього 4 товари)", articles.value.value)
    }

    private fun counts(total: Int, changed: Int?): List<String> {
        val items = List(total) { index ->
            val fields = if (changed == null) emptyList() else {
                val flag = if (index < changed) "1" else "0"
                listOf(FieldValue("tovar_report_prepare_changed", TextField("", ""), TextField(flag, flag)))
            }
            DataItemUI(listOf(TovarDB()), fields, emptyList(), selected = false, stableId = index.toLong())
        }
        return buildGroupSummaryItem(items, forceColumnName = true).fields.map { it.field.value + it.value.value }
    }
}
