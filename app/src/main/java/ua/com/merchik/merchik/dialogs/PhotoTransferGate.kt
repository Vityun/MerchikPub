package ua.com.merchik.merchik.dialogs

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class PhotoTransferGate {
    private val previews = Mutex()
    private val server = Mutex()

    suspend fun <T> run(full: Boolean, transfer: suspend () -> T): T {
        suspend fun next(): T = server.withLock {
            currentCoroutineContext().ensureActive()
            // The network request uses callbacks: keep the slot until the actual transfer finishes.
            withContext(NonCancellable) { transfer() }
        }
        // An explicit open does not have to wait behind a whole screen of thumbnails.
        val result = if (full) next() else previews.withLock { next() }
        currentCoroutineContext().ensureActive()
        return result
    }
}
