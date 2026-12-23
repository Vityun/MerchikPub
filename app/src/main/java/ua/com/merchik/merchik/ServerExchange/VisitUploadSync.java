package ua.com.merchik.merchik.ServerExchange;

import ua.com.merchik.merchik.Utils.RpFaceAudit;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.ReportConductManager;
import ua.com.merchik.merchik.PhotoReports;
import ua.com.merchik.merchik.ServerExchange.TablesExchange.QuestionExchange;
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.data.UploadToServ.LogUploadToServ;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.TARCommentsRealm;
import ua.com.merchik.merchik.database.realm.tables.WpDataRealm;
import ua.com.merchik.merchik.database.room.AppDatabase;
import ua.com.merchik.merchik.database.room.RoomManager;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;

/** Explicit work-end/conduct upload, independent of the periodic full exchange and autoSend. */
public final class VisitUploadSync {
    private static final Gson JSON = new Gson();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long RETRY_MS = 60_000;
    private static final Runnable WAKE = VisitUploadSync::resume;
    private static boolean running;
    private static Run active;
    private static final java.util.concurrent.atomic.AtomicBoolean TASK_COMMENTS = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean ACHIEVEMENTS = new java.util.concurrent.atomic.AtomicBoolean();
    private VisitUploadSync() { }

    static boolean acquireAchievements() { return ACHIEVEMENTS.compareAndSet(false, true); }
    static void releaseAchievements() { ACHIEVEMENTS.set(false); }

    public static boolean acquireTaskComments() { return TASK_COMMENTS.compareAndSet(false, true); }
    public static void releaseTaskComments() {
        TASK_COMMENTS.set(false);
        MAIN.post(VisitUploadSync::sendNextLinkedComment);
    }

    // Only the prompt send is in memory; startUpdate remains in Realm until acknowledged.
    private enum Prompt { PHOTO_LINK, CORRECTION }
    private static final Map<String, Prompt> linkedComments = new LinkedHashMap<>();
    private static int linkedCommentsUser;

    static void sendLinkedComments(int user, Set<String> ids) {
        enqueueComments(user, ids, Prompt.PHOTO_LINK);
    }

    static void sendCorrection(int user, String id) {
        enqueueComments(user, java.util.Collections.singleton(id), Prompt.CORRECTION);
    }

    private static void enqueueComments(int user, Set<String> ids, Prompt prompt) {
        MAIN.post(() -> {
            if (user <= 0 || user != Globals.getCurrentUserId()) return;
            if (linkedCommentsUser != user) linkedComments.clear();
            linkedCommentsUser = user;
            for (String id : ids) {
                if (prompt == Prompt.CORRECTION) linkedComments.put(id, prompt);
                else linkedComments.putIfAbsent(id, prompt);
            }
            sendNextLinkedComment();
        });
    }

