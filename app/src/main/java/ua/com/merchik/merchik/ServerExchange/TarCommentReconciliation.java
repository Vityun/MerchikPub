package ua.com.merchik.merchik.ServerExchange;

import static ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.string;
import static ua.com.merchik.merchik.Utils.PhotoEvidencePolicy.hasServerPhotoId;
import static ua.com.merchik.merchik.Utils.PhotoEvidencePolicy.isUsableHash;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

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
        String lookup(Row row);
        void remember(Map<Row, String> conflicts);
        List<TARCommentsDB> read(List<Row> updates);
        JsonObject write(List<Row> outgoing);
    }

    static Map<Row, JsonObject> sync(List<Row> rows, Gateway gateway) {
        Map<Row, JsonObject> receipts = new LinkedHashMap<>();
        List<Row> updates = new ArrayList<>();
        for (Row row : rows) if (validId(string(row.data, "comment_id"))) updates.add(row);

        // Catch pairs that are already on the server, including updates left by older clients.
        List<TARCommentsDB> existing = updates.isEmpty() ? null : gateway.read(updates);
        List<Row> outgoing = new ArrayList<>();
        for (Row row : rows) {
            if (!validId(string(row.data, "comment_id"))) {
                outgoing.add(row);
                continue;
            }
            if (existing == null) continue;
            String returned = candidate(row, gateway.lookup(row));
            JsonObject receipt = verify(row, returned, existing);
            if (receipt != null) receipts.put(row, receipt);
            // A missing or delayed list entry does not undo a successful add.
            else if (returned == null) outgoing.add(row);
        }
        if (outgoing.isEmpty()) return receipts;

        JsonObject body = gateway.write(outgoing);
        Map<Row, String> conflicts = new LinkedHashMap<>();
        for (int i = 0; i < outgoing.size(); i++) {
            Row row = outgoing.get(i);
            JsonObject item = result(row, body, i, outgoing.size());
            if (item == null) continue;
            String requested = string(row.data, "comment_id");
            if (direct(row, item)) receipts.put(row, item);
            else if (validId(requested) && !requested.equals(commentId(item))) conflicts.put(row, commentId(item));
        }
        if (!conflicts.isEmpty()) {
            gateway.remember(conflicts);
            List<TARCommentsDB> refreshed = gateway.read(new ArrayList<>(conflicts.keySet()));
            if (refreshed != null) {
                for (Map.Entry<Row, String> conflict : conflicts.entrySet()) {
                    JsonObject receipt = verify(conflict.getKey(), conflict.getValue(), refreshed);
                    if (receipt != null) receipts.put(conflict.getKey(), receipt);
                }
            }
        }
        return receipts;
    }

    // The legacy batch endpoint returns positional results, including a slot for each rejection.
    static JsonObject result(Row sent, JsonObject body, int index, int count) {
        if (body == null || !VisitUploadBatch.yes(body.get("state")) || VisitUploadBatch.error(body)
                || !body.has("list") || !body.get("list").isJsonArray()
                || body.getAsJsonArray("list").size() != count
                || !body.getAsJsonArray("list").get(index).isJsonObject()) return null;
        JsonObject item = body.getAsJsonArray("list").get(index).getAsJsonObject();
        String element = string(item, "element_id");
        if (!element.isEmpty() && !element.equals(sent.id)) return null;
        return VisitUploadBatch.yes(item.get("state")) && !VisitUploadBatch.error(item)
                && validId(commentId(item)) ? item : null;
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

    // Bind a pending lookup to one particular edit, even across process death and uploader changes.
    static String pending(Row sent, String returned) {
        JsonObject marker = new JsonObject();
        marker.addProperty("returned", returned);
        marker.addProperty("author", sent.authorId);
        marker.add("sent", sent.data);
        return marker.toString();
    }

    static String candidate(Row row, String saved) {
        if (saved == null) return null;
        JsonObject marker = JsonParser.parseString(saved).getAsJsonObject();
        return string(marker, "author").equals(row.authorId == null ? "" : row.authorId) && row.data.equals(marker.get("sent"))
                ? string(marker, "returned") : null;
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
