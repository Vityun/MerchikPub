package ua.com.merchik.merchik.ServerExchange;

import static ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.string;
import static ua.com.merchik.merchik.Utils.PhotoEvidencePolicy.hasServerPhotoId;
import static ua.com.merchik.merchik.Utils.PhotoEvidencePolicy.isUsableHash;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.Row;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

/** A successful set_comment with a different ID is a lookup hint, never a receipt by itself. */
final class TarCommentReconciliation {
    private TarCommentReconciliation() {}

    interface Gateway {
        default long nowSeconds() { return System.currentTimeMillis() / 1000; }
        String lookup(Row row);
        void remember(Map<Row, TarCommentRetry> changes);
        List<TARCommentsDB> read(List<Row> updates);
        JsonObject write(List<Row> outgoing);
    }

    // Existing IDs can be verified via list_comment even if one attachment field is missing.
    static boolean canSync(Row row) {
        return validId(string(row.data, "comment_id")) || !missingPhotoHash(row);
    }

    private static boolean missingPhotoHash(Row row) {
        return hasServerPhotoId(string(row.data, "photo_id"))
                && !TarCommentPhotoLinks.hasHash(string(row.data, "photo_hash"));
    }

    // Resolving an attachment while set_comment is in flight is not a user edit.
    static boolean sameReply(JsonObject sent, JsonObject current) {
        if (sent.equals(current)) return true;
        JsonObject original = sent.deepCopy();
        if (!hasServerPhotoId(string(sent, "photo_id"))) {
            original.remove("photo_id"); // Legacy snapshots used "0" instead of omitting the field.
            if (TarCommentPhotoLinks.hasHash(string(sent, "photo_hash")) && hasServerPhotoId(string(current, "photo_id"))) {
                original.add("photo_id", current.get("photo_id"));
            }
        } else if (!TarCommentPhotoLinks.hasHash(string(sent, "photo_hash"))
                && TarCommentPhotoLinks.hasHash(string(current, "photo_hash"))) {
            original.add("photo_hash", current.get("photo_hash"));
        }
        return original.equals(current);
    }

    static Map<Row, JsonObject> sync(List<Row> rows, Gateway gateway) {
        Map<Row, JsonObject> receipts = new LinkedHashMap<>();
        Map<Row, TarCommentRetry> eligible = new LinkedHashMap<>();
        List<Row> updates = new ArrayList<>();
        long now = gateway.nowSeconds();
        for (Row row : rows) {
            if (!canSync(row)) continue;
            TarCommentRetry retry = TarCommentRetry.load(row, gateway.lookup(row));
            if (retry != null && !retry.due(now)) continue;
            eligible.put(row, retry);
            if (validId(string(row.data, "comment_id"))) updates.add(row);
        }

        // Catch pairs that are already on the server, including updates left by older clients.
        List<TARCommentsDB> existing = updates.isEmpty() ? null : gateway.read(updates);
        List<Row> outgoing = new ArrayList<>();
        Map<Row, TarCommentRetry> changes = new LinkedHashMap<>();
        for (Map.Entry<Row, TarCommentRetry> entry : eligible.entrySet()) {
            Row row = entry.getKey();
            if (!validId(string(row.data, "comment_id"))) {
                outgoing.add(row);
                continue;
            }
            if (existing == null) continue;
            TarCommentRetry retry = entry.getValue();
            JsonObject receipt = verify(row, retry == null ? null : retry.returned, existing);
            if (receipt != null) receipts.put(row, receipt);
            // A missing or delayed list entry does not undo a successful add.
            else if (retry != null) changes.put(row, retry.afterMiss(gateway.nowSeconds()));
            else if (!missingPhotoHash(row)) outgoing.add(row);
        }

        JsonObject body = outgoing.isEmpty() ? null : gateway.write(outgoing);
        List<Row> conflicts = new ArrayList<>();
        for (int i = 0; i < outgoing.size(); i++) {
            Row row = outgoing.get(i);
            JsonObject item = responseItem(row, body, i, outgoing.size());
            if (TarCommentRetry.rejectsText(item)) {
                changes.put(row, TarCommentRetry.rejected(item));
                continue;
            }
            if (!accepted(item)) continue;
            String requested = string(row.data, "comment_id");
            if (direct(row, item)) receipts.put(row, item);
            else if (validId(requested) && !requested.equals(commentId(item))) {
                changes.put(row, TarCommentRetry.verify(commentId(item)));
                conflicts.add(row);
            }
        }
        // Persist replacement IDs before the immediate re-read, even if the connection fails.
        if (!changes.isEmpty()) gateway.remember(changes);
        if (!conflicts.isEmpty()) {
            List<TARCommentsDB> refreshed = gateway.read(conflicts);
            if (refreshed != null) {
                Map<Row, TarCommentRetry> missed = new LinkedHashMap<>();
                for (Row row : conflicts) {
                    TarCommentRetry retry = changes.get(row);
                    JsonObject receipt = verify(row, retry.returned, refreshed);
                    if (receipt != null) receipts.put(row, receipt);
                    else missed.put(row, retry.afterMiss(gateway.nowSeconds()));
                }
                if (!missed.isEmpty()) gateway.remember(missed);
            }
        }
        return receipts;
    }

