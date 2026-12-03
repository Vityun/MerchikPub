package ua.com.merchik.merchik.retrofit;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import ua.com.merchik.merchik.Utils.RpFaceAudit;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.data.RealmModels.TovarDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.ReportPrepareServer;
import static org.junit.Assert.*;

public class RpDownloadFaceAuditTest {
    private final Gson gson = ReportPrepareCountJsonTest.gson();

    private ReportPrepareServer response(String... rows) {
        return gson.fromJson("{\"state\":true,\"list\":[" + String.join(",", rows) + "]}",
                ReportPrepareServer.class);
    }

    private String row(String product, String face) {
        return "{\"code_dad2\":\"1011226027729061816\",\"tovar_id\":\"" + product
                + "\",\"face\":" + face + ",\"ID\":3}";
    }

    @Test public void ordinaryValuesAndOtherCountFieldsDoNotTriggerLookups() {
        ReportPrepareServer body = response("{\"up\":10039,\"amount\":10040,\"faces_plan\":20000}",
                row("23", "999"), row("24", "null"), row("25", "\"998.8\""));
        assertTrue(body.getRawFaceCandidates().isEmpty());
        RpFaceAudit.downloaded(body, id -> { throw new AssertionError(); },
                (dad2, id) -> { throw new AssertionError(); }, line -> fail(line));
    }

    @Test public void comparesRawValueWithManufacturerLimitAndReadsPostMergeValue() {
        ReportPrepareServer body = response(row("a", "\"999,4\""), row("b", "9999"),
                row("c", "10039"), row("d", "\"9999.01\""));
        assertEquals("999", body.getList().get(0).getFace());
        assertEquals("9999", body.getList().get(3).getFace());
        // A targeted merge may replace the incoming face with a pending local edit.
        body.getList().get(2).setFace("2");
        TovarDB special = new TovarDB();
        special.setManufacturerId("5491");
        List<String> lookups = new ArrayList<>(), lines = new ArrayList<>();
        RpFaceAudit.downloaded(body, id -> "a".equals(id) ? null : special, (dad2, id) -> {
            assertEquals("1011226027729061816", dad2);
            lookups.add(id);
            if ("d".equals(id)) return Collections.emptyList();
            ReportPrepareDB stored = new ReportPrepareDB();
            stored.setID(12L);
            stored.setFace("a".equals(id) ? "999" : "2");
            return Collections.singletonList(stored);
        }, lines::add);
        assertEquals(Arrays.asList("a", "c", "d"), lookups);
        assertEquals(3, lines.size());
        assertTrue(lines.get(0).endsWith("server_face=999,4 limit=999 manufacturer_id=<unknown> rp_face=999 rp_id=12"));
        assertTrue(lines.get(1).contains("dad2=1011226027729061816 tovar_id=c element_id=3 server_face=10039 limit=9999 manufacturer_id=5491 rp_face=2"));
        assertTrue(lines.get(2).endsWith("server_face=9999.01 limit=9999 manufacturer_id=5491 rp_face=<missing>"));
    }

    @Test public void parseFailureAndDiagnosticFailureDoNotContaminateTheNextRowOrResponse() {
        assertThrows(RuntimeException.class, () -> response(row("a", "10039"), row("b", "false")));
        assertTrue(response(row("c", "3")).getRawFaceCandidates().isEmpty());
        ReportPrepareServer body = response(row("a", "10039"), row("b", "10040"));
        List<String> lines = new ArrayList<>();
        RpFaceAudit.downloaded(body, id -> {
            if ("a".equals(id)) throw new IllegalStateException("lookup failed");
            return null;
        }, (dad2, id) -> Collections.emptyList(), lines::add);
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).contains("tovar_id=b"));
        assertFalse(gson.toJson(body).contains("rawFaceCandidates"));
    }
}
