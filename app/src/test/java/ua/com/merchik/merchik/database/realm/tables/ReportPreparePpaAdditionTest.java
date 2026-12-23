package ua.com.merchik.merchik.database.realm.tables;

import com.google.gson.JsonObject;

import org.junit.Test;

import ua.com.merchik.merchik.ServerExchange.ReportPrepareUploadPolicy;
import ua.com.merchik.merchik.Utils.FaceValue;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.data.UploadToServ.ReportPrepareServ;

import static org.junit.Assert.*;

public class ReportPreparePpaAdditionTest {
    private static ReportPrepareDB added() {
        ReportPrepareDB row = new ReportPrepareDB();
        row.setID(42L);
        row.setCodeDad2("123");
        row.setTovarId("789");
        row.setFace("");
        row.setErrorId("0");
        row.pendingPpaAddition = true;
        return row;
    }

    private static void enter(ReportPrepareDB row, String value) {
        enter(row, value, true);
    }

    private static void enter(ReportPrepareDB row, String value, boolean addToPpa) {
        String before = row.getFace();
        row.setFace(FaceValue.input(value));
        ReportPrepareRealm.finishFaceEdit(row, before, addToPpa);
    }

    @Test public void firstPositiveFaceAndErrorAreInOneUpload() {
        ReportPrepareDB row = added();
        row.setNotes("original note");
        assertEquals(0, row.getUploadStatus());
        assertTrue(ReportPrepareRealm.needsPpaConfirmation(row, FaceValue.input("2,5")));
        enter(row, "2,5");

        assertEquals(1, row.getUploadStatus());
        assertFalse(row.pendingPpaAddition);
        JsonObject body = ReportPrepareUploadPolicy.snapshot(ReportPrepareRealm.uploadSnapshot(row)).getAsJsonObject();
        assertEquals("42", body.get("element_id").getAsString());
        assertEquals("123", body.get("code_dad2").getAsString());
        assertEquals("789", body.get("tovar_id").getAsString());
        assertEquals("3", body.get("face").getAsString());
        assertEquals("11", body.get("error_id").getAsString());
        assertEquals("original note", body.get("notes").getAsString());
        assertFalse(body.has("pendingPpaAddition"));
    }

    @Test public void refusingUploadsOnlyFacesAndDoesNotAskAgain() {
        ReportPrepareDB row = added();
        assertTrue(ReportPrepareRealm.needsPpaConfirmation(row, "2"));
        enter(row, "2", false);

        assertEquals(1, row.getUploadStatus());
        assertFalse(row.pendingPpaAddition);
        JsonObject body = ReportPrepareUploadPolicy.snapshot(ReportPrepareRealm.uploadSnapshot(row)).getAsJsonObject();
        assertEquals("2", body.get("face").getAsString());
        assertEquals("0", body.get("error_id").getAsString());
        assertFalse(ReportPrepareRealm.needsPpaConfirmation(row, "3"));
        enter(row, "3");
        assertEquals("0", row.getErrorId());
    }

    @Test public void zeroDoesNotConsumeThePendingAddition() {
        ReportPrepareDB row = added();
        assertFalse(ReportPrepareRealm.needsPpaConfirmation(row, "0"));
        enter(row, "0");
        assertEquals("0", row.getErrorId());
        assertTrue(row.pendingPpaAddition);
        assertTrue(ReportPrepareRealm.needsPpaConfirmation(row, "1"));
        enter(row, "1");
        assertEquals("11", row.getErrorId());
    }

    @Test public void plannedProductWithBlankFaceDoesNotReceiveAnError() {
        ReportPrepareDB row = new ReportPrepareDB();
        row.setErrorId("0");
        row.setFace("");
        assertFalse(ReportPrepareRealm.needsPpaConfirmation(row, "1"));
        enter(row, "1");
        assertEquals("0", row.getErrorId());
        assertEquals(1, row.getUploadStatus());
    }

    @Test public void manualErrorAndCommentSurviveFaceEntry() {
        ReportPrepareDB row = added();
        row.setErrorId("7");
        row.setErrorComment("selected manually");
        assertFalse(ReportPrepareRealm.needsPpaConfirmation(row, "2"));
        enter(row, "2");
        assertEquals("7", row.getErrorId());
        assertEquals("selected manually", row.getErrorComment());
        assertFalse(row.pendingPpaAddition);
    }

    @Test public void laterEditsDoNotReinstateAnErrorRemovedByTheUser() {
        ReportPrepareDB row = added();
        enter(row, "1");
        assertEquals("11", row.getErrorId());
        row.setErrorId("0");
        enter(row, "2");
        assertEquals("0", row.getErrorId());
    }

    @Test public void quantityOnlyEditDoesNotConsumeTheAddition() {
        ReportPrepareDB row = added();
        row.setFace("1");
        row.setAmount(9);
        assertFalse(ReportPrepareRealm.needsPpaConfirmation(row, "1"));
        ReportPrepareRealm.finishFaceEdit(row, "1", false);
        assertTrue(row.pendingPpaAddition);
        assertEquals("0", row.getErrorId());
    }

    @Test public void earlierPriceUploadCannotAcknowledgeTheNewFaceAndError() {
        ReportPrepareDB row = added();
        row.setPrice("25");
        row.setUploadStatus(1);
        JsonObject old = ReportPrepareUploadPolicy.snapshot(ReportPrepareRealm.uploadSnapshot(row)).getAsJsonObject();
        enter(row, "2");
        ReportPrepareServ current = ReportPrepareRealm.uploadSnapshot(row);
        assertEquals("25", current.getPrice());
        assertFalse(ReportPrepareUploadPolicy.canAcknowledge(true, true, old, current));
        assertTrue(ReportPrepareUploadPolicy.canAcknowledge(true, true,
                ReportPrepareUploadPolicy.snapshot(current), current));
    }

    @Test public void autoUploadWaitsForTheCompleteFaceAndIncludesTheError() {
        ReportPrepareDB row = added();
        ReportPrepareUploadPolicy policy = new ReportPrepareUploadPolicy();
        enter(row, "1");
        policy.edited("42", 100);
        assertEquals(ReportPrepareUploadPolicy.QUIET_MS,
                policy.remaining(ReportPrepareRealm.uploadSnapshot(row), 100));
        enter(row, "12");
        policy.edited("42", 300);
        ReportPrepareServ current = ReportPrepareRealm.uploadSnapshot(row);
        assertEquals(ReportPrepareUploadPolicy.QUIET_MS, policy.remaining(current, 300));
        assertEquals(0, policy.remaining(current, 300 + ReportPrepareUploadPolicy.QUIET_MS));
        assertEquals("12", current.getFace());
        assertEquals("11", current.getError_id());
    }
}
