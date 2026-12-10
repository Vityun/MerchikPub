package ua.com.merchik.merchik.dataLayer.common

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeDismissalTest {
    @Test fun newlyFocusedSearchWaitsForKeyboardToOpenAndClose() = runBlocking {
        val visible = MutableStateFlow(false)
        val dismissal = launch(start = CoroutineStart.UNDISPATCHED) { visible.awaitImeDismissal() }
        assertTrue(dismissal.isActive)
        visible.value = true
        yield()
        assertTrue(dismissal.isActive)
        visible.value = false
        yield()
        assertTrue(dismissal.isCompleted)
    }

    @Test fun searchFocusedWithKeyboardAlreadyOpenDetectsFirstDismissal() = runBlocking {
        val visible = MutableStateFlow(true)
        val dismissal = launch(start = CoroutineStart.UNDISPATCHED) { visible.awaitImeDismissal() }
        assertTrue(dismissal.isActive)
        visible.value = false
        yield()
        assertTrue(dismissal.isCompleted)
    }

    @Test fun closingKeyboardAfterFocusLossDoesNotAffectTheNextSession() = runBlocking {
        val visible = MutableStateFlow(true)
        var staleDismissal = false
        val first = launch(start = CoroutineStart.UNDISPATCHED) {
            visible.awaitImeDismissal()
            staleDismissal = true
        }
        first.cancelAndJoin()
        visible.value = false
        val second = launch(start = CoroutineStart.UNDISPATCHED) { visible.awaitImeDismissal() }
        assertTrue(second.isActive)
        visible.value = true
        yield()
        visible.value = false
        yield()
        assertTrue(second.isCompleted)
        assertFalse(staleDismissal)
    }
}
