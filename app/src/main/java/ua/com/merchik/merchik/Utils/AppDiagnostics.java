package ua.com.merchik.merchik.Utils;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import ua.com.merchik.merchik.BuildConfig;

public final class AppDiagnostics {
    private static final String TAG = "AppDiagnostics";
    private static final String CRASH_PREFIX = "m_log_crash_";
    private static final String CRASH_SUFFIX = ".pending";
    private static final int MAX_STACK_FRAMES = 32;
    private static final long UI_POLL_MS = 500L;
    private static final int TIMING_LOG_BATCH = 32;
    private static volatile AppDiagnostics current;

    private final Application application;
    private final File logFile;
    private final File pendingCrashFile;
    private final int pid = Process.myPid();
    private final long startedAt = System.currentTimeMillis();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final UiStallProbe probe = new UiStallProbe();
    private final AtomicBoolean fatalRecorded = new AtomicBoolean();
    private final AtomicInteger nextTrace = new AtomicInteger();
    private final ScheduledThreadPoolExecutor worker = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, TAG);
        thread.setDaemon(true);
        return thread;
    });

    // LogCleaner replaces M_LOG at startup. Queue diagnostics until it finishes.
    private final ArrayDeque<String> beforeLogReady = new ArrayDeque<>();
    private final TimingQueue exchangeEvents = new TimingQueue("EXCHANGE/DROPPED");
    private final TimingQueue uiEvents = new TimingQueue("UI_TIMING/DROPPED");
    private volatile boolean logReady;
    private int startedActivities;
    private ScheduledFuture<?> monitor;
    private volatile String screen = "none";

    private AppDiagnostics(Application application) {
        this.application = application;
        File cache = application.getCacheDir();
        logFile = new File(cache, "M_LOG.txt");
        pendingCrashFile = new File(cache, CRASH_PREFIX + pid + "_" + startedAt + CRASH_SUFFIX);
        worker.setRemoveOnCancelPolicy(true);
    }

    public static AppDiagnostics install(Application application) {
        AppDiagnostics diagnostics = new AppDiagnostics(application);
        current = diagnostics;
        return diagnostics;
    }

    public void afterLogCleanup() {
        worker.execute(() -> {
            if (logReady) return;
            importPendingCrashes();
            append(record(startedAt, "INFO", "APP_START", "androidApi=" + Build.VERSION.SDK_INT));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) recordPreviousExit();
            logReady = true;
            while (!beforeLogReady.isEmpty()) append(beforeLogReady.removeFirst());
            exchangeEvents.scheduleDrain();
            uiEvents.scheduleDrain();
        });
    }

    public static void logExchange(long at, long uptime, String stage, String details) {
        AppDiagnostics diagnostics = current;
        if (diagnostics == null) return;
        diagnostics.exchangeEvents.offer(at, uptime, "EXCHANGE/" + stage, details);
    }

    static void logUiTiming(long uptime, String stage, String details) {
        AppDiagnostics diagnostics = current;
        if (diagnostics == null) return;
        diagnostics.uiEvents.offer(System.currentTimeMillis(), uptime, stage,
                "screen=" + diagnostics.screen + " " + details);
    }

    // A burst of option checks must not displace exchange events or delay the watchdog indefinitely.
    private final class TimingQueue {
        private final ArrayBlockingQueue<TimingEvent> events = new ArrayBlockingQueue<>(512);
        private final AtomicBoolean scheduled = new AtomicBoolean();
        private final AtomicInteger dropped = new AtomicInteger();
        private final String droppedTag;

        TimingQueue(String droppedTag) { this.droppedTag = droppedTag; }

        void offer(long at, long uptime, String stage, String details) {
            String thread = Thread.currentThread() == main.getLooper().getThread() ? "main" : "worker";
            if (!events.offer(new TimingEvent(at, stage, "uptimeMs=" + uptime + " thread=" + thread + " " + details))) {
                dropped.incrementAndGet();
            }
            if (logReady) scheduleDrain();
        }

        void scheduleDrain() {
            if ((events.isEmpty() && dropped.get() == 0) || !scheduled.compareAndSet(false, true)) return;
            worker.execute(() -> {
                try {
                    StringBuilder batch = new StringBuilder();
                    for (int i = 0; i < TIMING_LOG_BATCH; i++) {
                        TimingEvent event = events.poll();
                        if (event == null) break;
                        batch.append(record(event.at, "INFO", event.stage, event.details));
                    }
                    int lost = dropped.getAndSet(0);
                    if (lost != 0) {
                        batch.append(record(System.currentTimeMillis(), "WARN", droppedTag, "count=" + lost));
                    }
                    if (batch.length() != 0) append(batch.toString());
                } finally {
                    scheduled.set(false);
                    scheduleDrain();
                }
            });
        }
    }

    private static final class TimingEvent {
        final long at;
        final String stage;
        final String details;

        TimingEvent(long at, String stage, String details) {
            this.at = at;
            this.stage = stage;
            this.details = details;
        }
    }

    public void onActivityStarted(Activity activity) {
        onActivityResumed(activity);
        if (++startedActivities != 1) return;
        probe.setForeground(true);
        log("INFO", "APP_FOREGROUND", "screen=" + screen);
        monitor = worker.scheduleWithFixedDelay(this::pollUi, 0L, UI_POLL_MS, TimeUnit.MILLISECONDS);
    }

    public void onActivityResumed(Activity activity) {
        screen = activity.getClass().getSimpleName();
    }

    public void onActivityStopped() {
        if (startedActivities == 0 || --startedActivities != 0) return;
        probe.setForeground(false);
        if (monitor != null) {
            monitor.cancel(false);
            monitor = null;
        }
        log("INFO", "APP_BACKGROUND", "screen=" + screen);
    }

    private void pollUi() {
        long now = SystemClock.uptimeMillis();
        UiStallProbe.Ping next = probe.postIfIdle(now);
        if (next != null) {
            main.post(() -> {
                long duration = probe.acknowledge(next, SystemClock.uptimeMillis());
                if (duration > 0L) log("INFO", "UI_RECOVERED", "stall=" + next.postedAt + " elapsedMs=" + duration);
            });
            return;
        }

        UiStallProbe.Ping stalled = probe.overdue(now);
        if (stalled == null) return;
        StringBuilder stack = new StringBuilder();
        appendFrames(stack, main.getLooper().getThread().getStackTrace());
        if (probe.markReported(stalled)) {
            writeOrQueue(record(System.currentTimeMillis(), "WARN", "UI_STALL",
                    "stall=" + stalled.postedAt + " elapsedMs=" + (now - stalled.postedAt)
                            + " screen=" + screen + " stack=" + stack));
        }
    }

    public void recordCrash(Thread thread, Throwable failure) {
        if (!fatalRecorded.compareAndSet(false, true)) return;
        AtomicFile file = null;
        FileOutputStream stream = null;
        try {
            String threadLabel = thread == main.getLooper().getThread() ? "main" : Long.toString(thread.getId());
            String entry = record(System.currentTimeMillis(), "ERROR", "APP_CRASH",
                    "thread=" + threadLabel + " screen=" + screen
                            + " exception=" + crashStack(failure));
            // Don't wait for the logger or the UI; Android is about to terminate the process.
            if (logReady && append(entry)) return;
            file = new AtomicFile(pendingCrashFile);
            stream = file.startWrite();
            stream.write(entry.getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
        } catch (Throwable diagnosticFailure) {
            if (file != null && stream != null) file.failWrite(stream);
            Log.w(TAG, "Could not preserve fatal diagnostics");
        }
    }

    private void importPendingCrashes() {
        File[] pending = logFile.getParentFile().listFiles((directory, name) ->
                name.startsWith(CRASH_PREFIX) && name.endsWith(CRASH_SUFFIX));
        if (pending == null) return;
        for (File file : pending) {
            if (file.equals(pendingCrashFile)) continue;
            AtomicFile crash = new AtomicFile(file);
            try {
                if (append(new String(crash.readFully(), StandardCharsets.UTF_8))) crash.delete();
            } catch (IOException e) {
                Log.w(TAG, "Could not import fatal diagnostics");
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private void recordPreviousExit() {
        try {
            ActivityManager manager = application.getSystemService(ActivityManager.class);
            if (manager == null) return;
            for (ApplicationExitInfo exit : manager.getHistoricalProcessExitReasons(application.getPackageName(), 0, 8)) {
                if (!application.getPackageName().equals(exit.getProcessName())) continue;
                SharedPreferences seen = application.getSharedPreferences(TAG, Context.MODE_PRIVATE);
                if (seen.getLong("exit_at", 0L) == exit.getTimestamp()
                        && seen.getInt("exit_pid", 0) == exit.getPid()) return;
                String info = "previousPid=" + exit.getPid() + " exitAt=" + timestamp(exit.getTimestamp()).replace(' ', 'T')
                        + " reason=" + exitReason(exit.getReason()) + " reasonCode=" + exit.getReason()
                        + " status=" + exit.getStatus();
                if (append(record(System.currentTimeMillis(), "INFO", "APP_PREVIOUS_EXIT", info))) {
                    seen.edit().putLong("exit_at", exit.getTimestamp()).putInt("exit_pid", exit.getPid()).apply();
                }
                return;
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not read process exit diagnostics");
        }
    }

    private static String exitReason(int reason) {
        switch (reason) {
            case ApplicationExitInfo.REASON_CRASH: return "CRASH";
            case ApplicationExitInfo.REASON_CRASH_NATIVE: return "CRASH_NATIVE";
            case ApplicationExitInfo.REASON_ANR: return "ANR";
            case ApplicationExitInfo.REASON_LOW_MEMORY: return "LOW_MEMORY";
            case ApplicationExitInfo.REASON_SIGNALED: return "SIGNALED";
            case ApplicationExitInfo.REASON_USER_REQUESTED: return "USER_REQUESTED";
            case ApplicationExitInfo.REASON_EXIT_SELF: return "EXIT_SELF";
            case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE: return "INITIALIZATION_FAILURE";
            default: return "OTHER";
        }
    }

    static String crashStack(Throwable failure) {
        StringBuilder stack = new StringBuilder();
        for (int cause = 0; failure != null && cause < 3; cause++, failure = failure.getCause()) {
            if (cause > 0) stack.append(" caused_by=");
            stack.append(failure.getClass().getName()).append(" at ");
            appendFrames(stack, failure.getStackTrace());
        }
        return stack.toString();
    }

    private static void appendFrames(StringBuilder result, StackTraceElement[] frames) {
        for (int i = 0; i < Math.min(frames.length, MAX_STACK_FRAMES); i++) {
            if (i > 0) result.append(" <- ");
            result.append(frames[i]);
        }
    }

    private void log(String level, String event, String details) {
        long now = System.currentTimeMillis();
        worker.execute(() -> writeOrQueue(record(now, level, event, details)));
    }

    private void writeOrQueue(String line) {
        if (logReady) {
            append(line);
        } else {
            if (beforeLogReady.size() == 32) beforeLogReady.removeFirst();
            beforeLogReady.addLast(line);
        }
    }

    private boolean append(String entry) {
        try (FileOutputStream stream = new FileOutputStream(logFile, true)) {
            stream.write(entry.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException e) {
            Log.w(TAG, "Could not append diagnostics to M_LOG");
            return false;
        }
    }

    private String record(long at, String level, String event, String details) {
        return timestamp(at) + " " + level + " " + TAG + "/" + event
                + " pid=" + pid + " version=" + BuildConfig.VERSION_NAME + " " + details + "\n";
    }

    private static String timestamp(long at) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss:SSS", Locale.ROOT).format(new Date(at));
    }

    public enum DateField { FROM, TO }

    @Nullable
    public static CalendarTrace openWorkPlanCalendar(DateField field, LocalDate initialDate) {
        AppDiagnostics diagnostics = current;
        return diagnostics == null ? null : new CalendarTrace(diagnostics, field, initialDate);
    }

    public static final class CalendarTrace {
        private final AppDiagnostics diagnostics;
        private final String identity;
        private final long openedAt = SystemClock.uptimeMillis();
        private boolean building;
        private boolean drawn;
        private boolean selected;

        private CalendarTrace(AppDiagnostics diagnostics, DateField field, LocalDate initialDate) {
            this.diagnostics = diagnostics;
            identity = "trace=" + diagnostics.nextTrace.incrementAndGet() + " field=" + field;
            step("DATE_TAP", " initialDate=" + initialDate);
        }

        public void buildStarted() {
            if (building) return;
            building = true;
            step("CALENDAR_BUILD", "");
        }

        public void firstDraw() {
            if (drawn) return;
            drawn = true;
            step("CALENDAR_FIRST_DRAW", "");
        }

        public void selected(LocalDate newDate) {
            selected = true;
            step("DATE_SELECTED", " date=" + newDate);
        }

        public void closed() {
            step("CALENDAR_CLOSED", " confirmed=" + selected);
        }

        private void step(String event, String details) {
            diagnostics.log("INFO", event, identity + " elapsedMs=" + (SystemClock.uptimeMillis() - openedAt) + details);
        }
    }
}
