package ua.com.merchik.merchik.ServerExchange;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import retrofit2.Response;
import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.Row;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.TARCommentsResponse;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.TARCommentsRealm;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;

/** One lease covers both HTTP steps and applying receipts, for background and conduct uploads alike. */
final class TarCommentUpload implements TarCommentReconciliation.Gateway {
    private final int user = Globals.getCurrentUserId();
    private final String session = Globals.getCurrentSessionId();
    private final Object realm = RealmManager.INSTANCE;
    private final SharedPreferences pending = MyApplication.getAppContext()
            .getSharedPreferences("tar_comment_verification", Context.MODE_PRIVATE);

    private TarCommentUpload() {}

    interface ReceiptHandler {
        boolean save(Map<Row, JsonObject> receipts);
    }

    static boolean send(List<Row> rows, ReceiptHandler handler) {
        if (!VisitUploadSync.acquireTaskComments()) return false;
        try {
            TarCommentUpload upload = new TarCommentUpload();
            List<Row> snapshots = new ArrayList<>();
            for (Row row : rows) {
                Row copy = new Row(row.kind, row.id, row.data);
                copy.authorId = row.authorId;
                snapshots.add(copy);
            }
            Single.fromCallable(() -> TarCommentReconciliation.sync(snapshots, upload))
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(receipts -> upload.finish(receipts, handler), error -> {
                        log("sync failed " + error.getClass().getSimpleName());
                        upload.finish(Collections.emptyMap(), handler);
                    });
            return true;
        } catch (RuntimeException error) {
            VisitUploadSync.releaseTaskComments();
            throw error;
        }
    }

    private boolean current() {
        return user > 0 && user == Globals.getCurrentUserId() && Objects.equals(session, Globals.getCurrentSessionId())
                && realm != null && realm == RealmManager.INSTANCE;
    }

    private void finish(Map<Row, JsonObject> receipts, ReceiptHandler handler) {
        try {
            if (!current() || RealmManager.INSTANCE.isClosed()) {
                handler.save(Collections.emptyMap());
                return;
            }
            // A parallel download may have inserted the replacement ID. Protect edits on that
            // row without rolling back the other successful adds in the same response.
            if (!receipts.isEmpty()) receipts.entrySet().removeIf(entry -> {
                String id = TarCommentReconciliation.commentId(entry.getValue());
                if (id.equals(entry.getKey().id)) return false;
                TARCommentsDB target = TARCommentsRealm.getTARCommentById(id);
                return target != null && (target.startUpdate || !TarCommentReconciliation.matches(entry.getKey(), target));
            });
            if (!handler.save(receipts) || receipts.isEmpty()) return;
            SharedPreferences.Editor editor = pending.edit();
            for (Row sent : receipts.keySet()) editor.remove(key(sent));
            editor.apply();
        } finally {
            VisitUploadSync.releaseTaskComments();
        }
    }

    private String key(Row row) { return user + ":" + row.id; }

    @Override public String lookup(Row row) { return pending.getString(key(row), null); }

    @Override public void remember(Map<Row, String> conflicts) {
        SharedPreferences.Editor editor = pending.edit();
        for (Map.Entry<Row, String> entry : conflicts.entrySet()) {
            editor.putString(key(entry.getKey()), TarCommentReconciliation.pending(entry.getKey(), entry.getValue()));
            log("verify comment_id=" + entry.getKey().id + " returned=" + entry.getValue());
        }
        if (!editor.commit()) log("failed to persist verification");
    }

    @Override public List<TARCommentsDB> read(List<Row> updates) {
        if (!current()) return null;
        long now = System.currentTimeMillis() / 1000;
        long from = now;
        for (Row row : updates) {
            String dt = VisitUploadBatch.string(row.data, "dt");
            try {
                long seconds = Long.parseLong(dt);
                if (seconds > 0 && seconds < from) from = seconds;
            } catch (NumberFormatException ignored) { /* include today's additions */ }
        }
        JsonObject request = VisitUploadRows.data("mod", "reclamation", "act", "list_comment",
                "date_from", Clock.getHumanTimeYYYYMMDD(from - 86400), "date_to", Clock.getHumanTimeYYYYMMDD(now + 86400));
        try {
            Response<TARCommentsResponse> response = RetrofitBuilder.getRetrofitInterface()
                    .GET_TABLE_ReclamationComments(RetrofitBuilder.contentType, request).execute();
            TARCommentsResponse body = response.body();
            if (response.isSuccessful() && body != null && Boolean.TRUE.equals(body.getState())
                    && (body.error == null || body.error.isJsonNull() || body.error.isJsonPrimitive()
                    && !ReclamationPhotoReceipt.hasError(body.error.getAsString()))) return body.getList();
            log("list_comment unconfirmed http=" + response.code());
        } catch (IOException | RuntimeException error) {
            log("list_comment failed " + error.getClass().getSimpleName());
        }
        return null;
    }

    @Override public JsonObject write(List<Row> outgoing) {
        if (!current()) return null;
        try {
            Response<JsonObject> response = RetrofitBuilder.getRetrofitInterface()
                    .TEST_JSON_UPLOAD(RetrofitBuilder.contentType, VisitUploadBatch.request(outgoing)).execute();
            if (response.isSuccessful()) return response.body();
            log("set_comment failed http=" + response.code());
        } catch (IOException | RuntimeException error) {
            log("set_comment failed " + error.getClass().getSimpleName());
        }
        return null;
    }

    private static void log(String message) {
        Globals.writeToMLOG("INFO", "uploadTARComments", message);
    }
}
