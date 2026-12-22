package ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers

import org.junit.Assert.*
import org.junit.Test

class InlinePriceDraftsTest {
    @Test fun linkedDraftShowsBothPricesAndRefusalPreservesBothOriginals() {
        for (field in listOf(current, before)) {
            val original = InlinePriceValues("80", "100", "Product", priceMax = "110", averageSalary = 1000, linked = true)
            val fixture = Fixture().apply { prices = original }
            val controller = fixture.controller()
            controller.change(field, "1")
            controller.change(field, "200")
            val preview = controller.drafts.value.getValue(field).prices
            assertEquals(listOf("200", "200", "200"), listOf(preview.price, preview.priceMin, preview.priceMax))
            controller.finish(field)
            val warning = controller.nextError()!!
            assertFalse(warning.draft.invalidPrice)
            controller.refuseDiscount(warning)
            assertEquals(original, fixture.prices)
            assertEquals(0, fixture.writes)
            assertTrue(controller.drafts.value.isEmpty())
        }
    }

    @Test fun aNewLinkedEditSupersedesTheOtherFieldsDeferredWarning() {
        val fixture = Fixture().apply { prices = InlinePriceValues("10", "10", "Product", averageSalary = 1000, linked = true) }
        val controller = fixture.controller()
        controller.change(current, "200")
        controller.finish(current)
        val stale = controller.nextError()!!
        controller.change(before, "20")
        controller.approveDiscount(stale)
        controller.finish(before)
        assertEquals(1, fixture.writes)
        assertNull(controller.nextError())
        assertTrue(controller.drafts.value.isEmpty())
    }

    @Test
    fun clearingProductsDiscardsOnlyTheirDraftsAndDeferredWarnings() {
        val other = before.copy(itemId = 2, tovarId = "20")
        val fixture = Fixture().apply { stored = mapOf(before to "1", other to "2") }
        val controller = fixture.controller()
        val oldError = controller.nextError()!!
        controller.markShown(oldError)

        controller.discardProducts(setOf("10"))
        assertEquals(setOf(other), controller.drafts.value.keys)
        assertEquals(mapOf(other to "2"), fixture.stored)
        controller.approveDiscount(oldError)
        controller.finish(before)
        controller.finishAll()
        assertEquals(other, controller.nextError()!!.field)
        assertEquals(0, fixture.writes)
        assertTrue(fixture.completed.isEmpty())
    }

