package ua.com.merchik.merchik.features.main.DBViewModels

import org.junit.Assert.*
import org.junit.Test
import ua.com.merchik.merchik.Globals.OptionControlName
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import java.time.Instant
import java.time.LocalDate
import java.util.Date

class FutureVisitProductEditsTest {
    private fun visit(id: Long, time: String) = WpDataDB().apply {
        code_dad2 = id; dt = Date.from(Instant.parse(time)); user_id = 8; addr_id = 7; client_id = "6"
    }

    @Test fun onlyLaterUnstartedVisitsInTheSameClientAddressAndPerformerAcrossThemes() {
        val source = visit(10, "2026-12-01T08:00:00Z")
        fun next() = visit(11, "2026-12-01T22:01:00Z").apply { theme_id = 99 }
        fun eligible(wp: WpDataDB) = FutureVisitProductEdits.eligible(source, wp)
        assertTrue(eligible(next()))
        assertFalse(eligible(visit(12, "2026-12-01T21:59:00Z")))
        assertFalse(eligible(next().apply { code_dad2 = 10 }))
        assertFalse(eligible(next().apply { user_id++ }))
        assertFalse(eligible(next().apply { addr_id++ }))
        assertFalse(eligible(next().apply { client_id = "other" }))
        assertFalse(eligible(next().apply { visit_start_dt = 1 }))
        assertFalse(eligible(next().apply { client_start_dt = 1 }))
        assertFalse(eligible(next().apply { visit_end_dt = 1 }))
        assertFalse(eligible(next().apply { status = 1 }))
    }

    @Test fun copiesOnlyChangesIncludingLinkedPricesAndExplicitClears() {
        val row = ReportPrepareDB().apply { setTovarId("P"); setNotes("old"); setFace("1"); setDtExpire("2026-12-31") }
        val before = RpField.snapshot(row)
        row.setPrice("25"); row.setPriceMin("25"); row.setPriceMax("25"); row.setDtExpire(null)
        row.setNotes(null); row.setUp("3"); row.setExpireLeft("4")
        row.setErrorId("5"); row.setErrorComment("new"); row.setTovarError("1")
        row.setAkciya("1"); row.setAkciyaId("7")
        val edits = ProductEdits().apply { record("P", before, row) }
        val target = ReportPrepareDB().apply {
            setID(77); setCodeDad2("next"); setTovarId("P"); setFace("8"); setNotes("note"); setAmount(11)
            setDtExpire("2027-01-01"); setAkciya("2")
        }
        assertTrue(edits.applyTo(target))
        assertEquals(listOf("25", "25", "25"), listOf(target.price, target.priceMin, target.priceMax))
        assertNull(target.getDtExpire())
        assertEquals("note", target.getNotes()); assertEquals("2", target.getAkciya())
        assertNull(target.getUp()); assertNull(target.getExpireLeft()); assertNull(target.getErrorId())
        assertNull(target.getErrorComment()); assertNull(target.getTovarError()); assertNull(target.getAkciyaId())
        assertEquals("8", target.face); assertEquals(11, target.amount)
        assertEquals("next", target.getCodeDad2()); assertEquals(77L, target.getID().toLong())
        assertFalse(edits.applyTo(target))
        assertFalse(edits.applyTo(ReportPrepareDB().apply { setTovarId("other") }))
    }

    @Test fun visitOnlyEditsNeverAskOrCopyEvenWhenRememberedOrPricesWereAutofilled() {
        val excluded = listOf(OptionControlName.UP, OptionControlName.NOTES, OptionControlName.ERROR_ID,
            OptionControlName.EXPIRE_LEFT, OptionControlName.AKCIYA, OptionControlName.AKCIYA_ID)
        for (remembered in listOf(false, true)) {
            val session = ProductEditTransferSession(10, { remembered }, { fail() },
                { _, _ -> throw AssertionError("Must not look for future visits") },
                { _, _, _ -> fail("Must not copy") }, { fail() })
            for (origin in excluded) {
                val row = ReportPrepareDB().apply { setTovarId("P") }
                val before = RpField.snapshot(row, origin)
                row.setPriceMin("25"); row.setPriceMax("25")
                val edits = ProductEdits().apply { record("P", before, row) }
                session.submit(edits)
                assertNull(session.prompt.value)
            }
        }
    }

    @Test fun typingBackToInitialValueProducesNoTransfer() {
        val row = ReportPrepareDB().apply { setTovarId("P") }
        val edits = ProductEdits()
        for (value in listOf("1", "12", null)) {
            val before = RpField.snapshot(row)
            row.setPrice(value)
            edits.record("P", before, row)
        }
        assertTrue(edits.products.isEmpty())
    }

    @Test fun refuseNeverOptsInAndOnlyConfirmedReportSkipsTheNextQuestion() {
        val enabled = mutableSetOf<Long>()
        val writes = mutableListOf<Long>()
        val targets = listOf(ProductEditTarget(99, LocalDate.of(2026, 12, 3), setOf("P")))
        fun session(id: Long) = ProductEditTransferSession(id, { id in enabled }, { enabled.add(id) },
            { _, _ -> targets }, { source, _, _ -> writes.add(source) }, { fail("Unexpected error") })
        val row = ReportPrepareDB().apply { setTovarId("P") }
        val before = RpField.snapshot(row)
        row.setPrice("20")
        val edits = ProductEdits().apply { record("P", before, row) }
        val first = session(10)
        first.submit(edits)
        val refused = requireNotNull(first.prompt.value)
        first.submit(edits)
        first.answer(refused, false, remember = true)
        assertTrue(enabled.isEmpty()); assertTrue(writes.isEmpty())
        val accepted = requireNotNull(first.prompt.value)
        first.answer(accepted, true, remember = true)
        first.answer(accepted, false) // Dismiss callback following the confirm button.
        session(10).also { it.submit(edits); assertNull(it.prompt.value) }
        session(11).also { it.submit(edits); assertNotNull(it.prompt.value) }
        assertEquals(listOf(10L, 10L), writes)
    }

    @Test fun noMatchingProductDoesNotPromptOrCopy() {
        val session = ProductEditTransferSession(10, { false }, { fail() },
            { _, _ -> emptyList() }, { _, _, _ -> fail() }, { fail() })
        val row = ReportPrepareDB().apply { setTovarId("P") }
        val before = RpField.snapshot(row)
        row.setPrice("22")
        var completed = false
        session.submit(ProductEdits().apply { record("P", before, row) }) { completed = true }
        assertTrue(completed); assertNull(session.prompt.value)
    }
}
