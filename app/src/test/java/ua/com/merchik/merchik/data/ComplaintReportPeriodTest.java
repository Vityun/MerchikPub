package ua.com.merchik.merchik.data;

import org.junit.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.junit.Assert.*;

public class ComplaintReportPeriodTest {
    private static final ComplaintReportPeriod DEC_3 = new ComplaintReportPeriod(1796248800L);

    @Test public void bothLoggedAnswersBelongToDifferentHalves() {
        assertEquals(sec("2026-11-03T00:00+02:00"), DEC_3.startSec());
        assertEquals(sec("2026-11-21T00:00+02:00"), DEC_3.secondHalfStartSec());
        assertEquals(sec("2026-12-07T00:00+02:00"), DEC_3.endExclusiveSec());
        assertEquals(1, half(DEC_3, 1795171769L)); // 20.11 at 12:49
        assertEquals(2, half(DEC_3, 1796198192L)); // 02.12 at 09:56
        assertEquals(LocalDate.of(2026, 12, 14), DEC_3.exceptionUntil(1796198192L));
    }

    @Test public void includesLastSecondOfEachDayWithoutOverlap() {
        assertEquals(0, half(DEC_3, sec("2026-11-02T23:59:59+02:00")));
        assertEquals(1, half(DEC_3, sec("2026-11-03T00:00+02:00")));
        assertEquals(1, half(DEC_3, sec("2026-11-20T23:59:59+02:00")));
        assertEquals(2, half(DEC_3, sec("2026-11-21T00:00+02:00")));
        assertEquals(2, half(DEC_3, sec("2026-12-06T23:59:59+02:00")));
        assertEquals(0, half(DEC_3, sec("2026-12-07T00:00+02:00")));
    }

    @Test public void usesKyivCalendarDaysAcrossClockChanges() {
        ComplaintReportPeriod spring = new ComplaintReportPeriod(sec("2026-04-01T21:30Z")); // 02.04 in Kyiv
        assertEquals(sec("2026-03-03T00:00+02:00"), spring.startSec());
        assertEquals(sec("2026-03-21T00:00+02:00"), spring.secondHalfStartSec());
        assertEquals(sec("2026-04-06T00:00+03:00"), spring.endExclusiveSec());
        assertEquals(LocalDate.of(2026, 4, 11), spring.exceptionUntil(sec("2026-03-30T00:00+03:00")));

        ComplaintReportPeriod autumn = new ComplaintReportPeriod(sec("2026-11-02T12:00+02:00"));
        assertEquals(sec("2026-10-03T00:00+03:00"), autumn.startSec());
        assertEquals(sec("2026-10-21T00:00+03:00"), autumn.secondHalfStartSec());
        assertEquals(sec("2026-11-06T00:00+02:00"), autumn.endExclusiveSec());
    }

    private static int half(ComplaintReportPeriod p, long timestamp) {
        if (timestamp < p.startSec() || timestamp >= p.endExclusiveSec()) return 0;
        return timestamp < p.secondHalfStartSec() ? 1 : 2;
    }

    private static long sec(String value) { return OffsetDateTime.parse(value).toEpochSecond(); }
}
