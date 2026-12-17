package ua.com.merchik.merchik.dialogs

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PhotoTransferGateTest {
    @Test fun foregroundAndBulkShareOneSlotAndATapDoesNotWaitForTheBatch() = runBlocking {
        val gate = PhotoTransferGate()
        val order = mutableListOf<String>()
        val finishWrite = CompletableDeferred<Unit>()
        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.runBackground {
                order += "planogram"
                finishWrite.await()
                order += "committed"
            }
        }
        val waiting = List(100) { index ->
            launch(start = CoroutineStart.UNDISPATCHED) {
                gate.runBackground { order += "bulk-$index" }
            }
        }
        val tap = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.run(true) { order += "original" }
        }
        val card = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.run(false) { order += "preview" }
        }
        assertEquals(listOf("planogram"), order)
        finishWrite.complete(Unit)
        (waiting + listOf(first, tap, card)).joinAll()
        assertEquals(listOf("planogram", "committed", "original", "preview"), order.take(4))
        assertEquals(104, order.size)
    }

    @Test fun failedBackgroundTransferReleasesBothLocks() = runBlocking {
        val gate = PhotoTransferGate()
        val failed = runCatching { gate.runBackground { error("connection reset") } }
        assertFalse(failed.isSuccess)
        assertEquals("sample", gate.runBackground { "sample" })
        assertEquals("report", gate.run(false) { "report" })
    }

    @Test fun fastScrollDropsWaitingThumbnailsAndOpenWinsNextSlot() = runBlocking {
        val gate = PhotoTransferGate()
        val received = mutableListOf<String>()
        val finishFirst = CompletableDeferred<Unit>()
        val firstCard = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.run(false) {
                received += "first"
                finishFirst.await()
            }
            error("A recycled card must not receive the result")
        }
        val scrolledAway = List(1000) {
            launch(start = CoroutineStart.UNDISPATCHED) { gate.run(false) { received += "offscreen" } }
        }
        val visible = launch(start = CoroutineStart.UNDISPATCHED) { gate.run(false) { received += "visible" } }
        val tapped = launch(start = CoroutineStart.UNDISPATCHED) { gate.run(true) { received += "original" } }
        firstCard.cancel()
        scrolledAway.forEach { it.cancel() }
        yield()
        assertEquals(listOf("first"), received)
        finishFirst.complete(Unit)
        (scrolledAway + listOf(firstCard, visible, tapped)).joinAll()
        assertEquals(listOf("first", "original", "visible"), received)
    }

    @Test fun dismissedOriginalDoesNotStartAndFailureReleasesSlot() = runBlocking {
        val gate = PhotoTransferGate()
        val finish = CompletableDeferred<Unit>()
        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            val result = runCatching { gate.run(true) { finish.await(); error("HTTP error") } }
            assertFalse(result.isSuccess)
        }
        val stale = launch(start = CoroutineStart.UNDISPATCHED) {
            gate.run(true) { error("Closed dialog requested an original") }
        }
        stale.cancel()
        finish.complete(Unit)
        joinAll(first, stale)
        assertEquals("retry", gate.run(true) { "retry" })
    }
}
