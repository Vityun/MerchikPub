package ua.com.merchik.merchik.branding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class BrandingCalendarTest {
    private fun period(utc: String) = BrandingCalendar.at(Instant.parse(utc))

    @Test fun switchesAtKyivMidnightIncludingAllOfJanuary14() {
        val start = Instant.parse("2026-12-19T22:00:00Z")
        val end = Instant.parse("2027-01-14T22:00:00Z")
        assertEquals(BrandingPeriod(BrandingTheme.STANDARD, start), BrandingCalendar.at(start.minusNanos(1)))
        val holiday = BrandingPeriod(BrandingTheme.NEW_YEAR, end)
        assertEquals(holiday, BrandingCalendar.at(start))
        assertEquals(holiday, period("2027-01-01T10:00:00Z"))
        assertEquals(holiday, BrandingCalendar.at(end.minusNanos(1)))
        assertEquals(BrandingTheme.STANDARD, BrandingCalendar.at(end).theme)
    }

    @Test fun summerSchedulesWinterMidnightUsingTheOffsetAtTheBoundary() {
        assertEquals(
            BrandingPeriod(BrandingTheme.STANDARD, Instant.parse("2026-12-19T22:00:00Z")),
            period("2026-07-01T12:00:00Z")
        )
    }

    @Test fun theNextChangeIsAlwaysInTheFutureAndReversesTheThemeEveryYear() {
        val kyiv = ZoneId.of("Europe/Kiev")
        for (year in 2024..2032) {
            val december = LocalDate.of(year, 12, 20).atStartOfDay(kyiv).toInstant()
            val january = LocalDate.of(year + 1, 1, 15).atStartOfDay(kyiv).toInstant()
            val nextDecember = LocalDate.of(year + 1, 12, 20).atStartOfDay(kyiv).toInstant()
            val holiday = BrandingCalendar.at(december)
            val ordinary = BrandingCalendar.at(holiday.nextChange)
            assertTrue(holiday.nextChange > december)
            assertEquals(BrandingPeriod(BrandingTheme.NEW_YEAR, january), holiday)
            assertEquals(BrandingPeriod(BrandingTheme.STANDARD, nextDecember), ordinary)
        }
    }
}
