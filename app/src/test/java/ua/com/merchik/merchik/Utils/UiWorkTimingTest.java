package ua.com.merchik.merchik.Utils;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import ua.com.merchik.merchik.Options.Options.NNKMode;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;

import static org.junit.Assert.*;

public class UiWorkTimingTest {
    private final AtomicLong clock = new AtomicLong(1000);
    private final List<String> lines = new ArrayList<>();
    private final UiWorkTiming timing = new UiWorkTiming(clock::get,
            (end, tag, details) -> lines.add(end + " " + tag + " " + details));

    @Test public void checkSnapshotsTheButtonAndRecordsTheResolvedControl() {
        OptionsDB row = new OptionsDB();
        row.setCodeDad2("1041226038234061812");
        row.setID("17");
        row.setOptionId("135412");
        row.setOptionControlId("0");
        row.setOptionTxt("private text");
        try (UiWorkTiming.Option check = timing.check("optionControl", row, NNKMode.CHECK_CLICK)) {
            check.resolvedControl(135061);
            row.setOptionId("123");
            clock.addAndGet(147);
        }
        assertEquals(1, lines.size());
        assertEquals("1147 OPTION/CHECK startUptimeMs=1000 elapsedMs=147 source=optionControl "
                + "dad2=1041226038234061812 rowId=17 optionId=135412 mode=CHECK_CLICK controlId=135061", lines.get(0));
    }

    @Test public void rowAndNestedCheckHaveIndependentIntervalsEvenWhenTheCheckFails() {
        try (UiWorkTiming.Option row = timing.row("OptionsRowFactory", null)) {
            clock.addAndGet(13);
            try (UiWorkTiming.Option check = timing.check("optControl", null, NNKMode.BLOCK)) {
                check.resolvedControl(1474);
                check.failed();
            }
            clock.addAndGet(4);
        }
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).contains("OPTION/CHECK startUptimeMs=1013 elapsedMs=0"));
        assertTrue(lines.get(0).contains("mode=BLOCK controlId=1474 failed=true"));
        assertTrue(lines.get(1).contains("OPTION/ROW startUptimeMs=1000 elapsedMs=17"));
        assertFalse(lines.get(1).contains("failed=true"));
    }

    @Test public void cronAccountsOnlyExecutedStepsAndClosesTheLastStepOnEarlyExit() {
        runShortCron();
        assertEquals(3, lines.size());
        assertEquals("1021 CRON10/STAGE startUptimeMs=1000 elapsedMs=21 run=1 stage=flushPending failed=true", lines.get(0));
        assertEquals("1401 CRON10/STAGE startUptimeMs=1021 elapsedMs=380 run=1 stage=startExchange", lines.get(1));
        assertEquals("1401 CRON10/TOTAL startUptimeMs=1000 elapsedMs=401 run=1 failedStages=1", lines.get(2));
        try (UiWorkTiming.Cron next = timing.cron()) {
            next.step("sendTAR");
        }
        assertTrue(lines.get(3).endsWith("run=2 stage=sendTAR"));
        assertTrue(lines.get(4).endsWith("run=2 failedStages=0"));
    }

    private void runShortCron() {
        try (UiWorkTiming.Cron cron = timing.cron()) {
            cron.step("flushPending");
            clock.addAndGet(21);
            cron.failed();
            cron.step("startExchange");
            clock.addAndGet(380);
            if (clock.get() > 1400) return;
            cron.step("sendTAR");
        }
    }

    @Test public void submittingATimingDoesNotInflateTheFollowingStep() {
        UiWorkTiming slowLog = new UiWorkTiming(clock::get, (end, tag, details) -> {
            lines.add(details);
            clock.addAndGet(5);
        });
        try (UiWorkTiming.Cron cron = slowLog.cron()) {
            cron.step("lightStatus");
            clock.addAndGet(12);
            cron.step("setupBadge");
            clock.addAndGet(3);
        }
        assertTrue(lines.get(0).contains("elapsedMs=12 "));
        assertTrue(lines.get(1).contains("elapsedMs=3 "));
    }

    @Test public void failingSinkCannotReplaceTheApplicationExceptionOrStopTheCron() {
        UiWorkTiming badLog = new UiWorkTiming(clock::get, (end, tag, details) -> {
            throw new IllegalStateException("logger failed");
        });
        RuntimeException original = new IllegalArgumentException("original");
        try (UiWorkTiming.Option check = badLog.check("optControl", null, NNKMode.CHECK)) {
            throw original;
        } catch (RuntimeException e) {
            assertSame(original, e);
            assertEquals(0, e.getSuppressed().length);
        }
        try (UiWorkTiming.Cron cron = badLog.cron()) {
            cron.step("first");
            cron.step("second");
        }
    }
}
