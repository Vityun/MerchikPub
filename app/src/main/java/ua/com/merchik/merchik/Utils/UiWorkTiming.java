package ua.com.merchik.merchik.Utils;

import android.os.SystemClock;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

import ua.com.merchik.merchik.data.RealmModels.OptionsDB;

/** Synchronous work only. Network and asynchronous DB completion have their own EXCHANGE events. */
public final class UiWorkTiming {
    public static final UiWorkTiming INSTANCE = new UiWorkTiming(SystemClock::uptimeMillis, AppDiagnostics::logUiTiming);

    interface Sink {
        void log(long uptime, String event, String details);
    }

    private final LongSupplier clock;
    private final Sink sink;
    private final AtomicLong nextRun = new AtomicLong();

    UiWorkTiming(LongSupplier clock, Sink sink) {
        this.clock = clock;
        this.sink = sink;
    }

    private void record(long start, long end, String event, String details) {
        try {
            sink.log(end, event, "startUptimeMs=" + start + " elapsedMs=" + Math.max(0, end - start) + " " + details);
        } catch (RuntimeException ignored) {
            // Diagnostics must not change an option result or prevent the next cron tick.
        }
    }

    public Option check(String source, OptionsDB row, Enum<?> mode) {
        return new Option("OPTION/CHECK", source, row, mode);
    }

    public Option row(String source, OptionsDB row) {
        return new Option("OPTION/ROW", source, row, null);
    }

    public final class Option implements AutoCloseable {
        private final String event;
        private final String details;
        private final long start;
        private String controlId;
        private boolean failed;

        private Option(String event, String source, OptionsDB row, Enum<?> mode) {
            this.event = event;
            String ids = "dad2=? rowId=? optionId=?";
            try {
                if (row != null) {
                    // Read Realm values on the caller's thread, before a check can invalidate the row.
                    ids = "dad2=" + row.getCodeDad2() + " rowId=" + row.getID() + " optionId=" + row.getOptionId();
                    controlId = row.getOptionControlId();
                }
            } catch (RuntimeException ignored) {
                // Invalid Realm rows are handled by the caller.
            }
            details = "source=" + source + " " + ids + (mode == null ? "" : " mode=" + mode.name());
            start = clock.getAsLong();
        }

        public void resolvedControl(int id) { controlId = Integer.toString(id); }
        public void failed() { failed = true; }

        @Override public void close() {
            record(start, clock.getAsLong(), event, details + " controlId=" + controlId + (failed ? " failed=true" : ""));
        }
    }

    public Cron cron() { return new Cron(); }

    public final class Cron implements AutoCloseable {
        private final String run = "run=" + nextRun.incrementAndGet();
        private final long start = clock.getAsLong();
        private long stepStart = start;
        private String step;
        private boolean failed;
        private int failures;

        public void step(String name) {
            finishStep(clock.getAsLong());
            step = name;
            stepStart = clock.getAsLong();
            failed = false;
        }

        public void failed() { failed = true; }

        private void finishStep(long now) {
            if (step == null) return;
            if (failed) failures++;
            record(stepStart, now, "CRON10/STAGE", run + " stage=" + step + (failed ? " failed=true" : ""));
        }

        @Override public void close() {
            long now = clock.getAsLong();
            finishStep(now);
            record(start, now, "CRON10/TOTAL", run + " failedStages=" + failures);
        }
    }
}
