package ua.com.merchik.merchik

import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

object LogWriter {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val queue = MLogQueue()

    // LogCleaner replaces M_LOG at startup. Only start the single consumer afterwards.
    @JvmStatic
    fun afterLogCleanup(cacheDir: File) {
        scope.launch {
            val file = File(cacheDir, "M_LOG.txt")
            queue.drain(
                logcat = { Log.e("writeToMLOG", it) },
                append = { batch ->
                    try {
                        file.appendText(batch)
                    } catch (e: IOException) {
                        Log.e("LogError", "Cannot append M_LOG", e)
                    }
                }
            )
        }
    }

    @JvmStatic
    fun writeToLog(type: String?, place: String?, msg: String?) {
        queue.offer(type, place, msg)
    }

    @JvmStatic
    fun writeToLog(logRow: String?) {
        queue.offer(null, null, logRow, raw = true)
    }

    @JvmStatic
    fun afterPendingWrites(action: Runnable) {
        scope.launch(Dispatchers.Main) {
            queue.flush()
            action.run()
        }
    }
}

internal class MLogQueue(private val capacity: Int = 4096) {
    private data class Entry(
        val at: Long, val type: String?, val place: String?, val message: String?, val raw: Boolean,
        val barrier: CompletableDeferred<Unit>? = null
    )

    // Keep room for failures even during a burst of ordinary exchange messages.
    private val entries = Channel<Entry>(capacity + 64)
    private val pending = AtomicInteger()
    private val dropped = AtomicInteger()

    fun offer(type: String?, place: String?, message: String?, raw: Boolean = false, at: Long = System.currentTimeMillis()) {
        val admit = pending.incrementAndGet() <= capacity || type == "ERROR"
        if (!admit || entries.trySend(Entry(at, type, place, message, raw)).isFailure) {
            pending.decrementAndGet()
            dropped.incrementAndGet()
        }
    }

    suspend fun flush() {
        val barrier = CompletableDeferred<Unit>()
        entries.send(Entry(0L, null, null, null, false, barrier))
        barrier.await()
    }

    suspend fun drain(logcat: (String) -> Unit, append: (String) -> Unit) {
        val clock = SimpleDateFormat("yyyy-MM-dd HH:mm:ss:SSS", Locale.ROOT)
        for (first in entries) {
            val batch = StringBuilder()
            var entry = first
            var count = 0
            while (entry.barrier == null) {
                pending.decrementAndGet()
                batch.append(clock.format(Date(entry.at))).append(' ')
                if (entry.raw) {
                    batch.append(entry.message).append(' ')
                } else {
                    batch.append(entry.type).append(' ').append(entry.place).append(' ').append(entry.message)
                    logcat("${entry.type}, ${entry.place}, ${entry.message}")
                }
                batch.append('\n')
                if (++count >= 64 || batch.length >= 64 * 1024) break
                entry = entries.tryReceive().getOrNull() ?: break
            }
            val lost = dropped.getAndSet(0)
            if (lost > 0) {
                batch.append(clock.format(Date())).append(" WARN LogWriter/DROPPED count=").append(lost).append('\n')
            }
            if (batch.isNotEmpty()) append(batch.toString())
            entry.barrier?.complete(Unit)
        }
    }
}
