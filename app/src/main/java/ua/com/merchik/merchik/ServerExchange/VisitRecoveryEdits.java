package ua.com.merchik.merchik.ServerExchange;

import android.content.Context;
import android.content.SharedPreferences;

import io.reactivex.rxjava3.functions.Action;
import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;

/** Only completed user edits advance this counter. Downloads and upload receipts never do. */
public final class VisitRecoveryEdits {
    private VisitRecoveryEdits() { }

    private static SharedPreferences prefs() {
        return MyApplication.getAppContext().getSharedPreferences("visit_recovery_edits", Context.MODE_PRIVATE);
    }

    private static String key(int user, long dad2) { return user + ":" + dad2; }

    // Start tracking on the first failure, not on every edit of every visit.
    static long watch(int user, long dad2, long consumed) {
        return watch(prefs(), user, dad2, consumed);
    }

    static synchronized long watch(SharedPreferences edits, int user, long dad2, long consumed) {
        String key = key(user, dad2);
        long current = edits.getLong(key, -1);
        if (current >= consumed) return current;
        edits.edit().putLong(key, consumed).apply();
        return consumed;
    }

    public static long taskVisit(TasksAndReclamationsSDB task) {
        if (task.codeDad2SrcDoc != null && task.codeDad2SrcDoc > 0) return task.codeDad2SrcDoc;
        return task.codeDad2 == null ? 0 : task.codeDad2;
    }

    // Capture the account and the linked visit before the asynchronous Room write.
    public static Action afterTaskSave(TasksAndReclamationsSDB task, boolean changed) {
        int user = Globals.getCurrentUserId();
        long dad2 = taskVisit(task);
        return () -> { if (changed) record(user, dad2); };
    }

    public static void record(String dad2) {
        if (dad2 == null) return;
        try {
            record(Long.parseLong(dad2));
        } catch (NumberFormatException ignored) {
            // A product or task outside a visit has no numeric DAD2.
        }
    }

    public static void record(long dad2) {
        record(Globals.getCurrentUserId(), dad2);
    }

    public static void record(int user, long dad2) {
        if (user <= 0 || dad2 <= 0) return;
        record(prefs(), user, dad2);
    }

    static synchronized void record(SharedPreferences edits, int user, long dad2) {
        String key = key(user, dad2);
        long current = edits.getLong(key, -1);
        if (current >= 0) edits.edit().putLong(key, current + 1).apply();
    }
}
