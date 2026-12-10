package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import com.google.gson.JsonObject;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import ua.com.merchik.merchik.ServerExchange.SyncResponsePolicy;
import ua.com.merchik.merchik.data.Database.Room.CoordOnMapSDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.CoordOnMapResponse;

public final class ReferenceSyncPolicy {
    public enum Table {
        STANDART("standart", "list", false),
        ARTICLES("data_list", "tovar_vendor_code_list", false),
        LESSONS("lesson", "list", false),
        QUESTIONS("quest_data", "list", false),
        LOCATIONS("location", "list", false),
        COORD_ON_MAP("data_list", "coord_on_map", false),
        CLIENT_DOSSIER("data_list", "client_dosie", false),
        VISIT_ADDRESSES("data_list", "addr_list", false),
        ADDITIONAL_MATERIAL_GROUPS("additional_materials", "group_list", false),
        SAMPLE_PHOTOS("images_view", "list_example", false);

        final String mod;
        final String act;
        final boolean noLimit;

        Table(String mod, String act, boolean noLimit) {
            this.mod = mod;
            this.act = act;
            this.noLimit = noLimit;
        }

        public String resource() { return mod + "/" + act; }
    }

    private ReferenceSyncPolicy() { }

    public static String scope(Table table, int userId) {
        // Reload existing addresses once; publishing geo_code need not change their timestamps.
        return FilteredSyncPolicy.accountScope(userId, table == Table.VISIT_ADDRESSES ? "all:geo_code" : "all");
    }

    public static JsonObject request(Table table, long fromSeconds) {
        JsonObject request = new JsonObject();
        request.addProperty("mod", table.mod);
        request.addProperty("act", table.act);
        if (table.noLimit) request.addProperty("nolimit", "1");
        if (table == Table.COORD_ON_MAP) {
            request.addProperty("dt_change_from", Math.max(0, fromSeconds));
            request.addProperty("dt_change_to", 0);
        } else {
            request.addProperty("dt_change_from", Long.toString(Math.max(0, fromSeconds)));
        }
        return request;
    }

    public static List<CoordOnMapSDB> coordOnMapRows(CoordOnMapResponse response) {
        return rows(response.successful(), response.error, response.list, row -> row.nm == null ? null : row.id);
    }

    public static <T> List<T> rows(Boolean state, String error, List<T> rows,
                                    Function<T, ? extends Number> id) {
        SyncResponsePolicy.requireList(state, error, rows);
        Set<Long> ids = new HashSet<>();
        for (T row : rows) {
            Number key = row == null ? null : id.apply(row);
            if (key == null || key.longValue() <= 0 || !ids.add(key.longValue())) {
                throw new IllegalStateException("Invalid/duplicate incremental row ID");
            }
        }
        return rows;
    }
}
