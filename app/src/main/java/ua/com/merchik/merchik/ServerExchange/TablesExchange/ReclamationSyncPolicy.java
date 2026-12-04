package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.WorkerThread;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.function.Predicate;

import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.database.room.AppDatabase;
import ua.com.merchik.merchik.database.room.DaoInterfaces.SynchronizationCursorDao;

public final class ReclamationSyncPolicy {
    // New scope deliberately starts without the old, visit-date-limited watermark.
    static final String RESOURCE = "reclamation/list/posting_history_v1";

    private ReclamationSyncPolicy() { }

    static String historyScope(int userId) {
        return FilteredSyncPolicy.accountScope(userId, "all");
    }

    private static SharedPreferences emptyHistoryReceipts() {
        return MyApplication.getAppContext().getSharedPreferences(RESOURCE.replace('/', '_') + "_empty", Context.MODE_PRIVATE);
    }

    @WorkerThread
    public static boolean hasConfirmedHistory(AppDatabase db, int userId) {
        return hasConfirmedHistory(db.synchronizationCursorDao(), userId, key -> emptyHistoryReceipts().getBoolean(key, false));
    }

    static boolean hasConfirmedHistory(SynchronizationCursorDao cursors, int userId, Predicate<String> confirmedEmpty) {
        if (userId <= 0) return false;
        String scope = historyScope(userId);
        // A cursor for this history is only committed together with successfully imported rows.
        return cursors.get(RESOURCE, scope) != null || confirmedEmpty.test(scope);
    }

    @WorkerThread
    static boolean confirmEmptyHistory(String scope) {
        SharedPreferences prefs = emptyHistoryReceipts();
        return prefs.getBoolean(scope, false) || prefs.edit().putBoolean(scope, true).commit();
    }

    static JsonObject request(long from) {
        JsonObject request = new JsonObject();
        request.addProperty("mod", "reclamation");
        request.addProperty("act", "list");
        request.addProperty("dt_change_from", Long.toString(Math.max(0, from)));
        // date_from/date_to filter visit dates on the server, not reclamation posting dates.
        return request;
    }

    static TasksAndReclamationsSDB merge(TasksAndReclamationsSDB server,
                                       TasksAndReclamationsSDB local, Long started) {
        if (local == null) return server;
        if (Objects.equals(local.uploadStatus, 1)) return local;
        boolean pending = Objects.equals(local.voteDtUpload, 0L);
        boolean acknowledgedDuringRequest = local.voteDtUpload != null && local.voteDtUpload > 0
                && (started == null || local.voteDtUpload >= started);
        if (pending || acknowledgedDuringRequest) {
            server.voteScore = local.voteScore;
            server.vinovnikScore = local.vinovnikScore;
            server.vinovnikScoreComment = local.vinovnikScoreComment;
            server.sotrOpinionId = local.sotrOpinionId;
            server.dt_start_fact = local.dt_start_fact;
            server.dt_end_fact = local.dt_end_fact;
        }
        server.voteDtUpload = local.voteDtUpload;
        server.uploadStatus = local.uploadStatus;
        return server;
    }
}
