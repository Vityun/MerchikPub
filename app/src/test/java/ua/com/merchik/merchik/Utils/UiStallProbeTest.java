package ua.com.merchik.merchik.Utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class UiStallProbeTest {
    @Test public void reportsOnlyOnceAfterMoreThanThreeSeconds() {
        UiStallProbe probe = new UiStallProbe();
        probe.setForeground(true);
        UiStallProbe.Ping ping = probe.postIfIdle(100L);
        assertNotNull(ping);
        assertNull(probe.postIfIdle(200L));
        assertNull(probe.overdue(3_100L));
        assertSame(ping, probe.overdue(3_101L));
        assertTrue(probe.markReported(ping));
        assertFalse(probe.markReported(ping));
        assertNull(probe.overdue(30_000L));
    }

    @Test public void recoveryAllowsAnotherIndependentStall() {
        UiStallProbe probe = new UiStallProbe();
        probe.setForeground(true);
        UiStallProbe.Ping first = probe.postIfIdle(200L);
        assertSame(first, probe.overdue(3_700L));
        assertTrue(probe.markReported(first));
        assertEquals(3_800L, probe.acknowledge(first, 4_000L));
        UiStallProbe.Ping second = probe.postIfIdle(4_100L);
        assertSame(second, probe.overdue(7_200L));
        assertTrue(probe.markReported(second));
    }

    @Test public void doesNotLogAStaleStackIfUiRecoveredWhileSampling() {
        UiStallProbe probe = new UiStallProbe();
        probe.setForeground(true);
        UiStallProbe.Ping ping = probe.postIfIdle(100L);
        assertSame(ping, probe.overdue(3_300L));
        assertEquals(0L, probe.acknowledge(ping, 3_301L));
        assertFalse(probe.markReported(ping));
        assertNull(probe.overdue(3_302L));
    }

    @Test public void backgroundInvalidatesOldPingAndCannotClearNewPing() {
        UiStallProbe probe = new UiStallProbe();
        assertNull(probe.postIfIdle(0L));
        probe.setForeground(true);
        UiStallProbe.Ping beforeBackground = probe.postIfIdle(100L);
        probe.setForeground(false);
        assertNull(probe.overdue(50_000L));
        assertNull(probe.postIfIdle(50_100L));
        probe.setForeground(true);
        UiStallProbe.Ping afterResume = probe.postIfIdle(51_000L);
        assertEquals(0L, probe.acknowledge(beforeBackground, 51_002L));
        assertFalse(probe.markReported(beforeBackground));
        assertSame(afterResume, probe.overdue(54_001L));
    }
}
