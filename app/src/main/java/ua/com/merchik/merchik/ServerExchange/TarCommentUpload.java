package ua.com.merchik.merchik.ServerExchange;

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
    private final SharedPreferences pending = TarCommentIssues.preferences();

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
            for (Row sent : receipts.keySet()) {
                String notice = TarCommentIssues.noticeKey(user, sent.id);
                if (pending.contains(notice)) VisitUploadSync.correctionConfirmed(user, sent.id);
                editor.remove(key(sent)).remove(notice);
            }
            editor.apply();
        } finally {
            VisitUploadSync.releaseTaskComments();
        }
    }

    private String key(Row row) { return user + ":" + row.id; }

    @Override public String lookup(Row row) { return pending.getString(key(row), null); }

    @Override public void remember(Map<Row, TarCommentRetry> changes) {
        SharedPreferences.Editor editor = pending.edit();
        for (Map.Entry<Row, TarCommentRetry> entry : changes.entrySet()) {
            Row row = entry.getKey();
            TarCommentRetry retry = entry.getValue();
            editor.putString(key(row), retry.encode(row));
            if (retry.reason != null) {
                editor.putBoolean(TarCommentIssues.noticeKey(user, row.id), true);
                log("validation rejected; waiting for edit tar=" + VisitUploadBatch.string(row.data, "id")
                        + " local_id=" + row.id);
            } else {
                log("verify comment_id=" + row.id + " returned=" + retry.returned
                        + " retry_in_s=" + retry.delaySeconds);
            }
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
            JsonObject request = VisitUploadBatch.request(outgoing);
            Response<JsonObject> response = RetrofitBuilder.getRetrofitInterface()
                    .TEST_JSON_UPLOAD(RetrofitBuilder.contentType, request).execute();
            if (response.isSuccessful()) {
                logPhotoReplies(outgoing, request, response.body());
                return response.body();
            }
            log("set_comment failed http=" + response.code());
        } catch (IOException | RuntimeException error) {
            log("set_comment failed " + error.getClass().getSimpleName());
        }
        return null;
    }

    private static void logPhotoReplies(List<Row> outgoing, JsonObject request, JsonObject body) {
        try {
            for (int i = 0; i < outgoing.size(); i++) {
                JsonObject data = request.getAsJsonArray("data").get(i).getAsJsonObject();
                String hash = VisitUploadBatch.string(data, "photo_hash");
                if (!TarCommentPhotoLinks.hasHash(hash)) continue;
                JsonObject item = TarCommentReconciliation.result(outgoing.get(i), body, i, outgoing.size());
                log("set_comment tar_id=" + VisitUploadBatch.string(data, "id")
                        + " photo_id=" + (data.has("photo_id") ? VisitUploadBatch.string(data, "photo_id") : "omitted")
                        + " photo_hash=" + hash
                        + " returned_comment_id=" + (item == null ? "unconfirmed" : TarCommentReconciliation.commentId(item)));
            }
        } catch (RuntimeException ignored) {
            // Diagnostics must never turn a successful set_comment into a retry.
        }
    }

    private static void log(String message) {
        Globals.writeToMLOG("INFO", "uploadTARComments", message);
    }
}
