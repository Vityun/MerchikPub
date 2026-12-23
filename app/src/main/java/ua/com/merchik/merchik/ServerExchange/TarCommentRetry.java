package ua.com.merchik.merchik.ServerExchange;

import static ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.string;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Locale;

import ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.Row;

/** Stored per account and local comment ID in tar_comment_verification. */
final class TarCommentRetry {
    private static final int MAX_DELAY_SECONDS = 15 * 60;
    private static final String LENGTH_ERROR = "Перевірте довжину коментаря.";
    final String reason;
    final String returned;
    final int delaySeconds;
    private final long checkAt;

    private TarCommentRetry(String returned, int delaySeconds, long checkAt) {
        this.returned = returned;
        this.delaySeconds = delaySeconds;
        this.checkAt = checkAt;
        this.reason = null;
    }

    private TarCommentRetry(String reason) {
        this.returned = null;
        this.delaySeconds = 0;
        this.checkAt = 0;
        this.reason = reason.isEmpty() ? LENGTH_ERROR : reason;
    }

    static TarCommentRetry rejected(JsonObject result) {
        String error = string(result, "error").trim();
        switch (error.toLowerCase(Locale.ROOT)) {
            case "comment_too_short": return new TarCommentRetry("Коментар закороткий.");
            case "comment_too_long": return new TarCommentRetry("Коментар задовгий.");
            case "empty_comment":
            case "comment_required": return new TarCommentRetry("Введіть текст коментаря.");
            case "invalid_comment_length": return new TarCommentRetry(LENGTH_ERROR);
            default:
                String plain = error.replaceAll("\\s+", " ");
                return new TarCommentRetry(plain.length() > 300 ? LENGTH_ERROR : plain);
        }
    }

    static TarCommentRetry verify(String returned) {
        return new TarCommentRetry(returned, 0, 0);
    }

    boolean due(long now) {
        // Don't stall indefinitely if the device clock was set back.
        return returned != null && (now >= checkAt || checkAt - now > MAX_DELAY_SECONDS);
    }

    TarCommentRetry afterMiss(long now) {
        int delay = delaySeconds == 0 ? 30 : Math.min(delaySeconds * 2, MAX_DELAY_SECONDS);
        return new TarCommentRetry(returned, delay, now + delay);
    }

    String encode(Row row) {
        JsonObject marker = new JsonObject();
        marker.addProperty("author", row.authorId);
        if (returned == null) {
            // A photo acquiring its server ID does not fix a rejected text.
            marker.addProperty("parent", string(row.data, "id"));
            marker.addProperty("rejectedText", string(row.data, "comment"));
            marker.addProperty("reason", reason);
        } else {
            marker.addProperty("returned", returned);
            marker.add("sent", row.data);
            marker.addProperty("delaySeconds", delaySeconds);
            marker.addProperty("checkAt", checkAt);
        }
        return marker.toString();
    }

    static TarCommentRetry load(Row row, String saved) {
        if (saved == null) return null;
        JsonObject marker = JsonParser.parseString(saved).getAsJsonObject();
        if (!string(marker, "author").equals(row.authorId == null ? "" : row.authorId)) return null;
        if (marker.has("rejectedText")) {
            return string(marker, "parent").equals(string(row.data, "id"))
                    && string(marker, "rejectedText").equals(string(row.data, "comment"))
                    ? new TarCommentRetry(string(marker, "reason")) : null;
        }
        if (!marker.has("sent") || !marker.get("sent").isJsonObject()) return null;
        if (!TarCommentReconciliation.sameReply(marker.getAsJsonObject("sent"), row.data)) return null;
        // Older verification markers have no timer. Check immediately, without another write.
        return new TarCommentRetry(string(marker, "returned"),
                marker.has("delaySeconds") ? marker.get("delaySeconds").getAsInt() : 0,
                marker.has("checkAt") ? marker.get("checkAt").getAsLong() : 0);
    }

    static boolean rejectsText(JsonObject result) {
        String state = string(result, "state");
        if (!"false".equalsIgnoreCase(state) && !"0".equals(state)) return false;
        String error = string(result, "error").trim().toLowerCase(Locale.ROOT);
        // A generic state=false (including session or server errors) must remain retryable.
        return error.startsWith("довжина коментаря повинна бути") || error.startsWith("довжина коментаря має бути")
                || error.startsWith("длина комментария должна быть") || error.equals("invalid_comment_length")
                || error.equals("comment_too_short") || error.equals("comment_too_long")
                || error.equals("comment_required") || error.equals("empty_comment");
    }
}
