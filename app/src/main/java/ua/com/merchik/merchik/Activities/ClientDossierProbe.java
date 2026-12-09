package ua.com.merchik.merchik.Activities;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import ua.com.merchik.merchik.data.Database.Room.ClientDossierSDB;
import ua.com.merchik.merchik.ServerExchange.TablesExchange.ClientDossierSyncPolicy;

final class ClientDossierProbe {
    private static final String[] SAMPLE_FIELDS = {"ID", "client_id", "theme_id", "amount"};
    private static final Pattern NUMBER = Pattern.compile("[+-]?[0-9]{1,24}(?:[.,][0-9]{1,10})?");
    final boolean ok;
    final String summary;
    final String details;
    final List<ClientDossierSDB> rows;

    private ClientDossierProbe(List<ClientDossierSDB> rows, String summary, String details) {
        this.ok = rows != null;
        this.rows = ok ? rows : Collections.emptyList();
        this.summary = summary;
        this.details = details;
    }

    static JsonObject request() {
        JsonObject request = new JsonObject();
        request.addProperty("mod", "data_list");
        request.addProperty("act", "client_dosie");
        return request;
    }

    static ClientDossierProbe read(String json) {
        JsonElement root = JsonParser.parseString(json);
        String shape = CoordOnMapProbe.describe(root, Integer.MAX_VALUE);
        if (CoordOnMapProbe.failed(root) || Boolean.FALSE.equals(CoordOnMapProbe.flag(root, "auth"))) {
            return new ClientDossierProbe(null, "Сервер не підтвердив запит.", shape);
        }
        JsonElement list = root.getAsJsonObject().get("list");
        if (list == null || !list.isJsonArray()) {
            return new ClientDossierProbe(null, "У відповіді немає масиву list.", shape);
        }

        JsonArray rows = list.getAsJsonArray();
        List<ClientDossierSDB> parsed;
        try {
            parsed = ClientDossierSyncPolicy.rows(root.getAsJsonObject());
        } catch (RuntimeException e) {
            return new ClientDossierProbe(null, "Некоректна відповідь. Нічого не збережено.", shape);
        }
        int themeRows = 0, matching = 0, otherSamples = 0;
        StringBuilder details = new StringBuilder(shape);
        for (JsonElement element : rows) {
            JsonObject row = element.getAsJsonObject();
            String theme = numeric(row.get("theme_id"));
            if (theme != null) themeRows++;
            boolean photoTheme = "1298".equals(theme);
            if (photoTheme) matching++;
            // Only numeric schema examples; free text and credentials must not enter m_log.
            if (photoTheme ? matching <= 3 : otherSamples < 2) {
                if (!photoTheme) otherSamples++;
                JsonObject sample = new JsonObject();
                for (String field : SAMPLE_FIELDS) {
                    JsonElement value = row.get(field);
                    if (value != null && (value.isJsonNull() || numeric(value) != null)) sample.add(field, value);
                }
                details.append("\nsample=").append(sample);
            }
        }
        details.append("\nID: distinct=").append(parsed.size());
        String summary;
        if (rows.size() == 0) summary = "Список порожній (0 рядків).";
        else if (themeRows == 0) summary = "Рядків: " + rows.size() + ". Числового theme_id немає; тему 1298 не перевірено.";
        else summary = "Рядків: " + rows.size() + ". Тема 1298: " + matching
                    + " (перевірено " + themeRows + "/" + rows.size() + ").";
        return new ClientDossierProbe(parsed, summary, details.append('\n').append(summary).toString());
    }

    private static String numeric(JsonElement value) {
        if (value == null || !value.isJsonPrimitive()) return null;
        String s = value.getAsString();
        return NUMBER.matcher(s).matches() ? s : null;
    }
}
