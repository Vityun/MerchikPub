package ua.com.merchik.merchik.ServerExchange;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.ReportConductManager;
import ua.com.merchik.merchik.Options.ReportConductState;
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatSDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.room.AppDatabase;
import ua.com.merchik.merchik.database.room.RoomManager;

/** Durable inbox shared by WebSocket and incremental chat downloads. No conduct authorization. */
public final class ReportConductRecovery {
    private static final Gson JSON = new Gson();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable WAKE = ReportConductManager::flushPending;

    private ReportConductRecovery() { }

    private static SharedPreferences prefs() {
        return MyApplication.getAppContext().getSharedPreferences("report_conduct_recovery", Context.MODE_PRIVATE);
    }

    public static void requireAccount(int user, AppDatabase db, String session) {
        if (user <= 0 || user != Globals.getCurrentUserId() || db == null || db != RoomManager.SQL_DB
                || session == null || session.isEmpty() || !Objects.equals(session, Globals.getCurrentSessionId())) {
            throw new IllegalStateException("Chat recovery account changed");
        }
    }

    // Commit the intent before advancing the chat cursor. Replayed messages retain their receipt.
    public static synchronized void stage(int user, AppDatabase db, String session, List<ChatSDB> messages) {
        requireAccount(user, db, session);
        SharedPreferences preferences = prefs();
        SharedPreferences.Editor editor = preferences.edit();
        boolean hasFailure = false;
        for (ChatSDB row : messages) {
            ReportConductFailure failure = ReportConductFailure.parse(user, row.id, row.userId,
                    row.userIdTo, row.dt, row.msg);
            if (failure == null) continue;
            hasFailure = true;
            if (preferences.contains(failure.key())) continue;
            editor.putString(failure.key(), JSON.toJson(failure));
        }
        // A failed commit may already have updated the in-memory map. Retry its disk write too.
        if (hasFailure && !editor.commit()) throw new IllegalStateException("Cannot persist chat recovery");
    }

    public static void wake() { MAIN.post(WAKE); }

    /** Called on the main thread before any queued document command can be sent. */
    public static void resume() {
        if (Looper.myLooper() != Looper.getMainLooper()) throw new IllegalStateException("Main thread required");
        int user = Globals.getCurrentUserId();
        if (user <= 0 || RealmManager.INSTANCE == null || RealmManager.INSTANCE.isClosed()
                || RoomManager.SQL_DB == null) return;
        boolean pending = false;
        List<ReportConductFailure> failures = new ArrayList<>();
        Map<String, Set<Long>> visits = new HashMap<>();
        for (Map.Entry<String, ?> entry : prefs().getAll().entrySet()) {
            if (!entry.getKey().startsWith(user + ":") || !(entry.getValue() instanceof String)) continue;
            pending = true;
            try {
                ReportConductFailure failure = JSON.fromJson((String) entry.getValue(), ReportConductFailure.class);
                if (failure == null || failure.userId != user || failure.messageId <= 0
                        || failure.document == null || !entry.getKey().equals(failure.key())) {
                    throw new IllegalStateException("Invalid recovery journal");
                }
                failures.add(failure);
                visits.computeIfAbsent(failure.document, ignored -> new HashSet<>());
            } catch (Exception error) {
                Globals.writeToMLOG("ERROR", "ReportConductRecovery", "Recovery retained: " + error.getClass().getSimpleName());
            }
        }
        if (!failures.isEmpty()) {
            try {
                for (WpDataDB wp : RealmManager.INSTANCE.where(WpDataDB.class)
                        .in("doc_num_otchet", visits.keySet().toArray(new String[0])).findAll()) {
                    if (wp.getCode_dad2() > 0) visits.get(wp.getDoc_num_otchet()).add(wp.getCode_dad2());
                }
                ReportConductFailure.group(failures, visits).forEach((dad2, group) -> recover(user, dad2, group));
            } catch (Exception error) {
                Globals.writeToMLOG("ERROR", "ReportConductRecovery", "Resolve retained: " + error.getClass().getSimpleName());
            }
        }
        MAIN.removeCallbacks(WAKE);
        if (pending) MAIN.postDelayed(WAKE, 60_000);
    }

    public static boolean blocksConduct(WpDataDB wp) {
        int user = Globals.getCurrentUserId();
        for (Map.Entry<String, ?> entry : prefs().getAll().entrySet()) {
            if (!entry.getKey().startsWith(user + ":") || !(entry.getValue() instanceof String)) continue;
            try {
                ReportConductFailure failure = JSON.fromJson((String) entry.getValue(), ReportConductFailure.class);
                if (failure != null && failure.userId == user
                        && failure.matchesVisit(wp.getDoc_num_otchet(), wp.getCode_dad2())) return true;
            } catch (RuntimeException ignored) {
                // resume logs corrupt entries; an unknown target must not block unrelated reports.
            }
        }
        return false;
    }

    private static void recover(int user, long dad2, ReportConductFailure.Group group) {
        try {
            ReportConductState state = ReportConductManager.onChatConductFailure(dad2, group.latestTime);
            String action = "STALE";
            if (state == null || !state.predatesApproval(group.latestTime)) {
                VisitUploadSync.RecoveryResult result = VisitUploadSync.retryAfterConductFailure(
                        user, dad2, group.messageIds, state == null ? null : state.approvalId);
                if (result == VisitUploadSync.RecoveryResult.DEFERRED) return;
                action = result.name();
            }
            acknowledge(user, group.messageIds);
            Globals.writeToMLOG("INFO", "ReportConductRecovery", "action=" + action
                    + ", dad2=" + dad2 + ", messages=" + group.messageIds.size() + ", upload_only=true");
        } catch (Exception error) {
            Globals.writeToMLOG("ERROR", "ReportConductRecovery", "Recovery retained: dad2=" + dad2
                    + ", error=" + error.getClass().getSimpleName());
        }
    }

    private static synchronized void acknowledge(int user, Set<Integer> messageIds) {
        // A queued replay is durable. Skipped notifications are consumed here too, so they
        // cannot block the next manual decision or consume its one recovery.
        SharedPreferences.Editor editor = prefs().edit();
        for (int id : messageIds) editor.putBoolean(ReportConductFailure.key(user, id), true);
        if (!editor.commit()) {
            throw new IllegalStateException("Cannot persist chat recovery receipt");
        }
    }
}
