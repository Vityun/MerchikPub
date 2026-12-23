package ua.com.merchik.merchik.ServerExchange;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

/** Durable snapshots: a legacy uploader clearing a dirty flag is not an upload acknowledgement. */
@androidx.annotation.Keep
public final class VisitUploadBatch {
    @androidx.annotation.Keep
    public enum Kind {
        WP("plan", "update_data"), RP("report_prepare", "set_report_data"),
        PHOTO_COMMENT("images_view", "set_comment"), PHOTO_DVI("images_view", "set_dvi"),
        PHOTO_SCORE("images_view", "set_score"), VOTE("images_view", "set_score"),
        ACHIEVEMENT("images_achieve", "add_row"), AR("additional_requirements", "set_score"),
        TAR("reclamation", "update_data"), TAR_CREATE("reclamation", "create"),
        TAR_COMMENT("reclamation", "set_comment"), EKL("sms_verification", "verification_check"),
        PAUSE("plan", "pause_save"), PLANOGRAM("planogram", "vizit_showcase_save"),
        ANSWER("quest_data", "add_row"), LOCATION("location", "track"),
        PLAN_BUDGET("plan_budget", "wp_data_request_add"), LOG("log", "save");

        final String mod, act;
        Kind(String mod, String act) { this.mod = mod; this.act = act; }
    }

    @androidx.annotation.Keep
    public static final class Row {
        public Kind kind;
        public String id;
        public String authorId;
        public JsonObject data;
        public JsonObject acknowledgement;
        public boolean applied;
        public boolean requiredWarehouseComment;
        public boolean reclamationBindingOnly;

        String missingCommentField() {
            if (!requiredWarehouseComment) return null;
            if (string(data, "text").length() <= 10) return "comment_too_short";
            if (!positiveId(data.get("id"))) return "missing_photo_id";
            return null;
        }

        public Row(Kind kind, Object id, JsonObject data) {
            this.kind = kind;
            this.id = String.valueOf(id);
            this.data = data.deepCopy();
        }

        String key() { return kind + ":" + id; }
    }

    public int userId;
    public long dad2;
    public long retryAfter;
    public boolean complete;
    public Map<String, Row> rows = new LinkedHashMap<>();
    // Rebuilt from live Realm receipts on every collect, including the final dispatch check.
    final transient Map<String, String> pendingReclamationPhotos = new LinkedHashMap<>();
    final transient java.util.Set<String> replyFileHashes = new java.util.HashSet<>();

    boolean observeReclamationPhoto(boolean required, TARCommentsDB comment) {
        if (!required || !ReclamationPhotoReceipt.pending(comment)) return false;
        pendingReclamationPhotos.put(comment.getID(), comment.photo_hash);
        return true;
    }
    // Conduct-only HTTP receipts. Never replace StackPhotoDB's normal upload state.
    public Map<String, String> photoHttpReceipts = new LinkedHashMap<>();
    public java.util.Set<Integer> recoveryMessages = new java.util.HashSet<>();
    // This journal is already scoped by user and dad2. Message IDs alone cannot stop a
    // server that creates a different failure notification for every identical upload.
    private String recoveryApprovalId;
    long recoveryEditVersion;

    boolean allowsRecovery(String approvalId, long editVersion) {
        return recoveryMessages.isEmpty() || editVersion > recoveryEditVersion
                || (approvalId != null && !approvalId.equals(recoveryApprovalId));
    }

    public boolean retryAfterConductFailure(int messageId) {
        return retryAfterConductFailures(Collections.singleton(messageId));
    }

    boolean retryAfterConductFailures(java.util.Set<Integer> messageIds) {
        return retryAfterConductFailures(messageIds, null, 0);
    }

