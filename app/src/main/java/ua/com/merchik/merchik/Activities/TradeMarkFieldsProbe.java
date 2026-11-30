package ua.com.merchik.merchik.Activities;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

final class TradeMarkFieldsProbe {
    private TradeMarkFieldsProbe() {}

    static String describe(String json) {
        JsonElement parsed = JsonParser.parseString(json);
        if (!parsed.isJsonObject()) throw new IllegalArgumentException("Invalid response");
        JsonObject root = parsed.getAsJsonObject();
        if (!flag(root.get("state")) || flag(root.get("need_auth")))
            throw new IllegalArgumentException("Server rejected request");
        JsonElement list = root.get("list");
        if (list == null || !list.isJsonArray()) throw new IllegalArgumentException("Missing list");
        JsonArray rows = list.getAsJsonArray();
        return "rows=" + rows.size() + "\n" + describeField(rows, "app") + "\n" + describeField(rows, "application");
    }

    private static boolean flag(JsonElement value) {
        return value != null && value.isJsonPrimitive() &&
                ("true".equalsIgnoreCase(value.getAsString()) || "1".equals(value.getAsString()));
    }

    private static String describeField(JsonArray rows, String key) {
        int missing = 0, nulls = 0, strings = 0, blank = 0, numbers = 0, bools = 0, objects = 0, arrays = 0;
        for (JsonElement row : rows) {
            if (!row.isJsonObject()) throw new IllegalArgumentException("Invalid list row");
            JsonElement value = row.getAsJsonObject().get(key);
            if (value == null) missing++;
            else if (value.isJsonNull()) nulls++;
            else if (value.isJsonArray()) arrays++;
            else if (value.isJsonObject()) objects++;
            else if (value.getAsJsonPrimitive().isBoolean()) bools++;
            else if (value.getAsJsonPrimitive().isNumber()) numbers++;
            else {
                strings++;
                if (value.getAsString().trim().isEmpty()) blank++;
            }
        }
        return key + ": missing=" + missing + ", null=" + nulls + ", string=" + strings + " (blank=" + blank
                + "), number=" + numbers + ", boolean=" + bools + ", object=" + objects + ", array=" + arrays;
    }
}
