package ua.com.merchik.merchik.Activities;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.Test;

import ua.com.merchik.merchik.data.Database.Room.ClientDossierSDB;

import static org.junit.Assert.*;

public class ClientDossierProbeTest {
    @Test public void requestsOnlyClientDossierWithoutWatermark() {
        JsonObject request = ClientDossierProbe.request();
        assertEquals(2, request.size());
        assertEquals("data_list", request.get("mod").getAsString());
        assertEquals("client_dosie", request.get("act").getAsString());
    }

    @Test public void falseStateAndUnauthorizedAreNotEmptySuccess() {
        for (String json : new String[]{"{\"state\":false,\"list\":[]}",
                "{\"state\":1,\"auth\":\"0\",\"list\":[]}", "{\"state\":true,\"need_auth\":1,\"list\":[]}",
                "{\"state\":true,\"data\":[]}", "{\"list\":[]}", "{\"state\":true,\"list\":[null]}"}) {
            assertFalse(ClientDossierProbe.read(json).ok);
        }
        ClientDossierProbe empty = ClientDossierProbe.read("{\"state\":\"1\",\"list\":[]}");
        assertTrue(empty.ok);
        assertTrue(empty.details.contains("$.list: array[0]"));
    }

    @Test public void scansWholeListAndShowsOnlySelectedNumericValues() {
        JsonArray list = new JsonArray();
        for (int i = 0; i < 105; i++) {
            JsonObject row = new JsonObject();
            row.addProperty("ID", String.valueOf(i + 1));
            row.addProperty("theme_id", i == 104 ? "1298" : "1");
            row.addProperty("client_id", 8537);
            row.addProperty("notes", "PRIVATE_NOTE");
            row.addProperty("amount", i == 104 ? "2048.50" : "PRIVATE_TEXT");
            if (i == 104) row.addProperty("late_field", "PRIVATE_LATE");
            list.add(row);
        }
        JsonObject response = new JsonObject();
        response.addProperty("state", true);
        response.add("list", list);
        ClientDossierProbe result = ClientDossierProbe.read(response.toString());
        assertTrue(result.ok);
        assertTrue(result.summary.contains("1298: 1"));
        assertTrue(result.details.contains("\"amount\":\"2048.50\""));
        assertTrue(result.details.contains("distinct=105"));
        assertTrue(result.details.contains("$.list[].notes: string"));
        assertTrue(result.details.contains("$.list[].late_field: string"));
        assertFalse(result.details.contains("PRIVATE"));
    }

    @Test public void unknownThemeColumnIsReportedNotAssumedAbsent() {
        ClientDossierProbe result = ClientDossierProbe.read(
                "{\"state\":true,\"list\":[{\"ID\":\"2\",\"other_topic\":1298,\"client_id\":null}]}");
        assertTrue(result.ok);
        assertTrue(result.details.contains("$.list[].other_topic: number"));
        assertTrue(result.details.contains("не перевірено"));
    }

    @Test public void mapsWireKeysAndPreservesLeadingZeroesAndDecimalScale() {
        ClientDossierProbe result = ClientDossierProbe.read("{\"state\":true,\"list\":["
                + "{\"ID\":\"322068\",\"ID_1c\":\"0008\",\"nm\":\"name\",\"client_id\":\"03693\","
                + "\"client_id2\":\"0042\",\"addr_id\":\"19\",\"opinion_id\":\"11\",\"dt\":\"2026-12-09\","
                + "\"doc_num\":\"0001\",\"notes\":null,\"controller_id\":\"23\",\"theme_id\":\"1298\","
                + "\"amount\":\"3000.00\",\"duration\":\"0.00\",\"total\":\"8.20\",\"author_id\":\"17\","
                + "\"dt_change\":\"0\"},{\"ID\":\"357222\",\"client_id\":\"03693\",\"theme_id\":\"1298\"}]}");
        assertTrue(result.ok);
        assertEquals(2, result.rows.size());
        ClientDossierSDB row = result.rows.get(0);
        assertArrayEquals(new String[]{"322068","0008","name","03693","0042","19","11","2026-12-09","0001",
                        null,"23","1298","3000.00","0.00","8.20","17","0"},
                new String[]{row.id,row.id1c,row.nm,row.clientId,row.clientId2,row.addrId,row.opinionId,row.dt,
                        row.docNum,row.notes,row.controllerId,row.themeId,row.amount,row.duration,row.total,row.authorId,row.dtChange});
    }

    @Test public void invalidOrRepeatedIdDoesNotReturnAPartialBatch() {
        for (String last : new String[]{"{}", "{\"ID\":null}", "{\"ID\":\"\"}", "{\"ID\":1}", "{\"id\":2}"}) {
            ClientDossierProbe result = ClientDossierProbe.read("{\"state\":true,\"list\":[{\"ID\":\"1\"}," + last + "]}");
            assertFalse(result.ok);
            assertTrue(result.rows.isEmpty());
        }
    }
}