    boolean retryAfterConductFailures(java.util.Set<Integer> messageIds, String approvalId, long editVersion) {
        for (Integer id : messageIds) {
            if (id == null || id <= 0) throw new IllegalArgumentException("Missing failure message ID");
        }
        if (!allowsRecovery(approvalId, editVersion) || !recoveryMessages.addAll(messageIds)) return false;
        recoveryApprovalId = approvalId;
        recoveryEditVersion = editVersion;
        // Only an eligible recovery may invalidate previously confirmed uploads.
        if (photoHttpReceipts != null) photoHttpReceipts.keySet().removeIf(id -> {
            Row comment = rows.get(Kind.PHOTO_COMMENT + ":" + id);
            return comment == null || !comment.requiredWarehouseComment;
        });
        for (Row row : rows.values()) {
            // Replay updates only. Replaying acknowledged creates would duplicate server records.
            switch (row.kind) {
                case WP: case RP: case PHOTO_COMMENT: case PHOTO_DVI: case PHOTO_SCORE:
                case VOTE: case AR: case TAR: case EKL: case PAUSE: case PLANOGRAM:
                    if (row.acknowledgement != null && row.applied) {
                        row.acknowledgement = null;
                        row.applied = false;
                    }
                    break;
                default: break;
            }
        }
        if (complete) retryAfter = 0;
        complete = false;
        return true;
    }

    public boolean merge(List<Row> current) {
        java.util.Set<String> currentComments = new java.util.HashSet<>();
        for (Row row : current) if (row.kind == Kind.TAR_COMMENT) currentComments.add(row.key());
        boolean changed = rows.values().removeIf(row -> row.reclamationBindingOnly
                && (row.acknowledgement == null || row.applied) && !currentComments.contains(row.key()));
        for (Row row : current) {
            if (row.kind == Kind.AR) {
                boolean removed = rows.values().removeIf(old -> old.kind == Kind.AR && !old.id.equals(row.id)
                        && string(old.data, "element_id").equals(string(row.data, "element_id"))
                        && string(old.data, "tp_id").equals(string(row.data, "tp_id")));
                if (removed) { complete = false; changed = true; }
            }
            Row previous = rows.get(row.key());
            if (row.kind == Kind.TAR_COMMENT && previous != null
                    && previous.acknowledgement != null && !previous.applied) continue;
            // add_row creates one server identity per local achievement, including edits made in flight.
            if (row.kind == Kind.ACHIEVEMENT && previous != null && previous.acknowledgement != null) continue;
            if (previous == null || !previous.data.equals(row.data)
                    || row.kind == Kind.TAR_COMMENT && !java.util.Objects.equals(previous.authorId, row.authorId)
                    || previous.requiredWarehouseComment != row.requiredWarehouseComment
                    || previous.reclamationBindingOnly && !row.reclamationBindingOnly && previous.acknowledgement == null) {
                rows.put(row.key(), row);
                complete = false;
                changed = true;
            }
        }
        return changed;
    }

    public boolean tracks(Kind kind, Object id) { return rows.containsKey(kind + ":" + id); }

    // Only expedite a wait for this reply. A transport retry for any other row keeps its deadline.
    boolean retryCorrectedComment(String id) {
        if (complete || retryAfter <= 0) return false;
        Row comment = rows.get(Kind.TAR_COMMENT + ":" + id);
        if (comment == null || comment.acknowledgement != null) return false;
        for (Row row : rows.values()) {
            if (row != comment && (row.acknowledgement == null || !row.applied)) return false;
        }
        retryAfter = 0;
        return true;
    }

    // Only a full live visit snapshot can retire legacy edits from a saved conduct journal.
    // The independent Realm upload queue retains the edits. Always apply durable receipts first.
    void reconcileRequiredComments(List<Row> current) {
        java.util.Set<String> pending = new java.util.HashSet<>();
        for (Row row : current) if (row.kind == Kind.TAR_COMMENT) pending.add(row.key());
        rows.values().removeIf(row -> row.kind == Kind.TAR_COMMENT
                && (row.applied || row.acknowledgement == null && !pending.contains(row.key())));
    }

    boolean needsAnswer(String objectId) {
        // Older answers made outside a visit have no object_id.
        return objectId == null || objectId.isEmpty() || "0".equals(objectId) || String.valueOf(dad2).equals(objectId);
    }

