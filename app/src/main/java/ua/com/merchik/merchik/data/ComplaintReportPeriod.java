package ua.com.merchik.merchik.data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** Calendar window for complaint control 151121 and its list/counter. */
public final class ComplaintReportPeriod {
    private static final ZoneId KYIV = ZoneId.of("Europe/Kiev");
    private final LocalDate documentDay;
    public final LocalDate firstDay;
    public final LocalDate lastDay;
    private final LocalDate secondHalfStart;

    public ComplaintReportPeriod(long documentSec) {
        documentDay = dayOf(documentSec);
        firstDay = documentDay.minusDays(30);
        lastDay = documentDay.plusDays(3);
        // 1C includes the rounded midpoint day in the first half.
        long deltaDays = Math.round(ChronoUnit.DAYS.between(firstDay, lastDay) / 2.0);
        secondHalfStart = firstDay.plusDays(deltaDays + 1);
    }

    public long startSec() { return startOf(firstDay); }
    public long secondHalfStartSec() { return startOf(secondHalfStart); }
    public long endExclusiveSec() { return startOf(lastDay.plusDays(1)); }

    public LocalDate exceptionUntil(long latestAnswerSec) {
        return documentDay.plusDays(ChronoUnit.DAYS.between(secondHalfStart, dayOf(latestAnswerSec)));
    }

    private static LocalDate dayOf(long seconds) {
        return Instant.ofEpochSecond(seconds).atZone(KYIV).toLocalDate();
    }

    private static long startOf(LocalDate day) {
        return day.atStartOfDay(KYIV).toEpochSecond();
    }
}
