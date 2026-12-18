package ua.com.merchik.merchik.features.main.chat

internal object ChatReadMotion {
    const val DOTS_MS = 3_000
    private const val CHECK_END = DOTS_MS + 220
    private const val PULSE_PEAK = CHECK_END + 140
    private const val PULSE_END = PULSE_PEAK + 180
    const val END_MS = PULSE_END + 180

    fun dotAlpha(ms: Int, index: Int): Float {
        val cycle = ms % 1_000
        return ease(cycle, index * 270, 110) * (1f - ease(cycle, 860, 140))
    }

    fun checkFraction(ms: Int) = ease(ms, DOTS_MS, CHECK_END - DOTS_MS)

    fun scale(ms: Int) = 1f + 0.18f * (
        ease(ms, CHECK_END, PULSE_PEAK - CHECK_END) - ease(ms, PULSE_PEAK, PULSE_END - PULSE_PEAK)
    )

    fun grayFraction(ms: Int) = ease(ms, PULSE_END, END_MS - PULSE_END)

    private fun ease(ms: Int, start: Int, duration: Int): Float {
        val t = ((ms - start).toFloat() / duration).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