    void reconcileAnswers(long uploadedThrough) {
        rows.values().removeIf(row -> row.kind == Kind.ANSWER
                && ((row.acknowledgement == null && !needsAnswer(string(row.data, "object_id")))
                || Long.parseLong(row.id) <= uploadedThrough));
    }

    boolean hasAnswerReceipt(String id, JsonObject data) {
        Row row = rows.get(Kind.ANSWER + ":" + id);
        return row != null && row.acknowledgement != null && row.data.equals(data);
    }

    void discardUnavailablePhoto(int localId) {
        for (Kind kind : new Kind[]{Kind.PHOTO_COMMENT, Kind.PHOTO_DVI, Kind.PHOTO_SCORE}) {
            rows.remove(kind + ":" + localId);
        }
        if (photoHttpReceipts != null) photoHttpReceipts.remove(String.valueOf(localId));
    }

    public List<Row> next() {
        return next(java.util.Collections.emptySet());
    }

    public boolean allAcknowledged() {
        return allAcknowledged(java.util.Collections.emptySet());
    }

    public boolean allAcknowledged(java.util.Set<String> photosWithoutServerId) {
        if (!pendingReclamationPhotos.isEmpty()) return false;
        for (Row row : rows.values()) {
            if (row.missingCommentField() != null) return false;
            if (waitsForPhotoId(row, photosWithoutServerId)) continue;
            if (row.acknowledgement == null || !row.applied) return false;
        }
        return true;
    }

    public List<Row> next(java.util.Set<Kind> deferred) {
        return next(deferred, java.util.Collections.emptySet());
    }

    public List<Row> next(java.util.Set<Kind> deferred, java.util.Set<String> photosWithoutServerId) {
        List<Row> result = new ArrayList<>();
        for (Row row : rows.values()) {
            if (row.acknowledgement != null || deferred.contains(row.kind)) continue;
            if (row.missingCommentField() != null) continue;
            if (row.kind == Kind.TAR_COMMENT && !TarCommentReconciliation.canSync(row)) continue;
            if (waitsForPhotoId(row, photosWithoutServerId)) continue;
            if (!result.isEmpty() && result.get(0).kind != row.kind) continue;
            if (!result.isEmpty() && row.kind == Kind.AR
                    && !string(result.get(0).data, "tp_id").equals(string(row.data, "tp_id"))) continue;
            result.add(row);
            // These endpoints have single-row/positional responses, not a reliable batch key.
            if (row.kind == Kind.WP || row.kind == Kind.TAR || row.kind == Kind.TAR_CREATE
                    || row.kind == Kind.TAR_COMMENT || row.kind == Kind.PAUSE || result.size() == 100) break;
        }
        return result;
    }

    private static boolean waitsForPhotoId(Row row, java.util.Set<String> photosWithoutServerId) {
        return (row.kind == Kind.PHOTO_COMMENT || row.kind == Kind.PHOTO_DVI || row.kind == Kind.PHOTO_SCORE)
                && !positiveId(row.data.get("id")) && photosWithoutServerId.contains(row.id);
    }

    /** Reconcile persisted visit snapshots under the shared upload lock before issuing add_row. */
    List<Row> pendingAchievementCreates(Map<String, Integer> localServerIds) {
        List<Row> pending = new ArrayList<>();
        for (Row row : rows.values()) {
            if (row.kind != Kind.ACHIEVEMENT || row.acknowledgement != null) continue;
            // A missing local ID can be an old snapshot whose Room key changed after a download.
            if (!localServerIds.containsKey(row.id)) continue;
            Integer serverId = localServerIds.get(row.id);
            if (serverId != null && serverId > 0) {
                JsonObject receipt = new JsonObject();
                receipt.addProperty("element_id", row.id);
                receipt.addProperty("id", serverId);
                receipt.addProperty("state", true);
                row.acknowledgement = receipt;
                row.applied = true;
            } else if (pending.size() < 100) {
                pending.add(row);
            }
        }
        return pending;
    }