    private static void sendNextLinkedComment() {
        if (linkedComments.isEmpty() || TASK_COMMENTS.get()) return;
        if (linkedCommentsUser != Globals.getCurrentUserId()) {
            linkedComments.clear();
            return;
        }
        Iterator<Map.Entry<String, Prompt>> it = linkedComments.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Prompt> entry = it.next();
            String id = entry.getKey();
            Prompt prompt = entry.getValue();
            it.remove();
            TARCommentsDB row = TARCommentsRealm.getTARCommentById(id);
            if (row == null || !row.startUpdate || !String.valueOf(linkedCommentsUser).equals(row.getWho())) continue;
            // A resolved photo can wake a new draft as well as a legacy binding.
            if (PhotoEvidencePolicy.hasServerPhotoId(row.getPhoto()) || prompt == Prompt.CORRECTION) {
                new Exchange().uploadTARComments(row);
                if (TASK_COMMENTS.get()) return;
            }
        }
    }

    static void correctionConfirmed(int user, String id) {
        // Wake only journals waiting for this reply. The normal snapshot and all other
        // receipts are still required before an approved document_complete can run.
        MAIN.post(() -> {
            if (user != Globals.getCurrentUserId()) return;
            String needle = "\"TAR_COMMENT:" + id + "\"";
            for (Map.Entry<String, ?> entry : prefs().getAll().entrySet()) {
                if (!entry.getKey().startsWith(user + ":") || !(entry.getValue() instanceof String)) continue;
                String saved = (String) entry.getValue();
                if (!saved.contains(needle)) continue;
                try {
                    VisitUploadBatch batch = JSON.fromJson(saved, VisitUploadBatch.class);
                    if (active != null && active.batch.dad2 == batch.dad2) continue;
                    if (batch.retryCorrectedComment(id)) save(batch);
                } catch (RuntimeException error) {
                    Globals.writeToMLOG("ERROR", "VisitUpload/correction", error.getClass().getSimpleName());
                }
            }
            resume();
        });
    }

    private static SharedPreferences prefs() {
        return MyApplication.getAppContext().getSharedPreferences("visit_upload", Context.MODE_PRIVATE);
    }

    private static String key(int user, long dad2) { return user + ":" + dad2; }

    private static VisitUploadBatch read(int user, long dad2) {
        String value = prefs().getString(key(user, dad2), null);
        return value == null ? null : JSON.fromJson(value, VisitUploadBatch.class);
    }

    static VisitUploadBatch achievementReceipts(int user, long dad2) {
        // The visit journal commits the HTTP receipt before applying it to Room.
        return read(user, dad2);
    }

    /** Previous versions could record an answer receipt in any pending visit of this user. */
    public static boolean hasLegacyAnswerReceipt(int user, String id, JsonObject payload) {
        String needle = "\"ANSWER:" + id + "\"";
        for (Map.Entry<String, ?> entry : prefs().getAll().entrySet()) {
            if (!entry.getKey().startsWith(user + ":") || !(entry.getValue() instanceof String)) continue;
            String json = (String) entry.getValue();
            if (json.contains(needle) && JSON.fromJson(json, VisitUploadBatch.class).hasAnswerReceipt(id, payload)) return true;
        }
        return false;
    }

    private static void save(VisitUploadBatch batch) {
        if (!prefs().edit().putString(key(batch.userId, batch.dad2), JSON.toJson(batch)).commit()) {
            throw new IllegalStateException("Cannot persist visit upload");
        }
    }

    public static void request(long dad2) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            int user = Globals.getCurrentUserId();
            MAIN.post(() -> { if (user == Globals.getCurrentUserId()) request(dad2); });
            return;
        }
        int user = Globals.getCurrentUserId();
        if (user <= 0 || dad2 <= 0) throw new IllegalStateException("Missing upload user/visit");
        VisitUploadBatch batch = active != null && active.current() && active.batch.dad2 == dad2
                ? active.batch : read(user, dad2);
        if (batch == null) {
            batch = new VisitUploadBatch();
            batch.userId = user;
            batch.dad2 = dad2;
        }
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        if (wp == null) throw new IllegalStateException("Visit no longer available");
        if (active != null && active.batch == batch) active.revision++;
        batch.merge(VisitUploadRows.collect(wp, batch).rows);
        batch.complete = false;
        save(batch);
        MAIN.post(WAKE);
    }

    public static void ensureRequested(long dad2) {
        if (read(Globals.getCurrentUserId(), dad2) == null) request(dad2);
        else MAIN.post(WAKE);
    }

    enum RecoveryResult { DEFERRED, DUPLICATE, UNCHANGED, QUEUED }

    static RecoveryResult retryAfterConductFailure(int user, long dad2, Set<Integer> messageIds, String approvalId) {
        if (Looper.myLooper() != Looper.getMainLooper() || user != Globals.getCurrentUserId()) {
            throw new IllegalStateException("Recovery account/thread changed");
        }
        // Finish an in-flight request first so its old ACK cannot acknowledge the replayed rows.
        if (running) return RecoveryResult.DEFERRED;
        VisitUploadBatch batch = read(user, dad2);
        if (batch == null) {
            batch = new VisitUploadBatch();
            batch.userId = user;
            batch.dad2 = dad2;
        }
        if (batch.recoveryMessages.containsAll(messageIds)) {
            save(batch);
            return RecoveryResult.DUPLICATE;
        }
        long editVersion = VisitRecoveryEdits.watch(user, dad2, batch.recoveryEditVersion);
        if (!batch.allowsRecovery(approvalId, editVersion)) return RecoveryResult.UNCHANGED;
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        if (wp == null) return RecoveryResult.DEFERRED;
        applyAcknowledgements(batch);
        batch.merge(VisitUploadRows.collect(wp, batch).rows);
        if (!batch.retryAfterConductFailures(messageIds, approvalId, editVersion)) return RecoveryResult.DUPLICATE;
        // Snapshot and event receipt share one durable write, closing the replay-after-crash gap.
        save(batch);
        MAIN.post(WAKE);
        return RecoveryResult.QUEUED;
    }

    public static boolean ready(long dad2) {
        VisitUploadBatch batch = read(Globals.getCurrentUserId(), dad2);
        if (batch == null || !batch.complete) return false;
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        if (wp == null) return false;
        VisitUploadRows.Snapshot snapshot = VisitUploadRows.collect(wp, batch);
        if (batch.merge(snapshot.rows) || !VisitPhotoUploadPolicy.allReady(batch, snapshot.photos)
                || !batch.allAcknowledged(VisitPhotoUploadPolicy.pendingServerIds(batch, snapshot.photos))) {
            batch.complete = false;
            save(batch);
            MAIN.post(WAKE);
            return false;
        }
        return true;
    }

    public static void resume() {
        if (Looper.myLooper() != Looper.getMainLooper()) { MAIN.post(WAKE); return; }
        ReportConductRecovery.resume();
        if (running || Globals.getCurrentUserId() <= 0) return;
        MAIN.removeCallbacks(WAKE);
        boolean pending = false;
        for (Map.Entry<String, ?> entry : prefs().getAll().entrySet()) {
            if (!entry.getKey().startsWith(Globals.getCurrentUserId() + ":")) continue;
            try {
                VisitUploadBatch batch = JSON.fromJson((String) entry.getValue(), VisitUploadBatch.class);
                if (batch.complete) continue;
                pending = true;
                if (batch.retryAfter > System.currentTimeMillis()) continue;
                Run next = new Run(batch);
                running = true;
                active = next;
                active.sendNext();
                return;
            } catch (Exception error) {
                Globals.writeToMLOG("ERROR", "VisitUpload", "Cannot resume upload; kept queued: " + error.getClass().getSimpleName());
            }
        }
        if (pending) MAIN.postDelayed(WAKE, RETRY_MS);
    }

    private static void applyAcknowledgements(VisitUploadBatch batch) {
        for (VisitUploadBatch.Row row : batch.rows.values()) {
            if (row.acknowledgement != null && !row.applied) {
                VisitUploadRows.acknowledge(row, row.acknowledgement);
                row.applied = true;
                save(batch);
            }
        }
    }

    private static final class Run {
        final VisitUploadBatch batch;
        final AppDatabase room = RoomManager.SQL_DB;
        final Object realm = RealmManager.INSTANCE;
        final String session = Globals.getCurrentSessionId();
        boolean finished;
        int revision;
        boolean photosBlocked;
        boolean ownsAchievements;
        final Set<Integer> attemptedPhotoLookups = new HashSet<>();
        final Set<VisitUploadBatch.Kind> deferred = new HashSet<>();

        Run(VisitUploadBatch batch) { this.batch = batch; }

        boolean current() {
            return !finished && batch.userId == Globals.getCurrentUserId() && room == RoomManager.SQL_DB
                    && realm == RealmManager.INSTANCE && RealmManager.INSTANCE != null && !RealmManager.INSTANCE.isClosed()
                    && Objects.equals(session, Globals.getCurrentSessionId());
        }

        void sendNext() {
            prepare(false);
        }

        // Re-read after each HTTP boundary. Only the independent Room selects leave the main thread.
        void prepare(boolean afterPhotos) {
            if (!current()) { end(); return; }
            try {
                applyAcknowledgements(batch);
                WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(batch.dad2);
                if (wp == null) { fail("visit_missing"); return; }
                int requested = revision;
                VisitRoomRows.readAsync(room, batch.dad2, wp.getAddr_id(), wp.getClient_id(), batch.userId)
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(rows -> guarded(() -> {
                            WpDataDB latest = WpDataRealm.getWpDataRowByDad2Id(batch.dad2);
                            if (latest == null) { fail("visit_missing"); return; }
                            // An explicit request may have merged newer edits into this journal while IO ran.
                            if (requested != revision || !rows.matches(latest.getAddr_id(), latest.getClient_id())) {
                                prepare(afterPhotos);
                                return;
                            }
                            VisitUploadRows.Snapshot snapshot = VisitUploadRows.collect(latest, batch, rows);
                            batch.merge(snapshot.rows);
                            VisitUploadRows.resolvePhotoReferences(batch, snapshot.photos);
                            save(batch);
                            dispatch(snapshot.photos, afterPhotos);
                        }), error -> guarded(() -> fail("prepare_room_" + error.getClass().getSimpleName())));
            } catch (Exception error) { fail("prepare_" + error.getClass().getSimpleName()); }
        }

        void dispatch(List<StackPhotoDB> photos, boolean afterPhotos) {
            if (!current()) { end(); return; }
            if (!photosBlocked) {
                Set<Integer> files = new HashSet<>();
                for (StackPhotoDB photo : photos) {
                    if (!VisitPhotoUploadPolicy.ready(batch, photo)) files.add(photo.getId());
                }
                if (!files.isEmpty()) {
                    if (!afterPhotos) {
                        uploadPhotos(files);
                        return;
                    }
                    deferPhotos("photo_http_not_confirmed id=" + files.iterator().next());
                }
            }
            sendRows(photos);
        }

        void uploadPhotos(Set<Integer> files) {
            log("SEND photos=" + files.size());
            new PhotoReports(MyApplication.getAppContext()).uploadVisit(files, (photo, response) -> guarded(() -> {
                boolean received = VisitPhotoUploadPolicy.record(batch, photo, response.isSuccessful(), response.body());
                if (received) save(batch);
                log("PHOTO_HTTP id=" + photo.getId() + ", http=" + response.code()
                        + ", conductReceipt=" + received + "; normal photo state unchanged");
            }), retry -> guarded(() -> MAIN.post(() -> prepare(true))));
        }

        void sendRows(List<StackPhotoDB> photos) {
            try {
                Set<String> pendingPhotoIds = VisitPhotoUploadPolicy.pendingServerIds(batch, photos);
                List<VisitUploadBatch.Row> sent = new ArrayList<>(batch.next(deferred, pendingPhotoIds));
                if (sent.isEmpty()) {
                    Set<Integer> lookup = new HashSet<>();
                    for (StackPhotoDB photo : photos) {
                        boolean requiredWarehouse = photo.getCode_dad2() == batch.dad2 && VisitPhotoUploadPolicy.requiresWarehouseComment(photo);
                        boolean requiredReclamation = photo.getPhoto_hash() != null && batch.pendingReclamationPhotos.containsValue(photo.getPhoto_hash());
                        if ((requiredWarehouse || requiredReclamation) && pendingPhotoIds.contains(String.valueOf(photo.getId()))
                                && attemptedPhotoLookups.add(photo.getId())) lookup.add(photo.getId());
                    }
                    if (!lookup.isEmpty()) {
                        log("RESOLVE required photo IDs local=" + lookup);
                        PhotoHashExchange.refreshVisit(lookup, () -> guarded(() -> MAIN.post(this::sendNext)),
                                () -> guarded(() -> fail("required_photo_id_lookup_failed local=" + lookup)));
                        return;
                    }
                    if (!batch.allAcknowledged(pendingPhotoIds) || !VisitPhotoUploadPolicy.allReady(batch, photos)) {
                        if (!batch.pendingReclamationPhotos.isEmpty()) {
                            log("WAIT required TAR set_comment: comments=" + batch.pendingReclamationPhotos.keySet());
                        }
                        for (VisitUploadBatch.Row row : batch.rows.values()) {
                            if (row.requiredWarehouseComment && (row.acknowledgement == null || !row.applied)) {
                                log("WAIT FTS comment local=" + row.id + ", reason="
                                        + (row.missingCommentField() == null ? "set_comment_unconfirmed" : row.missingCommentField()));
                            }
                        }
                        fail("unconfirmed_queues=" + deferred + ", photos=" + photosBlocked);
                        return;
                    }
                    batch.complete = true;
                    batch.retryAfter = 0;
                    save(batch);
                    log("CONDUCT_READY: required data confirmed, photos awaiting server ID=" + pendingPhotoIds.size()
                            + "; photo metadata stays in normal queues; conduct requires a separate authorized command");
                    end();
                    MAIN.post(ReportConductManager::flushPending);
                    return;
                }
                VisitUploadBatch.Kind kind = sent.get(0).kind;
                if (kind == VisitUploadBatch.Kind.TAR_COMMENT) {
                    if (!TarCommentUpload.send(sent, this::applyCommentReceipts)) defer(kind, "another_uploader_running");
                    return;
                }
                if (kind == VisitUploadBatch.Kind.ANSWER) {
                    long before = QuestionExchange.uploadedThrough();
                    new QuestionExchange().uploadQuestionAnswers(() -> guarded(() -> {
                        if (QuestionExchange.uploadedThrough() > before) sendNext();
                        else defer(kind, "shared_upload_unconfirmed");
                    }));
                    return;
                }
                if (kind == VisitUploadBatch.Kind.TAR
                        && !VisitUploadBatch.positiveId(sent.get(0).data.get("code_dad2"))) {
                    defer(kind, "task_server_identity_missing");
                    return;
                }
                if (kind == VisitUploadBatch.Kind.ACHIEVEMENT) {
                    ownsAchievements = acquireAchievements();
                    if (!ownsAchievements) { defer(kind, "another_uploader_running"); return; }
                    // Check Room after acquiring ownership: the periodic uploader may just have committed.
                    Map<String, Integer> storedIds = new HashMap<>();
                    for (AchievementsSDB row : RoomManager.SQL_DB.achievementsDao().getByDad2(batch.dad2)) {
                        storedIds.put(String.valueOf(row.id), row.serverId);
                    }
                    sent.clear();
                    sent.addAll(batch.pendingAchievementCreates(storedIds));
                    save(batch);
                    if (sent.isEmpty()) {
                        releaseAchievementLease();
                        for (VisitUploadBatch.Row row : batch.rows.values()) {
                            if (row.kind == kind && row.acknowledgement == null) {
                                defer(kind, "missing_local_row element_id=" + row.id);
                                return;
                            }
                        }
                        MAIN.post(this::sendNext);
                        return;
                    }
                }
                Call<JsonObject> call;
                JsonObject request = null;
                if (kind == VisitUploadBatch.Kind.LOCATION) {
                    HashMap<String, String> map = new HashMap<>();
                    for (VisitUploadBatch.Row row : sent) {
                        String gp = VisitUploadBatch.string(row.data, "gp");
                        if (gp.isEmpty()) { defer(kind, "location_payload_missing id=" + row.id); return; }
                        map.put("gp[" + row.id + "]", gp);
                    }
                    call = RetrofitBuilder.getRetrofitInterface().UPLOAD_LOG_MP("location", "track", map);
                } else if (kind == VisitUploadBatch.Kind.LOG) {
                    ArrayList<LogUploadToServ> logs = new ArrayList<>();
                    for (VisitUploadBatch.Row row : sent) {
                        LogUploadToServ log = JSON.fromJson(row.data, LogUploadToServ.class);
                        log.setUpload_date(String.valueOf(System.currentTimeMillis() / 1000));
                        logs.add(log);
                    }
                    call = RetrofitBuilder.getRetrofitInterface().LOG("log", "save", logs);
                } else {
                    request = VisitUploadBatch.request(sent);
                    call = RetrofitBuilder.getRetrofitInterface().TEST_JSON_UPLOAD(RetrofitBuilder.contentType, request);
                }
                log("SEND " + kind + ", rows=" + sent.size());
                call.enqueue(new Callback<JsonObject>() {
                    @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                        if (!current()) { end(); return; }
                        try {
                            int accepted = 0;
                            if (response.isSuccessful()) {
                                for (VisitUploadBatch.Row row : sent) {
                                    JsonObject ack = VisitUploadBatch.accepted(row, response.body());
                                    if (ack == null) continue;
                                    if (batch.acknowledge(row, ack)) {
                                        accepted++;
                                        if (kind == VisitUploadBatch.Kind.ACHIEVEMENT) {
                                            log("ACK ACHIEVEMENT element_id=" + row.id + " id=" + VisitUploadBatch.string(ack, "id"));
                                        }
                                    }
                                }
                            }
                            save(batch);
                            applyAcknowledgements(batch);
                            if (accepted != sent.size()) {
                                defer(kind, "http=" + response.code() + " accepted=" + accepted + "/" + sent.size());
                            } else MAIN.post(Run.this::sendNext);
                        } catch (Exception error) { fail(kind + " ack_" + error.getClass().getSimpleName()); }
                        finally { releaseAchievementLease(); }
                    }
                    @Override public void onFailure(Call<JsonObject> call, Throwable error) {
                        releaseAchievementLease();
                        defer(kind, "transport_" + error.getClass().getSimpleName());
                    }
                });
                if (kind == VisitUploadBatch.Kind.RP) RpFaceAudit.upload(request, "visit");
            } catch (Exception error) { fail("send_" + error.getClass().getSimpleName()); }
        }

        void deferPhotos(String reason) {
            photosBlocked = true;
            deferred.add(VisitUploadBatch.Kind.PHOTO_COMMENT);
            deferred.add(VisitUploadBatch.Kind.PHOTO_DVI);
            deferred.add(VisitUploadBatch.Kind.PHOTO_SCORE);
            deferred.add(VisitUploadBatch.Kind.ACHIEVEMENT);
            deferred.add(VisitUploadBatch.Kind.TAR_CREATE);
            deferred.add(VisitUploadBatch.Kind.TAR_COMMENT);
            deferred.add(VisitUploadBatch.Kind.PLANOGRAM);
            log("WAIT " + reason);
        }

        void defer(VisitUploadBatch.Kind kind, String reason) {
            if (!current()) { end(); return; }
            deferred.add(kind);
            if (kind == VisitUploadBatch.Kind.TAR_CREATE) {
                deferred.add(VisitUploadBatch.Kind.TAR);
                deferred.add(VisitUploadBatch.Kind.TAR_COMMENT);
            }
            log("WAIT " + kind + " " + reason);
            MAIN.post(this::sendNext);
        }

        void guarded(Runnable action) {
            if (!current()) { end(); return; }
            try { action.run(); }
            catch (Exception error) { fail("callback_" + error.getClass().getSimpleName()); }
        }

        void fail(String reason) {
            if (finished) return;
            if (current()) {
                batch.complete = false;
                batch.retryAfter = System.currentTimeMillis() + RETRY_MS;
                try { save(batch); }
                catch (Exception error) { log("PERSIST_ERROR; original journal retained"); }
                log("RETRY " + reason + "; document_complete not sent");
            }
            end();
        }

        void releaseAchievementLease() {
            if (ownsAchievements) { ownsAchievements = false; releaseAchievements(); }
        }

        boolean applyCommentReceipts(Map<VisitUploadBatch.Row, JsonObject> receipts) {
            if (!current()) { end(); return false; }
            if (receipts.isEmpty()) {
                defer(VisitUploadBatch.Kind.TAR_COMMENT, "set_comment_unconfirmed");
                return false;
            }
            try {
                // TAR_COMMENT is sent one at a time. An explicit request may have refreshed the journal.
                Map.Entry<VisitUploadBatch.Row, JsonObject> receipt = receipts.entrySet().iterator().next();
                if (batch.acknowledge(receipt.getKey(), receipt.getValue())) {
                    save(batch);
                    applyAcknowledgements(batch);
                } else {
                    VisitUploadRows.acknowledgeComments(receipts);
                }
                MAIN.post(this::sendNext);
                return true;
            } catch (Exception error) {
                fail("TAR_COMMENT ack_" + error.getClass().getSimpleName());
                return false;
            }
        }

        void log(String message) { ReportConductManager.log("INFO", batch.dad2, "VisitUpload " + message); }

        void end() {
            if (finished) return;
            finished = true;
            releaseAchievementLease();
            running = false;
            if (active == this) active = null;
            MAIN.post(WAKE);
        }
    }
}
