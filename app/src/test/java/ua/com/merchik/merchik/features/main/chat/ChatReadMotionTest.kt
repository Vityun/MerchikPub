package ua.com.merchik.merchik.features.main.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatReadMotionTest {
    @Test fun dotsAppearOneByOneAndClearThreeTimesBeforeTheCheck() {
        assertEquals(3_000, ChatReadMotion.DOTS_MS)
        repeat(3) { cycle ->
            val start = cycle * 1_000
            fun dots(at: Int) = (0..2).count { ChatReadMotion.dotAlpha(start + at, it) > 0.5f }
            assertEquals(1, dots(180))
            assertEquals(2, dots(450))
            assertEquals(3, dots(760))
            assertEquals(0, dots(990))
            assertEquals(0f, ChatReadMotion.checkFraction(start + 999), 0f)
        }
    }

    @Test fun checkCompletesBeforeOnePulseAndOnlyThenFadesToGray() {
        val times = ChatReadMotion.DOTS_MS..ChatReadMotion.END_MS
        val peak = times.maxBy(ChatReadMotion::scale)
        assertTrue(ChatReadMotion.scale(peak) > 1f)
        var previous = 1f
        for (time in times) {
            val scale = ChatReadMotion.scale(time)
            assertTrue(if (time <= peak) scale >= previous else scale <= previous)
            if (scale > 1f) assertEquals(1f, ChatReadMotion.checkFraction(time), 0f)
            if (ChatReadMotion.grayFraction(time) > 0f) {
                assertTrue(time > peak)
                assertEquals(1f, scale, 0f)
            }
            previous = scale
        }
        assertEquals(1f, ChatReadMotion.grayFraction(times.last), 0f)
    }
}