    @Test
    fun clearingProductsCancelsCompletionOfAlreadySavedPrices() {
        val fixture = Fixture()
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "1234")
        assertEquals(1, fixture.writes)
        controller.discardProducts(setOf("10"))
        controller.finishAll()
        assertEquals(1, fixture.writes)
        assertTrue(fixture.completed.isEmpty())
        assertTrue(fixture.stored.isEmpty())
        assertNull(controller.nextError())
    }

    @Test
    fun clearingProductsRemovesStaleFocusRequest() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finish(before)
        controller.refuseDiscount(controller.nextError()!!)
        assertEquals(before, controller.focusRequest.value)
        controller.discardProducts(setOf("10"))
        assertNull(controller.focusRequest.value)
        assertTrue(fixture.stored.isEmpty())
    }

    @Test
    fun equalPricesSaveWithoutWarningAndWithoutChangingStorageFormat() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "95.90", "Product", 20) }
        val controller = fixture.controller()
        controller.change(current, "95.9")
        assertEquals("95.9", fixture.prices.price)
        controller.change(before, "95.899999")
        assertEquals("95.899999", fixture.prices.priceMin)
        controller.finishAll()
        assertNull(controller.nextError())
        assertTrue(controller.drafts.value.isEmpty())
        assertEquals(2, fixture.writes)
    }

    @Test
    fun disablingPromotionBeforeDeferredWarningAllowsSavingTheDraft() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finishAll()
        fixture.prices = fixture.prices.copy(discountPercent = 0)
        assertNull(controller.nextError())
        assertEquals("300", fixture.prices.priceMin)
        assertTrue(fixture.stored.isEmpty())
        controller.change(before, "79")
        controller.finishAll()
        assertTrue(controller.nextError()!!.draft.invalidPrice)
    }

    @Test
    fun discountWarningRetainsPromotionNameAndProductLabelWhenEditingBeforePrice() {
        val fixture = Fixture()
        fixture.prices = InlinePriceValues("80", "100", "(10) Juice 0.95 l", 20, "Summer 20%")
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finish(before)
        val prices = controller.nextError()!!.draft.prices
        assertEquals("(10) Juice 0.95 l", prices.product)
        assertEquals("Summer 20%", prices.discountCheck().promotionName)
        assertEquals("60", prices.discountCheck().expectedDiscountText())
    }

    private val current = InlinePriceField(1, "price", "10", false)
    private val before = InlinePriceField(1, "price_before_promotion", "10", true)

    @Test fun refusingHighPricePreservesOriginalPricesWithoutRequestingFocusOrScroll() {
        for (field in listOf(current, before)) {
            val f = Fixture().apply { prices = InlinePriceValues("40", "0", "Product", averageSalary = 15700) }
            val editor = f.controller()
            listOf("7", "78", "786").forEach { editor.change(field, it) }
            assertNull(editor.nextError())
            editor.finish(field)
            val warning = editor.nextError()!!
            assertEquals("785", warning.draft.exceededLimit!!.toPlainString())
            editor.markShown(warning)
            editor.refuseDiscount(warning)
            assertNull(editor.focusRequest.value)
            assertTrue(f.stored.isEmpty())
            assertEquals(0, f.writes)
            assertEquals("40", f.prices.price)
            assertEquals("0", f.prices.priceMin)
        }
    }

    @Test fun salaryApprovalUsesTheLimitShownAndSavesCurrentValueOnlyOnce() {
        val f = Fixture().apply { prices = InlinePriceValues("40", "0", "Product", averageSalary = 15700) }
        val editor = f.controller()
        editor.change(current, "900")
        editor.finish(current)
        val old = editor.nextError()!!
        f.prices = f.prices.copy(averageSalary = 16000)
        editor.approveDiscount(old)
        assertEquals(0, f.writes)
        val fresh = editor.nextError()!!
        assertEquals("800", fresh.draft.exceededLimit!!.toPlainString())
        editor.approveDiscount(fresh)
        editor.finishAll()
        assertEquals(1, f.writes)
        assertEquals("900", f.prices.price)
        assertNull(editor.nextError())
    }

    @Test fun currentPriceAtLimitDoesNotWarnAboutAnUneditedHighBeforePrice() {
        val f = Fixture().apply { prices = InlinePriceValues("40", "900", "Product", averageSalary = 15700) }
        val editor = f.controller()
        editor.change(current, "785")
        editor.finish(current)
        assertNull(editor.nextError())
        assertEquals("785", f.prices.price)
    }

    private class Fixture {
        var prices = InlinePriceValues("1234", "1235", "Product")
        var stored = emptyMap<InlinePriceField, String>()
        var writes = 0
        var rejectWrite = false
        var promotion = "0"
        var priceMax = "0"
        val completed = mutableListOf<InlinePriceField>()

        fun controller(autoFill: Boolean = false) = InlinePriceDrafts(stored, { prices }, { field, value ->
            if (rejectWrite) false else {
                prices = if (field.beforePromotion) prices.copy(priceMin = value, priceMax = value) else prices.copy(price = value)
                writes++
                true
            }
        }, { stored = it }, onInputFinished = { field ->
            completed.add(field)
            if (autoFill && !field.beforePromotion) {
                PriceSaveGuard.missingPricesForNoPromotion(promotion, prices.price, prices.priceMin, priceMax)?.let {
                    prices = prices.copy(priceMin = it, priceMax = it)
                    priceMax = it
                }
            }
        })
    }

    @Test
    fun noPromotionSelectedFirstFillsBothPricesOnlyAfterFullInput() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("0", "0", "Product")
        }
        val controller = fixture.controller(autoFill = true)
        for (value in listOf("2", "20", "20.5", "20.50")) {
            controller.change(current, value)
            assertEquals(value, fixture.prices.price)
            assertEquals("0", fixture.prices.priceMin)
            assertEquals("0", fixture.priceMax)
            assertTrue(fixture.completed.isEmpty())
            assertTrue(controller.drafts.value.isEmpty())
        }
        controller.finish(current)
        assertEquals("20.50", fixture.prices.priceMin)
        assertEquals("20.50", fixture.priceMax)
        assertNull(controller.nextError())
        controller.finish(current)
        controller.finishAll()
        assertEquals(listOf(current), fixture.completed)
    }

    @Test
    fun pauseCompletesAlreadySavedPriceWithoutRemainingDraft() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("0", "0", "Product")
        }
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "20")
        assertTrue(controller.drafts.value.isEmpty())
        controller.finishAll()
        assertEquals("20", fixture.prices.priceMin)
        assertEquals("20", fixture.priceMax)
        assertEquals(listOf(current), fixture.completed)
    }

    @Test
    fun incompleteCurrentPriceFillsBothPricesAfterDecimalIsFinished() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("0", "0", "Product")
        }
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "20.")
        assertEquals("0", fixture.prices.price)
        controller.finishAll()
        assertEquals("20", fixture.prices.price)
        assertEquals("20", fixture.prices.priceMin)
        assertEquals("20", fixture.priceMax)
        assertEquals(listOf(current), fixture.completed)
    }

    @Test
    fun completionPreservesPricesEnteredInAnotherEditor() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("0", "0", "Product")
        }
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "20")
        fixture.prices = fixture.prices.copy(priceMin = "30")
        fixture.priceMax = "35"
        controller.finishAll()
        assertEquals("30", fixture.prices.priceMin)
        assertEquals("35", fixture.priceMax)
    }

    @Test
    fun completionDoesNotFillPricesIfPromotionWasEnabledAgain() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("0", "0", "Product")
        }
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "20")
        fixture.promotion = "1"
        controller.finishAll()
        assertEquals("0", fixture.prices.priceMin)
        assertEquals("0", fixture.priceMax)
    }

    @Test
    fun rejectedSaveCompletesOnlyAfterSuccessfulRetry() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("0", "0", "Product")
            rejectWrite = true
        }
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "20")
        controller.finishAll()
        assertTrue(fixture.completed.isEmpty())
        assertEquals("0", fixture.prices.priceMin)
        fixture.rejectWrite = false
        assertNull(controller.nextError())
        assertEquals("20", fixture.prices.priceMin)
        assertEquals("20", fixture.priceMax)
        assertEquals(listOf(current), fixture.completed)
    }

    @Test
    fun clearingCurrentPriceDoesNotFillBeforePrices() {
        val fixture = Fixture().apply {
            promotion = "2"
            prices = InlinePriceValues("20", "0", "Product")
        }
        val controller = fixture.controller(autoFill = true)
        controller.change(current, "")
        controller.finishAll()
        assertEquals("0", fixture.prices.price)
        assertEquals("0", fixture.prices.priceMin)
        assertEquals("0", fixture.priceMax)
    }

    @Test
    fun invalidPrefixesStayInDraftWithoutSavingOrRequestingDialogs() {
        val fixture = Fixture()
        val controller = fixture.controller()
        for (value in listOf("1", "12", "123")) {
            controller.change(before, value)
            assertEquals(value, controller.drafts.value[before]?.value)
            assertTrue(controller.drafts.value.getValue(before).invalidPrice)
            assertEquals(value, fixture.stored[before])
            assertNull(controller.nextError())
        }
        assertEquals(0, fixture.writes)
        controller.change(before, "1235")
        assertEquals(1, fixture.writes)
        assertTrue(controller.drafts.value.isEmpty())
        assertTrue(fixture.stored.isEmpty())
    }

    @Test
    fun currentPriceUsesTheSameDraftValidation() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(current, "1236")
        assertTrue(controller.drafts.value.getValue(current).invalidPrice)
        assertEquals("1234", fixture.prices.price)
        controller.finish(current)
        assertEquals("1236", controller.nextError()?.draft?.prices?.price)
    }

    @Test
    fun blurEnterAndPauseDoNotDuplicateTheSameError() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(before, "1")
        controller.finish(before)
        controller.finishAll()
        val error = controller.nextError()!!
        controller.markShown(error)
        controller.finish(before)
        controller.finishAll()
        assertNull(controller.nextError())
        assertEquals("1", fixture.stored[before])
        controller.change(before, "12")
        controller.finish(before)
        assertEquals("12", controller.nextError()?.draft?.value)
    }

    @Test
    fun deferredErrorIsRevalidatedAgainstFreshDatabasePrices() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(before, "1000")
        controller.finishAll()
        fixture.prices = fixture.prices.copy(price = "900")
        assertNull(controller.nextError())
        assertEquals("1000", fixture.prices.priceMin)
        assertTrue(fixture.stored.isEmpty())
    }

    @Test
    fun draftAndDeferredErrorSurviveControllerRecreation() {
        val fixture = Fixture()
        fixture.controller().change(before, "12")
        val restored = fixture.controller()
        assertEquals("12", restored.drafts.value[before]?.value)
        assertEquals("12", restored.nextError()?.draft?.value)
        assertEquals("1235", fixture.prices.priceMin)
    }

    @Test
    fun refreshDoesNotReplaceDraftWithPersistedValue() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(before, "12")
        fixture.prices = fixture.prices.copy(priceMin = "1500")
        controller.revalidate()
        assertEquals("12", controller.drafts.value[before]?.value)
        assertTrue(controller.drafts.value.getValue(before).invalidPrice)
    }

    @Test
    fun incompleteDecimalIsKeptUntilEditingEnds() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(before, "1500.")
        assertEquals(0, fixture.writes)
        assertEquals("1500.", fixture.stored[before])
        controller.finishAll()
        assertEquals("1500", fixture.prices.priceMin)
        assertTrue(fixture.stored.isEmpty())
    }

    @Test
    fun zeroCanStillBeSavedInBothFields() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(before, "0")
        controller.change(current, "0")
        assertEquals("0", fixture.prices.price)
        assertEquals("0", fixture.prices.priceMin)
        assertEquals(2, fixture.writes)
        assertTrue(fixture.stored.isEmpty())
    }

    @Test
    fun deletingEitherPriceImmediatelySavesZero() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(current, "")
        assertEquals("0", fixture.prices.price)
        controller.change(before, "")
        assertEquals("0", fixture.prices.priceMin)
        assertEquals(2, fixture.writes)
        assertTrue(fixture.stored.isEmpty())
        controller.finishAll()
        assertNull(controller.nextError())
    }

    @Test
    fun clearingAnInvalidDraftSavesZeroAndRemovesThePendingError() {
        val fixture = Fixture()
        val controller = fixture.controller()
        controller.change(before, "1")
        controller.finish(before)
        controller.change(before, "")
        assertEquals("0", fixture.prices.priceMin)
        assertTrue(controller.drafts.value.isEmpty())
        assertNull(controller.nextError())
    }

    @Test
    fun previouslyStoredEmptyDraftIsRestoredAsZero() {
        val fixture = Fixture()
        fixture.stored = mapOf(before to "")
        val controller = fixture.controller()
        assertNull(controller.nextError())
        assertEquals("0", fixture.prices.priceMin)
        assertTrue(fixture.stored.isEmpty())
    }

    @Test
    fun rejectedTransactionDoesNotLoseDraft() {
        val fixture = Fixture()
        fixture.rejectWrite = true
        val controller = fixture.controller()
        controller.change(before, "1500")
        controller.finishAll()
        assertEquals("1500", fixture.stored[before])
        assertNotNull(controller.nextError())
        assertEquals("1235", fixture.prices.priceMin)
    }

    @Test
    fun discountWarningStaysInDraftUntilEditingEndsAndCanBeOverridden() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        assertTrue(controller.drafts.value.getValue(before).invalidDiscount)
        assertNull(controller.nextError())
        assertEquals("100", fixture.prices.priceMin)
        controller.finish(before)
        val error = controller.nextError()!!
        controller.markShown(error)
        controller.approveDiscount(error)
        assertEquals("300", fixture.prices.priceMin)
        assertEquals(1, fixture.writes)
        assertTrue(fixture.stored.isEmpty())
        assertNull(controller.nextError())
        assertEquals(listOf(before), fixture.completed)
    }

    @Test
    fun refusalDiscardsOnlyLastFieldAndRequestsItsFocus() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finishAll()
        controller.refuseDiscount(controller.nextError()!!)
        assertEquals("100", fixture.prices.priceMin)
        assertEquals("80", fixture.prices.price)
        assertEquals(0, fixture.writes)
        assertTrue(fixture.stored.isEmpty())
        assertEquals(before, controller.focusRequest.value)
        controller.focusRestored(before)
        assertNull(controller.focusRequest.value)
        controller.finishAll()
        assertTrue(fixture.completed.isEmpty())
    }

    @Test
    fun discountedDraftSurvivesBackgroundAndRecreation() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(current, "90.01")
        controller.finishAll()
        val restored = fixture.controller()
        assertTrue(restored.nextError()!!.draft.invalidDiscount)
        assertEquals("80", fixture.prices.price)
    }

    @Test
    fun changedPercentageInvalidatesPendingApproval() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finish(before)
        val error = controller.nextError()!!
        controller.markShown(error)
        fixture.prices = fixture.prices.copy(discountPercent = 10)
        controller.approveDiscount(error)
        assertEquals(0, fixture.writes)
        assertEquals(10, controller.nextError()!!.draft.prices.discountPercent)
    }

    @Test
    fun approvalCannotBypassOldPriceOrderErrorAfterOtherPriceChanges() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finish(before)
        val error = controller.nextError()!!
        fixture.prices = fixture.prices.copy(price = "400")
        controller.approveDiscount(error)
        assertEquals(0, fixture.writes)
        val pending = controller.nextError()!!.draft
        assertTrue(pending.invalidPrice)
        assertFalse(pending.invalidDiscount)
    }

    @Test
    fun correctingDiscountWarningSavesWithoutDialogAndZeroStillClearsBothPrices() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(current, "9")
        assertEquals(0, fixture.writes)
        controller.change(current, "83")
        assertEquals("83", fixture.prices.price)
        assertTrue(controller.drafts.value.isEmpty())
        controller.change(current, "")
        controller.change(before, "")
        assertEquals("0", fixture.prices.price)
        assertEquals("0", fixture.prices.priceMin)
        controller.finishAll()
        assertNull(controller.nextError())
    }

    @Test
    fun refusingAnOldWarningDoesNotDiscardANewerDraft() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finish(before)
        val oldError = controller.nextError()!!
        controller.change(before, "310")
        controller.refuseDiscount(oldError)
        assertEquals("310", fixture.stored[before])
        assertNull(controller.focusRequest.value)
    }

    @Test
    fun rejectedConfirmedWriteKeepsDraftAndRequestsAnotherMessage() {
        val fixture = Fixture().apply { prices = InlinePriceValues("80", "100", "Product", 20) }
        val controller = fixture.controller()
        controller.change(before, "300")
        controller.finish(before)
        val error = controller.nextError()!!
        controller.markShown(error)
        fixture.rejectWrite = true
        controller.approveDiscount(error)
        assertEquals("300", fixture.stored[before])
        assertNotNull(controller.nextError())
        assertEquals("100", fixture.prices.priceMin)
    }
}
