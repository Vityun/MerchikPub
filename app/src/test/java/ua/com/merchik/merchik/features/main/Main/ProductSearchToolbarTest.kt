package ua.com.merchik.merchik.features.main.Main

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import ua.com.merchik.merchik.dataLayer.common.FilterAndSortResult
import ua.com.merchik.merchik.dataLayer.common.filterAndSortDataItems
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.TextField

class ProductSearchToolbarTest {
    private val products = listOf(product(1, "Сік яблучний", "12345"), product(2, "Сік вишневий", "67890"))

    @Test
    fun focusedSearchShowsAddOnlyForNonblankQueriesWithNoProductMatches() {
        for (grouping in listOf(emptyList(), listOf(GroupingField(key = "nm")))) {
            val queries = listOf("", "Сік", "СІК 123", "СІК 1239", "СІК 12399", "СІК 678", "   ")
            val modes = queries.map { query ->
                val result = filterAndSortDataItems(products, null, emptyList(), grouping, null, null, query)
                searchToolbarMode(true, query, result.hasNoSearchMatches(query))
            }
            assertEquals(listOf(
                SearchToolbarMode.SEARCH_ONLY, SearchToolbarMode.SEARCH_ONLY, SearchToolbarMode.SEARCH_ONLY,
                SearchToolbarMode.SEARCH_WITH_ADD, SearchToolbarMode.SEARCH_WITH_ADD,
                SearchToolbarMode.SEARCH_ONLY, SearchToolbarMode.SEARCH_ONLY
            ), modes)
        }
    }

    @Test
    fun losingFocusRestoresActionsAndClearingTheQueryImmediatelyHidesTheHint() {
        assertEquals(SearchToolbarMode.ACTIONS, searchToolbarMode(false, "1239", true))
        assertEquals(SearchToolbarMode.SEARCH_ONLY, searchToolbarMode(true, "", true))
        assertEquals(SearchToolbarMode.SEARCH_ONLY, searchToolbarMode(true, "  ", true))
        assertEquals(SearchToolbarMode.SEARCH_ONLY, searchToolbarMode(true, "1239", false))
    }

    @Test
    fun anEmptyCatalogNeedsAnActualSearchAndAFilterFailureDoesNotOfferAdd() {
        val query = "123"
        val result = filterAndSortDataItems(emptyList(), null, emptyList(), emptyList(), null, null, query)
        assertEquals(SearchToolbarMode.SEARCH_WITH_ADD, searchToolbarMode(true, query, result.hasNoSearchMatches(query)))
        assertFalse(result.hasNoSearchMatches(""))
        val failure = FilterAndSortResult(emptyList(), emptyList(), false, false, false)
        assertFalse(failure.hasNoSearchMatches(query))
    }

    @Test
    fun pulseStartsOnEntryAndCanBeCancelledWhileWaitingForTheNextBurst() = runBlocking {
        var bursts = 0
        val job = launch(start = CoroutineStart.UNDISPATCHED) { repeatSearchAddPulse { bursts++ } }
        assertEquals(1, bursts)
        job.cancelAndJoin()
        assertEquals(1, bursts)
    }

    @Test
    fun threePulsesReturnTheButtonToItsNormalSize() {
        val scale = Animatable(1f)
        val frames = mutableListOf<Float>()
        val clock = object : MonotonicFrameClock {
            var frameNanos = 0L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                val result = onFrame(frameNanos)
                frames += scale.value
                frameNanos += 10_000_000L
                return result
            }
        }
        runBlocking(clock) { scale.animatePulseBurst(3) }

        assertEquals(3, frames.zipWithNext().count { (from, to) -> from > 0.85f && to <= 0.85f })
        assertEquals(1f, scale.value, 0f)
    }

    private fun product(id: Long, name: String, barcode: String): DataItemUI {
        val fields = listOf("nm" to name, "barcode" to barcode).map { (key, value) ->
            FieldValue(key, TextField(key, key), TextField(value, value))
        }
        return DataItemUI(emptyList(), fields, fields, selected = false, stableId = id)
    }
}
