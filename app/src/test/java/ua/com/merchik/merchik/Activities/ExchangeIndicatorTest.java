package ua.com.merchik.merchik.Activities;

import androidx.work.Data;
import androidx.work.WorkInfo;

import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static ua.com.merchik.merchik.Activities.CronchikViewModel.isExchangeRunning;

public class ExchangeIndicatorTest {
    private static WorkInfo download(WorkInfo.State state, String status) {
        Data progress = new Data.Builder().putString("status", status).build();
        return new WorkInfo(UUID.randomUUID(), state, Collections.emptySet(), Data.EMPTY, progress);
    }

    @Test public void eitherSourceKeepsTheIndicatorRunning() {
        List<WorkInfo> active = List.of(download(WorkInfo.State.RUNNING, "start"));
        List<WorkInfo> ended = List.of(download(WorkInfo.State.RUNNING, "end"));
        assertTrue(isExchangeRunning(true, null));
        assertTrue(isExchangeRunning(true, active));
        assertTrue(isExchangeRunning(false, active));
        assertTrue(isExchangeRunning(true, ended));
        assertFalse(isExchangeRunning(false, ended));
    }

    @Test public void inactiveWorkCannotKeepStaleProgressAlive() {
        assertFalse(isExchangeRunning(false, null));
        assertFalse(isExchangeRunning(false, Collections.emptyList()));
        for (WorkInfo.State state : WorkInfo.State.values()) {
            if (state != WorkInfo.State.RUNNING) {
                assertFalse(state.name(), isExchangeRunning(false, List.of(download(state, "start"))));
            }
        }
    }

    @Test public void activeDownloadNeedNotBeTheLastEntry() {
        assertTrue(isExchangeRunning(false, List.of(
                download(WorkInfo.State.RUNNING, "start"),
                download(WorkInfo.State.SUCCEEDED, "end"))));
    }
}
