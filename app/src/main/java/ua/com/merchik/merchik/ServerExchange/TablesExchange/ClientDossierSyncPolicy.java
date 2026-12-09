package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import ua.com.merchik.merchik.data.Database.Room.ClientDossierSDB;
import ua.com.merchik.merchik.data.Database.Room.SynchronizationCursorSDB;

public final class ClientDossierSyncPolicy {
    private static final Gson GSON = new Gson();
    private static final Pattern ID = Pattern.compile("0*[1-9][0-9]*");
    private static final ZoneId KYIV = ZoneId.of("Europe/Kiev");

    private ClientDossierSyncPolicy() {}

    public static List<ClientDossierSDB> rows(JsonObject body) {
        if (body == null || !flag(body.get("state"), true) || !optionalFlag(body.get("auth"), true)
                || !optionalFlag(body.get("need_auth"), false) || !noError(body.get("error"))
                || !body.has("list") || !body.get("list").isJsonArray()) {
            throw new IllegalArgumentException("Invalid client_dosie response");
        }
        List<ClientDossierSDB> rows = new ArrayList<>(body.getAsJsonArray("list").size());
        Set<String> ids = new HashSet<>();
        for (JsonElement element : body.getAsJsonArray("list")) {
            if (!element.isJsonObject()) throw new IllegalArgumentException("Invalid client_dosie row");
            ClientDossierSDB row = GSON.fromJson(element, ClientDossierSDB.class);
            if (row.id == null || !ID.matcher(row.id).matches() || !ids.add(row.id)) {
                throw new IllegalArgumentException("Invalid/duplicate client_dosie ID");
            }
            rows.add(row);
        }
        return rows;
    }

    private static boolean optionalFlag(JsonElement value, boolean expected) {
        return value == null || value.isJsonNull() || flag(value, expected);
    }

    private static boolean flag(JsonElement value, boolean expected) {
        if (value == null || !value.isJsonPrimitive()) return false;
        String s = value.getAsString();
        return Boolean.toString(expected).equalsIgnoreCase(s) || (expected ? "1" : "0").equals(s);
    }

    private static boolean noError(JsonElement value) {
        return value == null || value.isJsonNull() || flag(value, false)
                || (value.isJsonPrimitive() && value.getAsString().trim().isEmpty());
    }

    static long from(SynchronizationCursorSDB previous, boolean ready) {
        return !ready || previous == null ? 0 : Math.max(0, previous.vpi - FilteredSyncPolicy.OVERLAP_SECONDS);
    }

    static SynchronizationCursorSDB checkpoint(String scope, SynchronizationCursorSDB previous,
                                                List<ClientDossierSDB> rows) {
        if (rows.isEmpty()) return null;
        long latest = 0;
        for (ClientDossierSDB row : rows) {
            latest = Math.max(latest, changeSeconds(row.dtChange));
        }
        // Unversioned historical rows can be saved, but must not create the first checkpoint.
        if (latest == 0 && previous == null) return null;
        SynchronizationCursorSDB cursor = new SynchronizationCursorSDB();
        cursor.resource = ReferenceSyncPolicy.Table.CLIENT_DOSSIER.resource();
        cursor.scope = scope;
        cursor.vpi = Math.max(latest, previous == null ? 0 : previous.vpi);
        return cursor;
    }

    private static long changeSeconds(String raw) {
        if (raw == null) return 0;
        String value = raw.trim();
        if (value.isEmpty() || "0000-00-00 00:00:00".equals(value)) return 0;
        long seconds = value.indexOf(':') >= 0
                ? LocalDateTime.parse(value.replace(' ', 'T')).atZone(KYIV).toEpochSecond()
                : Long.parseLong(value);
        if (seconds < 0) throw new IllegalArgumentException("Invalid client_dosie dt_change");
        return seconds;
    }
}
