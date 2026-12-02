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
