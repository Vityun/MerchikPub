package ua.com.merchik.merchik.Utils;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import static org.junit.Assert.*;

public class RpFaceAuditTest {
    @Test public void editUsesTheSavedRowAndExplicitOrigin() {
        ReportPrepareDB row = new ReportPrepareDB();
        row.setID(12L);
        row.setCodeDad2("1011226027729061816");
        row.setTovarId("43");
        row.setFace("10039");
        String prefix = "EDIT dad2=1011226027729061816 tovar_id=43 element_id=12 source=";
        for (RpFaceAudit.Source source : Arrays.asList(RpFaceAudit.Source.PLUS, RpFaceAudit.Source.MANUAL)) {
            assertEquals(prefix + (source == RpFaceAudit.Source.PLUS ? "+" : "manual")
                    + " old_face=10038 new_face=10039", RpFaceAudit.change(row, "10038", source, null));
        }
        assertEquals(prefix + "transfer old_face=\"\" new_face=10039 source_dad2=777",
                RpFaceAudit.change(row, "", RpFaceAudit.Source.TRANSFER, 777L));
        assertNull(RpFaceAudit.change(row, "10039", RpFaceAudit.Source.TRANSFER, 777L));
    }

    @Test public void sendReadsEachWireRowWithoutNormalizingOrChangingTheRequest() {
        JsonObject request = JsonParser.parseString("{\"data\":["
                + "{\"code_dad2\":\"1011226027729061816\",\"tovar_id\":\"43\",\"element_id\":12,\"face\":\"10039\"},"
                + "{\"face\":0},{\"face\":\"\"},{\"face\":null},{}]}").getAsJsonObject();
        JsonObject original = request.deepCopy();
        List<String> lines = new ArrayList<>();
        RpFaceAudit.sentRows(request, "visit", lines::add);
        assertEquals(5, lines.size());
        assertEquals("SEND dad2=1011226027729061816 tovar_id=43 element_id=12 face=10039 route=visit", lines.get(0));
        for (int i = 0; i < 4; i++) {
            assertTrue(lines.get(i + 1).endsWith(" face=" + Arrays.asList("0", "\"\"", "null", "<missing>").get(i) + " route=visit"));
        }
        assertEquals(original, request);
    }
}
