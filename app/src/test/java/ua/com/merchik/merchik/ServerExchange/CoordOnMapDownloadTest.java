package ua.com.merchik.merchik.ServerExchange;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.util.List;
import org.junit.Test;
import ua.com.merchik.merchik.ServerExchange.TablesExchange.ReferenceSyncPolicy;
import ua.com.merchik.merchik.ServerExchange.TablesExchange.ReferenceSyncPolicy.Table;
import ua.com.merchik.merchik.data.Database.Room.CoordOnMapSDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.CoordOnMapResponse;
import ua.com.merchik.merchik.retrofit.CleanStringAdapter;

import static org.junit.Assert.*;

public class CoordOnMapDownloadTest {
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(String.class, new CleanStringAdapter()).create();

    private static List<CoordOnMapSDB> readRows(String json) {
        return ReferenceSyncPolicy.coordOnMapRows(GSON.fromJson(json, CoordOnMapResponse.class));
    }

    @Test public void acceptsBooleanAndLegacyScalarFlagsWithAppStringAdapter() {
        for (String state : new String[]{"true", "\"true\"", "1", "\"1\""}) {
            for (String needAuth : new String[]{"false", "\"false\"", "0", "\"0\"", "null"}) {
                assertTrue(readRows("{\"state\":" + state + ",\"need_auth\":" + needAuth + ",\"list\":[]}").isEmpty());
            }
        }
    }

    @Test public void incrementalRequestKeepsUpperBoundOpen() {
        JsonObject request = ReferenceSyncPolicy.request(Table.COORD_ON_MAP, 1796367499L);
        assertEquals("1796367499", request.get("dt_change_from").toString());
        assertEquals("0", request.get("dt_change_to").toString());
        assertEquals(4, request.size());
    }

    @Test public void requestsFullListWithNumericZeroFilters() {
        JsonObject request = ReferenceSyncPolicy.request(Table.COORD_ON_MAP, 0);
        assertEquals("data_list", request.get("mod").getAsString());
        assertEquals("coord_on_map", request.get("act").getAsString());
        assertEquals("0", request.get("dt_change_from").toString());
        assertEquals("0", request.get("dt_change_to").toString());
    }

    @Test public void readsServerIdsNamesReferencesAndZeroTimestamps() {
        List<CoordOnMapSDB> rows = readRows(
                "{\"state\":true,\"list\":[{\"ID\":\"109\",\"nm\":\"Шулявка\",\"parent_id\":\"1\","
                        + "\"supervisor_id\":\"63651\",\"city_id\":\"2\",\"operator_id\":\"263360\","
                        + "\"author_id\":\"20376\",\"dt_update\":\"0\"},{\"ID\":513,\"nm\":\"Офис\"}]}");
        assertEquals(2, rows.size());
        CoordOnMapSDB row = rows.get(0);
        assertEquals(109L, row.id);
        assertEquals("Шулявка", row.nm);
        assertEquals(1L, row.parentId);
        assertEquals(63651L, row.supervisorId);
        assertEquals(2L, row.cityId);
        assertEquals(263360L, row.operatorId);
        assertEquals(20376L, row.authorId);
        assertEquals(0L, row.dtUpdate);
        assertEquals(513L, rows.get(1).id);
        assertEquals(0L, rows.get(1).supervisorId);
        assertEquals(0L, rows.get(1).operatorId);
    }

    @Test public void emptyListIsValidButInvalidBatchesAreNotImported() {
        assertTrue(readRows("{\"state\":true,\"list\":[]}").isEmpty());
        for (String invalid : new String[]{"{\"state\":false,\"list\":[]}", "{\"list\":[]}",
                "{\"state\":true,\"need_auth\":1,\"list\":[]}", "{\"state\":true,\"need_auth\":true,\"list\":[]}",
                "{\"state\":\"0\",\"list\":[]}", "{\"state\":null,\"list\":[]}", "{\"state\":{},\"list\":[]}", "{\"state\":true}",
                "{\"state\":true,\"error\":\"failed\",\"list\":[]}",
                "{\"state\":true,\"list\":[{\"ID\":42},{\"ID\":42}]}",
                "{\"state\":true,\"list\":[{\"ID\":109},{\"ID\":\"0\"}]}"}) {
            try {
                readRows(invalid);
                fail("Invalid response accepted: " + invalid);
            } catch (IllegalStateException expected) {
                // A malformed batch must never reach the DAO.
            }
        }
    }
}
