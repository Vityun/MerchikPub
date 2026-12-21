package ua.com.merchik.merchik.Activities;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.time.LocalDate;
import java.util.function.Consumer;

final class PremiumOptionsProbe {
    private static final String[] FIELDS = {
            "dt", "doc_id", "code_dad2", "user_id", "option_id", "option_control_id",
            "proveden", "deleted", "is_signal", "amount", "amount_min", "amount_max",
            "sum_premiya", "sum_penalty", "price", "percent", "dt_change"
    };

    private PremiumOptionsProbe() {}

    static JsonObject request(LocalDate through) {
        JsonObject request = new JsonObject();
        request.addProperty("mod", "plan");
        request.addProperty("act", "options_list");
        request.addProperty("date_from", through.minusDays(6).toString());
        request.addProperty("date_to", through.toString());
        return request;
    }

    static int logRows(JsonObject reply, int user, Consumer<String> log) {
        JsonElement list = reply.get("list");
        if (CoordOnMapProbe.failed(reply) || list == null || !list.isJsonArray()) {
            throw new JsonParseException("Invalid plan/options_list response");
        }
        int count = 0;
        for (JsonElement item : list.getAsJsonArray()) {
            if (!item.isJsonObject()) continue;
            JsonObject row = item.getAsJsonObject();
            JsonElement id = row.get("option_id");
            if (id == null || !id.isJsonPrimitive() || !"135061".equals(id.getAsString())) continue;
            JsonElement owner = row.get("user_id");
            if (owner != null && (!owner.isJsonPrimitive() || !String.valueOf(user).equals(owner.getAsString()))) continue;

            // Keep wire types and missing fields distinct, without logging notes or session data.
            JsonObject fields = new JsonObject();
            for (String key : FIELDS) {
                JsonElement value = row.get(key);
                if (value != null && (value.isJsonPrimitive() || value.isJsonNull())) fields.add(key, value);
            }
            log.accept(fields.toString());
            count++;
        }
        return count;
    }
}
