package ua.com.merchik.merchik

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MLogQueueTest {
    @Test fun keepsEventTimeAndFormatAcrossStartupAndFlush() = runBlocking {
        val queue = MLogQueue()
        val logcat = mutableListOf<String>()
        val output = mutableListOf<String>()
        val at = 1_700_000_000_123L
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss:SSS", Locale.ROOT).format(Date(at))
        queue.offer("INFO", "place", "one", at = at)
        queue.offer(null, null, "raw", raw = true, at = at)
        val writer = launch(Dispatchers.IO) { queue.drain({ logcat.add(it) }, { output.add(it) }) }
        try {
            withTimeout(5000) { queue.flush() }
            assertEquals(listOf("$time INFO place one\n$time raw \n"), output)
            assertEquals(listOf("INFO, place, one"), logcat)
            queue.offer("ERROR", "test", null)
            withTimeout(5000) { queue.flush() }
            assertTrue(output.last().endsWith(" ERROR test null\n"))
        } finally {
            writer.cancelAndJoin()
        }
    }

    @Test fun writesBurstsInOrderWithoutBlockingProducersAndReportsOverflow() = runBlocking {
        val queue = MLogQueue(130)
        repeat(132) { queue.offer("INFO", "test", it.toString()) }
        queue.offer("ERROR", "test", "kept")
        val batches = mutableListOf<String>()
        val writer = launch(Dispatchers.IO) { queue.drain({}, { batches.add(it) }) }
        try {
            withTimeout(5000) { queue.flush() }
            val lines = batches.joinToString("").lines()
            assertEquals((0..129).toList(), lines.filter { " INFO test " in it }.map { it.substringAfterLast(' ').toInt() })
            assertEquals(1, lines.count { it.endsWith(" ERROR test kept") })
            assertEquals(1, lines.count { it.endsWith(" WARN LogWriter/DROPPED count=2") })
            assertTrue(batches.size < 10)
        } finally {
            writer.cancelAndJoin()
        }
    }

    @Test fun concurrentProducersKeepTheirOwnOrderAcrossFlushes() = runBlocking {
        val queue = MLogQueue()
        val output = StringBuilder()
        val writer = launch(Dispatchers.IO) { queue.drain({}, { output.append(it) }) }
        try {
            repeat(2) { pass ->
                coroutineScope {
                    repeat(4) { source ->
                        launch(Dispatchers.Default) {
                            repeat(300) { queue.offer("INFO", "source$source", (pass * 300 + it).toString()) }
                        }
                    }
                }
                withTimeout(5000) { queue.flush() }
                repeat(4) { source ->
                    val records = output.lines().filter { " INFO source$source " in it }
                    assertEquals((0 until (pass + 1) * 300).toList(), records.map { it.substringAfterLast(' ').toInt() })
                }
            }
        } finally {
            writer.cancelAndJoin()
        }
    }
}