    int acknowledgedAchievementId(String localId) {
        Row row = rows.get(Kind.ACHIEVEMENT + ":" + localId);
        if (row == null || row.acknowledgement == null) return 0;
        String id = string(row.acknowledgement, "id");
        try { return Math.max(0, Integer.parseInt(id)); }
        catch (NumberFormatException invalidId) { return 0; }
    }

    public boolean acknowledge(Row sent, JsonObject acknowledgement) {
        Row current = rows.get(sent.key());
        if (current == null || (sent.kind != Kind.ACHIEVEMENT && !current.data.equals(sent.data))) return false;
        current.acknowledgement = acknowledgement.deepCopy();
        return true;
    }

    public void reconcileCreatedTask(String localId, String serverId, Long dad2) {
        Row update = rows.remove(Kind.TAR + ":" + localId);
        if (update != null) {
            update.id = serverId;
            update.data.addProperty("element_id", Integer.parseInt(serverId));
            // A freshly collected edit under the server ID is newer than the queued local-ID row.
            rows.putIfAbsent(update.key(), update);
        }
        for (Row row : rows.values()) {
            if (row.acknowledgement != null) continue;
            if (row.kind == Kind.TAR && serverId.equals(row.id) && dad2 != null && dad2 > 0) {
                row.data.addProperty("code_dad2", dad2);
            }
            if (row.kind == Kind.TAR_COMMENT && localId.equals(string(row.data, "id"))) {
                row.data.addProperty("id", serverId);
            }
        }
    }

    public void reconcileCommentId(Row row, String serverId) {
        rows.remove(row.key());
        row.id = serverId;
        row.data.addProperty("comment_id", serverId);
        rows.putIfAbsent(row.key(), row);
    }

    public static JsonObject request(List<Row> rows) {
        Kind kind = rows.get(0).kind;
        if (kind == Kind.ANSWER) throw new IllegalStateException("Answers are sent by QuestionExchange");
        JsonObject request = new JsonObject();
        request.addProperty("mod", kind.mod);
        request.addProperty("act", kind.act);
        JsonArray data = new JsonArray();
        for (Row row : rows) {
            JsonObject payload = row.data.deepCopy();
            if (kind == Kind.WP) {
                // Persisted/replayed payloads must not carry the legacy conduct command either.
                payload.remove("status_set");
                payload.remove("set_status");
            }
            if (kind == Kind.TAR_COMMENT && !PhotoEvidencePolicy.hasServerPhotoId(string(payload, "photo_id"))) {
                payload.remove("photo_id"); // Also handle journals saved before the hash-only protocol.
            }
            data.add(payload);
        }
        request.add(kind == Kind.PLANOGRAM ? "list" : "data", data);
        return request;
    }

    public static boolean yes(JsonElement value) {
        return value != null && value.isJsonPrimitive()
                && ("true".equalsIgnoreCase(value.getAsString()) || "1".equals(value.getAsString()));
    }

