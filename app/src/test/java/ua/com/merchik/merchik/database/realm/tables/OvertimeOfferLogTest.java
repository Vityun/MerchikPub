package ua.com.merchik.merchik.database.realm.tables;

import org.junit.Test;

import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.UploadToServ.LogUploadToServ;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class OvertimeOfferLogTest {
    private static final long DAD2 = 1041226031282061812L;
    private static final String DECLINED = "ВІДМОВИВСЯ! ";
    private static final String CALCULATION = "План: 78 мин. Факт: 193 мин.";

    @Test public void changedChoiceUpdatesOnePendingEventBeforeTheAchievementIsSaved() {
        LogDB original = event("ОТКАЗАЛСЯ от оформлению переработки. " + CALCULATION, null);
        original.setObj_id2("0");
        original.setCode_dad2(null);
        LogDB later = event("ПЕРЕШЕЛ к оформлению переработки. " + CALCULATION, null);
        later.setId(null);
        later.setDt_action(2500L);
        later.setObj_id2("1");
        LogRealm.updateOvertimeChoice(original, later);

        assertEquals(Integer.valueOf(54), original.getId());
        assertEquals(Long.valueOf(2500L), original.getDt_action());
        assertEquals(String.valueOf(DAD2), original.getCode_dad2());
        assertEquals(later.getComments(), original.getComments());
        assertEquals("1", original.getObj_id2());
        assertFalse(LogRealm.clearRefusalComment(original));
        assertNull(original.getDt());
    }

    @Test public void changedChoiceDoesNotResendAnAcknowledgedEvent() {
        LogDB original = event(DECLINED + CALCULATION, 2100L);
        LogDB choice = event("ПЕРЕШЕЛ к оформлению переработки. " + CALCULATION, null);
        choice.setObj_id2("1");
        LogRealm.updateOvertimeChoice(original, choice);
        assertEquals(Integer.valueOf(54), original.getId());
        assertEquals(Long.valueOf(2100L), original.getDt());
        assertEquals("1", original.getObj_id2());
    }

    @Test public void clearsOnlyThePrefixAndKeepsTheExistingRowIdentity() {
        LogDB row = event(DECLINED + CALCULATION, 2100L);
        row.setAdditional_data("{\"test\":1}");

        assertTrue(LogRealm.clearRefusalComment(row));
        assertEquals(CALCULATION, row.getComments());
        assertEquals(Integer.valueOf(54), row.getId());
        assertEquals(Integer.valueOf(1378), row.getTp());
        assertEquals(Long.valueOf(DAD2), row.getObj_id());
        assertEquals(String.valueOf(DAD2), row.getCode_dad2());
        assertEquals(Long.valueOf(2000), row.getDt_action());
        assertEquals("{\"test\":1}", row.getAdditional_data());
        assertFalse(LogRealm.clearRefusalComment(row));
    }

    @Test public void pendingRowUsesTheUpdatedCommentWithItsOriginalElementId() {
        LogDB row = event(DECLINED + CALCULATION, null);
        assertTrue(LogRealm.clearRefusalComment(row));

        LogUploadToServ upload = LogUploadToServ.forExchange(row, 2200);
        assertEquals("54", upload.getElement_id());
        assertEquals(CALCULATION, upload.getComments());
    }

    @Test public void ignoresMissingRowsAndDoesNotStripTextFromTheMiddle() {
        assertFalse(LogRealm.clearRefusalComment(null));
        assertFalse(LogRealm.clearRefusalComment(event(null, null)));
        LogDB row = event(CALCULATION + " " + DECLINED, null);
        assertFalse(LogRealm.clearRefusalComment(row));
        assertEquals(CALCULATION + " " + DECLINED, row.getComments());
    }

    private static LogDB event(String comment, Long uploadedAt) {
        LogDB row = new LogDB(54, 2000L, comment, 1378, "42", 17, DAD2, 40, uploadedAt, null, null);
        row.setCode_dad2(String.valueOf(DAD2));
        return row;
    }
}
