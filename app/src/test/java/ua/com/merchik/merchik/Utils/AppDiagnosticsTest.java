package ua.com.merchik.merchik.Utils;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AppDiagnosticsTest {
    @Test public void fatalStackKeepsLocationAndCauseButOmitsExceptionMessages() {
        IllegalArgumentException cause = new IllegalArgumentException("do not print cause payload");
        cause.setStackTrace(new StackTraceElement[] { frame(2) });
        IllegalStateException failure = new IllegalStateException("do not print request payload", cause);
        failure.setStackTrace(new StackTraceElement[] { frame(1) });

        String stack = AppDiagnostics.crashStack(failure);

        assertTrue(stack.contains("IllegalStateException at Calendar.show(Calendar.java:1)"));
        assertTrue(stack.contains("caused_by=java.lang.IllegalArgumentException at Calendar.show(Calendar.java:2)"));
        assertFalse(stack.contains("payload"));
    }

    @Test public void fatalStackIsBounded() {
        RuntimeException failure = new RuntimeException();
        StackTraceElement[] frames = new StackTraceElement[50];
        for (int i = 0; i < frames.length; i++) frames[i] = frame(i + 1);
        failure.setStackTrace(frames);

        String stack = AppDiagnostics.crashStack(failure);

        assertTrue(stack.contains("Calendar.java:32)"));
        assertFalse(stack.contains("Calendar.java:33)"));
    }

    private static StackTraceElement frame(int line) {
        return new StackTraceElement("Calendar", "show", "Calendar.java", line);
    }
}
