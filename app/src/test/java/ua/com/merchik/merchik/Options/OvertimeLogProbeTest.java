package ua.com.merchik.merchik.Options;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;

import static org.junit.Assert.*;

public class OvertimeLogProbeTest {
    private static final long DAD2 = 1041226031282061812L;

    private WpDataDB visit(long dad2, int user, long start, long end) {
        WpDataDB visit = new WpDataDB() {
            @Override public String getDuration_plan() { return "30"; }
        };
        visit.setUser_id(user);
        visit.setCode_dad2(dad2);
        visit.setAddr_id(54);
        visit.setClient_id("42");
        visit.setVisit_start_dt(start);
        visit.setVisit_end_dt(end);
        return visit;
    }

    @Test public void usesLatestOwnOvertimeVisitAndRealCalculation() {
        LogDB event = OvertimeLogProbe.testEvent(Arrays.asList(
                visit(1, 42, 100, 3000), visit(DAD2, 42, 1000, 4000),
                visit(2, 42, 4500, 5000), visit(3, 43, 2000, 6000),
                visit(4, 42, 7000, 0)), 42, 8000, "session");
        assertEquals("ТЕСТ: ПЕРЕШЕЛ к оформлению переработки. План: 30 мин. Факт: 50 мин. Переработка сверх плана: 20 мин.",
                event.getComments());
        assertEquals(String.valueOf(DAD2), event.getCode_dad2());
        assertEquals(Long.valueOf(DAD2), event.getObj_id());
        assertEquals("1", event.getObj_id2());
        assertEquals(Integer.valueOf(1378), event.getTp());
        assertEquals(Long.valueOf(8000), event.getDt_action());
        assertNull(event.getDt());
    }

    @Test public void noOtherUserOrUnfinishedVisitCanBeUsed() {
        assertNull(OvertimeLogProbe.testEvent(Arrays.asList(
                visit(1, 42, 100, 0), visit(2, 43, 100, 4000)), 42, 8000, "session"));
    }

    @Test public void missingCodeInServerRowIsNotFilledWithLocalValue() {
        LogDB sent = OvertimeLogProbe.testEvent(Collections.singletonList(visit(DAD2, 42, 1000, 2500)),
                42, 8000, "session");
        JsonObject body = new JsonObject();
        body.addProperty("state", true);
        JsonArray list = new JsonArray();
        body.add("list", list);
        JsonObject row = new JsonObject();
        row.addProperty("ID", "93238129");
        row.addProperty("tp", "1378");
        row.addProperty("obj_id", String.valueOf(DAD2));
        row.addProperty("comments", sent.getComments());
        row.addProperty("dt_action", 7999);
        list.add(row);
        assertFalse(OvertimeLogProbe.verify(body, sent).contains("93238129"));
        row.addProperty("dt_action", 8000);
        String result = OvertimeLogProbe.verify(body, sent);
        assertTrue(result.contains("ID=93238129"));
        assertTrue(result.contains("code_dad2=null"));
        assertTrue(result.contains("comments_match=true"));
        row.addProperty("code_dad2", DAD2);
        assertTrue(OvertimeLogProbe.verify(body, sent).contains("code_dad2=" + DAD2));
    }
}