    // The legacy batch endpoint returns positional results, including a slot for each rejection.
    static JsonObject result(Row sent, JsonObject body, int index, int count) {
        JsonObject item = responseItem(sent, body, index, count);
        return accepted(item) ? item : null;
    }

    private static JsonObject responseItem(Row sent, JsonObject body, int index, int count) {
        if (body == null) return null;
        JsonElement list = body.get("list");
        JsonObject item;
        if (list == null || list.isJsonNull() || list.isJsonArray() && list.getAsJsonArray().size() == 0) {
            // Never assign a request-wide rejection to an arbitrary row of a batch.
            if (count != 1 || !TarCommentRetry.rejectsText(body)) return null;
            item = body;
        } else {
            if (!VisitUploadBatch.yes(body.get("state")) || VisitUploadBatch.error(body)
                    || !list.isJsonArray() || list.getAsJsonArray().size() != count
                    || !list.getAsJsonArray().get(index).isJsonObject()) return null;
            item = list.getAsJsonArray().get(index).getAsJsonObject();
        }
        String element = string(item, "element_id");
        return element.isEmpty() || element.equals(sent.id) ? item : null;
    }

    private static boolean accepted(JsonObject item) {
        return item != null && VisitUploadBatch.yes(item.get("state")) && !VisitUploadBatch.error(item)
                && validId(commentId(item));
    }

    static boolean direct(Row sent, JsonObject item) {
        JsonObject info = item.has("info") && item.get("info").isJsonObject() ? item.getAsJsonObject("info") : item;
        return ReclamationPhotoReceipt.matches(string(sent.data, "comment_id"), commentId(item),
                string(sent.data, "photo_id"), info.has("photo_id") ? string(info, "photo_id") : null,
                item.has("photo_id") ? string(item, "photo_id") : null);
    }

    static String commentId(JsonObject item) {
        JsonObject info = item.has("info") && item.get("info").isJsonObject() ? item.getAsJsonObject("info") : item;
        return string(info, "comment_id");
    }

    static boolean validId(String id) {
        if (id == null || id.isEmpty()) return false;
        try {
            int value = Integer.parseInt(id);
            return value > 0 && Integer.toString(value).equals(id);
        } catch (NumberFormatException invalid) { return false; }
    }

    static boolean matches(Row sent, TARCommentsDB server) {
        if (server == null || sent.authorId == null || !sent.authorId.equals(server.getWho())
                || !string(sent.data, "id").equals(server.getRId())
                || server.getComment() == null || !string(sent.data, "comment").trim().equals(server.getComment().trim())) {
            return false;
        }
        String report = string(sent.data, "report_id");
        if (hasServerPhotoId(report) && !report.equals(server.getReportId())) return false;
        String photo = string(sent.data, "photo_id");
        String hash = string(sent.data, "photo_hash");
        if (isUsableHash(hash) && isUsableHash(server.photo_hash) && !hash.equalsIgnoreCase(server.photo_hash)) return false;
        if (hasServerPhotoId(photo)) return photo.equals(server.getPhoto());
        if (isUsableHash(hash)) return hash.equalsIgnoreCase(server.photo_hash);
        return !hasServerPhotoId(server.getPhoto()) && !isUsableHash(server.photo_hash);
    }

    static JsonObject verify(Row sent, String candidate, List<TARCommentsDB> downloaded) {
        String requested = string(sent.data, "comment_id");
        if (!validId(requested)) return null;
        TARCommentsDB matched = null;
        // Previous versions discarded replacement IDs. Only recover an equivalent photo reply
        // from the same second when there is no specific server-issued candidate to check.
        String dt = string(sent.data, "dt");
        boolean legacy = candidate == null && VisitUploadBatch.positiveId(sent.data.get("dt"))
                && hasServerPhotoId(string(sent.data, "photo_id"));
        for (TARCommentsDB server : downloaded) {
            if (server == null || !validId(server.getID())) continue;
            String id = server.getID();
            boolean equivalent = legacy && dt.equals(server.getDt()) && Integer.parseInt(id) > Integer.parseInt(requested);
            if (!requested.equals(id) && !id.equals(candidate) && !equivalent) continue;
            if (!matches(sent, server)) continue;
            if (requested.equals(id)) {
                matched = server;
                break;
            }
            if (matched == null || Integer.parseInt(id) > Integer.parseInt(matched.getID())) matched = server;
        }
        if (matched == null) return null;
        JsonObject receipt = new JsonObject();
        receipt.addProperty("state", true);
        receipt.addProperty("comment_id", matched.getID());
        if (hasServerPhotoId(matched.getPhoto())) receipt.addProperty("photo_id", matched.getPhoto());
        receipt.addProperty("verified", true);
        return receipt;
    }
}
