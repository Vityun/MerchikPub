package ua.com.merchik.merchik.branding

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class BrandingTheme { STANDARD, NEW_YEAR }

internal data class BrandingPeriod(val theme: BrandingTheme, val nextChange: Instant)

internal object BrandingCalendar {
    // Older Android time zone databases use the original IANA spelling.
    private val kyiv = ZoneId.of("Europe/Kiev")

    fun at(now: Instant): BrandingPeriod {
        val today = now.atZone(kyiv).toLocalDate()
        val end = LocalDate.of(today.year, 1, 15)
        val start = LocalDate.of(today.year, 12, 20)
        val next = when {
            today < end -> end
            today < start -> start
            else -> end.plusYears(1)
        }
        val theme = if (next == start) BrandingTheme.STANDARD else BrandingTheme.NEW_YEAR
        return BrandingPeriod(theme, next.atStartOfDay(kyiv).toInstant())
    }
}