    public static String string(JsonObject object, String field) {
        JsonElement value = object == null ? null : object.get(field);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    static boolean error(JsonObject object) {
        JsonElement value = object.get("error");
        if (value != null && !value.isJsonNull() && !value.isJsonPrimitive()) return true;
        String error = string(object, "error");
        return !error.isEmpty() && !"0".equals(error) && !"false".equals(error);
    }

    private static boolean hasOtherResults(JsonObject body, String expected) {
        for (String field : new String[]{"plan", "list", "data", "result", "geo_result", "log"}) {
            if (!field.equals(expected) && body.has(field) && !body.get(field).isJsonNull()) return true;
        }
        return false;
    }

    /** Null means unconfirmed; never infer acceptance from HTTP 200 or a nonempty list. */
    public static JsonObject accepted(Row sent, JsonObject body) {
        if (sent.kind == Kind.TAR_COMMENT) {
            JsonObject item = TarCommentReconciliation.result(sent, body, 0, 1);
            return item != null && TarCommentReconciliation.direct(sent, item) ? item : null;
        }
        if (sent.kind == Kind.LOG) {
            if (body == null || error(body) || (body.has("state") && !yes(body.get("state")))) return null;
            JsonElement log = body.get("log");
            JsonElement item = log != null && log.isJsonObject() ? log.getAsJsonObject().get(sent.id) : null;
            if (item == null || !item.isJsonObject()) return null;
            JsonObject row = item.getAsJsonObject();
            // log/save returns keyed receipts; older responses have no state field.
            return !error(row) && (row.has("state") ? yes(row.get("state")) : row.size() > 0) ? row : null;
        }
        if (body == null || error(body)) return null;
        boolean optionalState = sent.kind == Kind.AR && (!body.has("state") || body.get("state").isJsonNull());
        // images_achieve/add_row returns state=false even when individual creates have committed.
        String state = string(body, "state");
        boolean achievementRows = sent.kind == Kind.ACHIEVEMENT && ("false".equalsIgnoreCase(state) || "0".equals(state));
        if (!optionalState && !achievementRows && !yes(body.get("state"))) return null;
        String field = sent.kind == Kind.WP ? "plan"
                : sent.kind == Kind.LOCATION ? "geo_result" : "list";
        if (sent.kind == Kind.RP || sent.kind == Kind.PLAN_BUDGET) field = "data";
        JsonElement list = body.get(field);
        if (sent.kind == Kind.PLANOGRAM && list != null && list.isJsonObject()) {
            return yes(list.getAsJsonObject().get(sent.id)) ? body : null;
        }
        if (sent.kind == Kind.LOCATION && list != null && list.isJsonObject()) {
            JsonElement item = list.getAsJsonObject().get(sent.id);
            return item != null && item.isJsonObject() && yes(item.getAsJsonObject().get("state"))
                    && !error(item.getAsJsonObject()) && positiveId(item.getAsJsonObject().get("geo_id")) ? item.getAsJsonObject() : null;
        }
        if (list != null && list.isJsonArray()) {
            if (sent.kind == Kind.WP && list.getAsJsonArray().size() == 0
                    && !hasOtherResults(body, field)) return body;
            JsonObject found = null;
            for (JsonElement item : list.getAsJsonArray()) {
                if (!item.isJsonObject()) continue;
                JsonObject row = item.getAsJsonObject();
                String id = string(row, "element_id");
                if (sent.kind == Kind.EKL && id.isEmpty()) id = string(row, "id");
                boolean positional = (sent.kind == Kind.TAR
                        || sent.kind == Kind.PAUSE) && list.getAsJsonArray().size() == 1 && id.isEmpty();
                String expectedId = string(sent.data, "element_id");
                if (expectedId.isEmpty()) expectedId = sent.id;
                if (!expectedId.equals(id) && !positional) continue;
                if (found != null) return null;
                if (error(row) || (row.has("state") && !yes(row.get("state")))) return null;
                if (sent.kind != Kind.WP && sent.kind != Kind.ANSWER
                        && !yes(row.get("state"))) return null;
                if (sent.kind == Kind.ACHIEVEMENT) {
                    try {
                        if (Integer.parseInt(string(row, "id")) <= 0) return null;
                    } catch (NumberFormatException invalidId) { return null; }
                }
                if ((sent.kind == Kind.PLAN_BUDGET || sent.kind == Kind.TAR_CREATE)
                        && !positiveId(row.get("id"))) return null;
                found = row;
            }
            return found;
        }
        // Single-row endpoints also acknowledge idempotent updates without a changed-fields list.
        if ((sent.kind == Kind.WP || sent.kind == Kind.PAUSE || sent.kind == Kind.TAR)
                && (list == null || list.isJsonNull()) && !hasOtherResults(body, field)) return body;
        return null;
    }

    static boolean positiveId(JsonElement value) {
        try { return value != null && value.getAsLong() > 0; }
        catch (RuntimeException e) { return false; }
    }
}
