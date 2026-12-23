package ua.com.merchik.merchik.ServerExchange;

import static org.junit.Assert.*;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ua.com.merchik.merchik.ServerExchange.VisitUploadBatch.Row;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

public class TarCommentReconciliationTest {
    private static final String RESPONSE = "{state:true,list:[{state:true,id:'4219893',"
            + "note:'Коментар доданий',info:{comment_id:'4219893',comment:''}}]}";
    private static final String SHORT = "{state:false,error:'Довжина коментаря повинна бути не менше 20 символів "
            + "(без урахування розділових знаків та пробілів).'}";

    private static TARCommentsDB comment(String id) {
        TARCommentsDB row = new TARCommentsDB();
        row.id = id;
        row.rId = "2698692";
        row.who = "252634";
        row.dt = "1797509657";
        row.comment = "Виконано завдання на вітрині";
        row.photo = "60440826";
        row.photo_hash = "5cfcee947b7ce884555d291002cd863d";
        return row;
    }

    private static TARCommentsDB update() {
        TARCommentsDB row = comment("4102957");
        row.commentId = 4102957;
        row.startUpdate = true;
        return row;
    }

    private static class Server implements TarCommentReconciliation.Gateway {
        List<TARCommentsDB> existing = Collections.emptyList();
        List<TARCommentsDB> refreshed = Collections.emptyList();
        Map<String, String> pending = new HashMap<>();
        List<Row> sent = new ArrayList<>();
        int reads;
        long now = 1_800_000_000L;
        String response = RESPONSE;

        @Override public long nowSeconds() { return now; }
        @Override public String lookup(Row row) { return pending.get(row.id); }
        @Override public void remember(Map<Row, TarCommentRetry> changes) {
            changes.forEach((row, retry) -> pending.put(row.id, retry.encode(row)));
        }
        @Override public List<TARCommentsDB> read(List<Row> updates) {
            reads++;
            if (!sent.isEmpty()) assertFalse("lookup must survive before re-reading", pending.isEmpty());
            return sent.isEmpty() ? existing : refreshed;
        }
        @Override public JsonObject write(List<Row> outgoing) {
            sent.addAll(outgoing);
            return response == null ? null : JsonParser.parseString(response).getAsJsonObject();
        }

        JsonObject sync(TARCommentsDB row) {
            Row request = VisitUploadRows.commentRow(row);
            return TarCommentReconciliation.sync(Collections.singletonList(request), this).get(request);
        }
    }

    @Test public void photoDraftWithServerIdCreatesAndConfirmsThePairInOneWrite() {
        TARCommentsDB draft = comment("1798038890951");
        draft.startUpdate = true;
        Server server = new Server();

        VisitUploadBatch batch = new VisitUploadBatch();
        List<Row> rows = new ArrayList<>();
        VisitUploadRows.addRequiredComment(batch, rows, draft, true);
        batch.merge(rows);
        assertFalse(batch.allAcknowledged());
        Gson gson = new Gson();
        batch = gson.fromJson(gson.toJson(batch), VisitUploadBatch.class);
        assertFalse(batch.allAcknowledged());
        assertNull(draft.confirmedPhotoId);
        rows.clear();
        VisitUploadRows.addRequiredComment(batch, rows, draft, true);
        batch.merge(rows);
        Row sent = batch.next().get(0);
        JsonObject ack = TarCommentReconciliation.sync(batch.next(), server).get(sent);
        assertEquals(1, server.sent.size());
        assertEquals(0, server.reads);
        JsonObject payload = VisitUploadBatch.request(server.sent).getAsJsonArray("data").get(0).getAsJsonObject();
        assertEquals(draft.rId, payload.get("id").getAsString());
        assertEquals("60440826", payload.get("photo_id").getAsString());
        assertEquals(draft.photo_hash, payload.get("photo_hash").getAsString());
        assertFalse(payload.has("comment_id"));
        assertTrue(batch.acknowledge(sent, ack));
        VisitUploadRows.applyCommentReceipt(sent, ack, draft, 125);
        sent.applied = true;
        assertFalse(draft.startUpdate);
        assertEquals("4219893", draft.id);
        assertEquals("60440826", draft.confirmedPhotoId);

        rows.clear();
        batch.pendingReclamationPhotos.clear();
        VisitUploadRows.addRequiredComment(batch, rows, draft, true);
        batch.reconcileRequiredComments(rows);
        batch.merge(rows);
        assertTrue(batch.next().isEmpty());
        assertTrue(batch.allAcknowledged());
    }

    @Test public void absentPhotoIdIsOmittedAndLateResolutionNeverRequeuesTheReply() {
        for (String missing : Arrays.asList(null, "", "0", "null", "-1")) {
            TARCommentsDB draft = comment("1798038890951");
            draft.photo = missing;
            draft.startUpdate = true;
            VisitUploadBatch batch = new VisitUploadBatch();
            List<Row> rows = new ArrayList<>();
            VisitUploadRows.addRequiredComment(batch, rows, draft, true);
            batch.merge(rows);
            Server server = new Server();
            Row sent = batch.next().get(0);
            JsonObject ack = TarCommentReconciliation.sync(batch.next(), server).get(sent);
            assertEquals(1, server.sent.size());
            assertFalse(sent.data.has("photo_id"));
            JsonObject request = VisitUploadBatch.request(server.sent);
            JsonObject data = request.getAsJsonArray("data").get(0).getAsJsonObject();
            assertFalse(data.has("photo_id"));
            assertEquals(draft.photo_hash, data.get("photo_hash").getAsString());
            VisitUploadRows.applyCommentReceipt(sent, ack, draft, 123);
            assertFalse(draft.startUpdate);
            assertTrue(ReclamationPhotoReceipt.confirmedByHash(draft));
            assertFalse(ReclamationPhotoReceipt.pending(draft));
            rows.clear();
            batch.pendingReclamationPhotos.clear();
            VisitUploadRows.addRequiredComment(batch, rows, draft, true);
            batch.reconcileRequiredComments(rows);
            assertTrue(batch.next().isEmpty());
            assertTrue(batch.allAcknowledged());
            assertFalse(TarCommentPhotoLinks.attach(draft, 252634, draft.photo_hash, "60440826", 124));
            assertEquals("60440826", draft.getPhoto());
            assertFalse(draft.startUpdate);
            assertFalse(ReclamationPhotoReceipt.pending(draft));
        }
    }

    @Test public void photoIdArrivingInFlightIsNotAnEditButNewTextAndNewHashAre() {
        for (String edit : Arrays.asList("none", "text", "photo")) {
            TARCommentsDB draft = comment("1798038890951");
            draft.photo = "0";
            draft.startUpdate = true;
            Server server = new Server();
            JsonObject ack = server.sync(draft);
            assertTrue(TarCommentPhotoLinks.attach(draft, 252634, draft.photo_hash, "60440826", 123));
            if (edit.equals("photo")) draft.photo_hash = "replacement";
            if (edit.equals("text")) draft.comment += "!";
            VisitUploadRows.applyCommentReceipt(server.sent.get(0), ack, draft, 124);
            assertEquals("4219893", draft.id);
            assertEquals("60440826", draft.photo);
            assertEquals(!edit.equals("none"), draft.startUpdate);
            assertEquals(!edit.equals("none"), ReclamationPhotoReceipt.pending(draft));
        }
    }

    @Test public void legacySnapshotOmitsZeroPhotoIdAndKeepsVerificationDeadline() {
        TARCommentsDB local = update();
        local.photo = "0";
        Row old = VisitUploadRows.commentRow(local);
        old.data.addProperty("photo_id", "0");
        JsonObject wire = VisitUploadBatch.request(Collections.singletonList(old));
        assertFalse(wire.getAsJsonArray("data").get(0).getAsJsonObject().has("photo_id"));
        Server server = new Server();
        server.pending.put(old.id, TarCommentRetry.verify("4219893").afterMiss(server.now).encode(old));
        assertNull(server.sync(local));
        assertEquals(0, server.reads);
        assertTrue(server.sent.isEmpty());
        assertEquals("0", old.data.get("photo_id").getAsString());
    }

    @Test public void optionalPhotoDoesNotHoldBackTextOrLegacyVerification() {
        TARCommentsDB draft = comment("1798038890951");
        draft.startUpdate = true;
        draft.photo = null;
        TARCommentsDB text = comment("1798038890952");
        text.photo = null;
        text.photo_hash = null;
        text.startUpdate = true;
        VisitUploadBatch batch = new VisitUploadBatch();
        List<Row> rows = new ArrayList<>();
        VisitUploadRows.addRequiredComment(batch, rows, draft, false);
        VisitUploadRows.addRequiredComment(batch, rows, text, false);
        batch.merge(rows);
        assertEquals(Collections.singletonList(rows.get(0)), batch.next());

        Server server = new Server();
        server.response = "{state:true,list:[{state:true,info:{comment_id:4219893}},{state:true,info:{comment_id:4219894}}]}";
        server.existing = Collections.singletonList(comment("4102957"));
        Row legacy = VisitUploadRows.commentRow(update());
        rows.add(legacy);
        Map<Row, JsonObject> receipts = TarCommentReconciliation.sync(rows, server);
        assertEquals(rows.subList(0, 2), server.sent);
        assertFalse(server.sent.get(1).data.has("photo_id"));
        assertFalse(server.sent.get(1).data.has("photo_hash"));
        assertEquals(3, receipts.size());
        assertEquals("4219893", TarCommentReconciliation.commentId(receipts.get(rows.get(0))));
        assertEquals("4219894", TarCommentReconciliation.commentId(receipts.get(rows.get(1))));
        assertEquals("4102957", TarCommentReconciliation.commentId(receipts.get(legacy)));
    }

    @Test public void incompletePhotoCannotBeSentButLegacyPairCanStillBeRecovered() {
        Server server = new Server();
        TARCommentsDB draft = comment("1798038890951");
        draft.photo_hash = null;
        assertNull(server.sync(draft));
        TARCommentsDB legacy = update();
        legacy.photo = "0";
        server.existing = Collections.singletonList(comment("4102957"));
        JsonObject verified = server.sync(legacy);
        VisitUploadRows.applyCommentReceipt(VisitUploadRows.commentRow(legacy), verified, legacy, 100);
        assertEquals("60440826", legacy.photo);
        assertFalse(ReclamationPhotoReceipt.pending(legacy));
        assertTrue(server.sent.isEmpty());
    }

    @Test public void conductCanVerifyAnOldIdOnlyAttachmentWithoutPostingIt() {
        TARCommentsDB legacy = update();
        legacy.startUpdate = false;
        legacy.photo_hash = null;
        VisitUploadBatch batch = new VisitUploadBatch();
        List<Row> rows = new ArrayList<>();
        VisitUploadRows.addRequiredComment(batch, rows, legacy, true);
        batch.merge(rows);
        Row row = batch.next().get(0);
        Server server = new Server();
        assertTrue(TarCommentReconciliation.sync(batch.next(), server).isEmpty());
        server.existing = Collections.singletonList(comment("4102957"));
        JsonObject verified = TarCommentReconciliation.sync(batch.next(), server).get(row);
        VisitUploadRows.applyCommentReceipt(row, verified, legacy, 123);
        assertFalse(ReclamationPhotoReceipt.pending(legacy));
        assertEquals(2, server.reads);
        assertTrue(server.sent.isEmpty());
    }

    @Test public void completingLegacyPhotoDoesNotResetVerificationOrHideRealEdits() {
        for (String missing : Arrays.asList("photo_id", "photo_hash")) {
            Server server = new Server();
            TARCommentsDB local = update();
            Row old = VisitUploadRows.commentRow(local);
            old.data.remove(missing);
            server.pending.put(old.id, TarCommentRetry.verify("4219893").afterMiss(server.now).encode(old));
            assertNull(server.sync(local));
            assertEquals(0, server.reads);
            assertTrue(server.sent.isEmpty());
            server.now += 30;
            TARCommentsDB confirmed = comment("4219893");
            confirmed.dt = "1797509659";
            server.existing = Collections.singletonList(confirmed);
            assertNotNull(server.sync(local));
            assertTrue(server.sent.isEmpty());
            local.comment += " новий текст";
            assertNull(TarCommentRetry.load(VisitUploadRows.commentRow(local), server.pending.get(old.id)));
        }
    }

    @Test public void lateCreateReceiptDoesNotConfirmAReplacedOrContradictedPhoto() {
        Server server = new Server();
        TARCommentsDB draft = comment("1798038890951");
        draft.startUpdate = true;
        server.response = "{state:true,list:[{state:true,info:{comment_id:4219893,photo_id:0}}]}";
        assertNull(server.sync(draft));
        assertTrue(draft.startUpdate);
        server.response = RESPONSE;
        Row original = VisitUploadRows.commentRow(draft);
        JsonObject accepted = server.sync(draft);
        draft.photo = "0";
        draft.photo_hash = "replacement";
        VisitUploadRows.applyCommentReceipt(original, accepted, draft, 123);
        assertEquals("4219893", draft.id);
        assertTrue(draft.startUpdate);
        assertNull(draft.confirmedPhotoId);
        assertTrue(ReclamationPhotoReceipt.pending(draft));
    }

    @Test public void changedIdRequiresListProofAndConfirmsPhotoWithoutSecondWrite() {
        Server server = new Server();
        TARCommentsDB row = update();
        server.refreshed = Collections.singletonList(comment("4219893"));
        JsonObject receipt = server.sync(row);
        assertEquals(2, server.reads);
        assertEquals(1, server.sent.size());
        VisitUploadRows.applyCommentReceipt(server.sent.get(0), receipt, row, 123);
        assertEquals("4219893", row.getID());
        assertEquals(Integer.valueOf(4219893), row.commentId);
        assertFalse(row.startUpdate);
        assertFalse(ReclamationPhotoReceipt.pending(row));
    }

    @Test public void failureThenRestartAndDelayedVisibilityOnlyRetryReads() {
        Server first = new Server();
        first.refreshed = null;
        assertNull(first.sync(update()));
        assertEquals(1, first.sent.size());
        Server retry = new Server();
        retry.pending.putAll(first.pending);
        retry.existing = null;
        assertNull(retry.sync(update()));
        retry.existing = Collections.emptyList();
        assertNull(retry.sync(update()));
        retry.existing = Collections.singletonList(comment("4219893"));
        retry.now += 30;
        assertEquals("4219893", TarCommentReconciliation.commentId(retry.sync(update())));
        assertEquals(3, retry.reads);
        assertTrue(retry.sent.isEmpty());
    }

    @Test public void wrongRecordCannotConfirmOrTriggerAnotherUpload() {
        Server server = new Server();
        TARCommentsDB local = update();
        local.reportId = "88";
        assertNull(server.sync(local));
        Server retry = new Server();
        retry.pending.putAll(server.pending);
        for (String field : Arrays.asList("id", "parent", "who", "text", "photo", "hash", "report")) {
            TARCommentsDB wrong = comment("4219893");
            wrong.reportId = "88";
            switch (field) {
                case "id": wrong.id = "4219894"; break;
                case "parent": wrong.rId = "2698693"; break;
                case "who": wrong.who = "123"; break;
                case "text": wrong.comment += " інше"; break;
                case "photo": wrong.photo = "0"; break;
                case "hash": wrong.photo_hash = "wrong"; break;
                case "report": wrong.reportId = "89"; break;
            }
            retry.existing = Collections.singletonList(wrong);
            retry.now += 900;
            assertNull(field, retry.sync(local));
        }
        assertEquals(7, retry.reads);
        assertTrue(retry.sent.isEmpty());
    }

    @Test public void rejectedDraftWaitsForTextEditEvenAfterRestartAndPhotoUpload() {
        Server first = new Server();
        first.response = "{state:true,list:[" + SHORT + "]}";
        TARCommentsDB row = comment("1797236458624");
        row.comment = " ".repeat(52);
        row.startUpdate = true;
        assertNull(first.sync(row));
        assertEquals(1, first.sent.size());
        Server retry = new Server();
        retry.pending.putAll(first.pending);
        row.photo = "60482834";
        retry.now += 86400;
        for (int i = 0; i < 633; i++) assertNull(retry.sync(row));
        assertTrue(row.startUpdate);
        assertEquals(0, retry.reads);
        assertTrue(retry.sent.isEmpty());
        row.comment = "Виконано завдання на вітрині";
        assertNotNull(retry.sync(row));
        assertEquals(1, retry.sent.size());
    }

    @Test public void onlyOwnerCanFixExactRejectedVersionAndLegacyMarkersRemainActionable() {
        TARCommentsDB local = update();
        Server server = new Server();
        server.response = SHORT;
        assertNull(server.sync(local));
        String saved = server.pending.get(local.id);
        String fixed = "Перевірила залишки товару, додала фото.";
        assertTrue(TarCommentIssues.reason(252634, local, saved).contains("20"));
        assertNull(TarCommentIssues.reason(123, local, saved));
        assertTrue(TarCommentIssues.canCorrect(252634, local, local.rId, local.comment, fixed, saved));
        assertFalse(TarCommentIssues.canCorrect(123, local, local.rId, local.comment, fixed, saved));
        assertFalse(TarCommentIssues.canCorrect(252634, local, "123", local.comment, fixed, saved));
        assertFalse(TarCommentIssues.canCorrect(252634, local, local.rId, "інше", fixed, saved));
        assertFalse(TarCommentIssues.canCorrect(252634, local, local.rId, local.comment, "замало", saved));
        assertFalse(TarCommentIssues.canCorrect(252634, local, local.rId, local.comment, local.comment + " ", saved));
        JsonObject legacy = JsonParser.parseString(saved).getAsJsonObject();
        legacy.remove("reason");
        assertNotNull(TarCommentIssues.reason(252634, local, legacy.toString()));
        local.comment = fixed;
        assertNull(TarCommentIssues.reason(252634, local, saved));
    }

    @Test public void correctionKeepsLivePhotoAndOnePendingVisitRowUntilConfirmed() {
        TARCommentsDB local = update();
        local.comment = "Коротко";
        local.photo_hash = "photo-hash";
        local.reportId = "991";
        VisitUploadBatch visit = new VisitUploadBatch();
        visit.merge(Collections.singletonList(VisitUploadRows.commentRow(local)));
        Server server = new Server();
        server.response = "{state:false,error:'comment_too_short'}";
        assertNull(server.sync(local));
        String saved = server.pending.get(local.id);
        assertEquals("Коментар закороткий.", TarCommentIssues.reason(252634, local, saved));
        local.photo = "67890123";
        String fixed = "Завдання виконано, додаю потрібну фотографію.";
        assertTrue(TarCommentIssues.canCorrect(252634, local, local.rId, local.comment, fixed, saved));
        TarCommentIssues.replaceText(local, fixed, 555);
        assertEquals("4102957", local.id);
        assertEquals("1797509657", local.dt);
        assertEquals(Long.valueOf(555), local.dtUpdate);
        assertTrue(local.startUpdate);
        assertEquals("67890123", local.photo);
        assertEquals("photo-hash", local.photo_hash);
        assertEquals("991", local.reportId);
        assertNull(TarCommentIssues.reason(252634, local, saved));
        Row corrected = VisitUploadRows.commentRow(local);
        assertTrue(visit.merge(Collections.singletonList(corrected)));
        assertEquals(1, visit.rows.size());
        assertFalse(visit.allAcknowledged());
        Server next = new Server();
        next.pending.putAll(server.pending);
        next.response = "{state:true,list:[{state:true,info:{comment_id:4102957,photo_id:67890123}}]}";
        JsonObject receipt = next.sync(local);
        assertNotNull(receipt);
        assertEquals(1, next.sent.size());
        assertEquals("4102957", next.sent.get(0).data.get("comment_id").getAsString());
        assertEquals(fixed, next.sent.get(0).data.get("comment").getAsString());
        assertTrue(visit.acknowledge(corrected, receipt));
        VisitUploadRows.applyCommentReceipt(corrected, receipt, local, 777);
        assertFalse(local.startUpdate);
        assertFalse(ReclamationPhotoReceipt.pending(local));
        corrected.applied = true;
        assertTrue(visit.allAcknowledged());
    }

    @Test public void correctionOnlyWakesTheMatchingVisitWithoutBypassingOtherRetries() {
        VisitUploadBatch visit = new VisitUploadBatch();
        Row row = VisitUploadRows.commentRow(update());
        visit.merge(Collections.singletonList(row));
        visit.retryAfter = 60000;
        assertFalse(visit.retryCorrectedComment("42"));
        assertEquals(60000, visit.retryAfter);
        assertTrue(visit.retryCorrectedComment(row.id));
        assertEquals(0, visit.retryAfter);
        assertFalse(visit.allAcknowledged());
        visit.retryAfter = 60000;
        visit.merge(Collections.singletonList(new Row(VisitUploadBatch.Kind.WP, "1", new JsonObject())));
        assertFalse(visit.retryCorrectedComment(row.id));
        assertEquals(60000, visit.retryAfter);
    }

    @Test public void transportFailureAndVerificationDoNotAllowEditing() {
        TARCommentsDB local = update();
        Server server = new Server();
        server.response = null;
        assertNull(server.sync(local));
        assertNull(TarCommentIssues.reason(252634, local, server.pending.get(local.id)));
        Server verification = new Server();
        assertNull(verification.sync(local));
        assertNotNull(verification.pending.get(local.id));
        assertNull(TarCommentIssues.reason(252634, local, verification.pending.get(local.id)));
    }

    @Test public void mixedBatchSkipsOnlyRejectedTextAndPreservesResponsePositions() {
        Server server = new Server();
        server.response = "{state:true,list:[" + SHORT + ",{state:true,info:{comment_id:4219894}}]}";
        Row invalid = VisitUploadRows.commentRow(update());
        Row valid = VisitUploadRows.commentRow(comment("1797509700123"));
        Map<Row, JsonObject> receipts = TarCommentReconciliation.sync(Arrays.asList(invalid, valid), server);
        assertEquals(Collections.singleton(valid), receipts.keySet());
        Server retry = new Server();
        retry.pending.putAll(server.pending);
        Row another = VisitUploadRows.commentRow(comment("1797509700456"));
        receipts = TarCommentReconciliation.sync(Arrays.asList(invalid, another), retry);
        assertEquals(Collections.singletonList(another), retry.sent);
        assertEquals(Collections.singleton(another), receipts.keySet());
        assertEquals(0, retry.reads);
    }

    @Test public void ambiguousValidationOrTransportErrorsAreNotPermanent() {
        for (String response : Arrays.asList(null, "{state:false,error:'unavailable'}",
                "{state:true,list:[{state:false,error:'server busy'}]}",
                "{state:true,list:[" + SHORT + "," + SHORT + "]}",
                "{state:false,error:'comment_too_short',element_id:999}",
                "{state:true,list:[{state:false,error:'comment_too_short',element_id:999}]}")) {
            Server server = new Server();
            server.response = response;
            TARCommentsDB draft = comment("1797509700123");
            assertNull(server.sync(draft));
            assertNull(server.sync(draft));
            assertEquals(2, server.sent.size());
            assertTrue(server.pending.isEmpty());
        }
        Server server = new Server();
        server.response = SHORT;
        Row one = VisitUploadRows.commentRow(comment("1797509700123"));
        Row two = VisitUploadRows.commentRow(comment("1797509700456"));
        TarCommentReconciliation.sync(Arrays.asList(one, two), server);
        assertTrue(server.pending.isEmpty());
        assertNull(server.sync(comment(one.id)));
        assertEquals(Collections.singleton(one.id), server.pending.keySet());
        server.response = "{state:false,error:'comment_too_short',list:[]}";
        assertNull(server.sync(comment(two.id)));
        assertEquals(2, server.pending.size());
    }

    @Test public void waitingForVerificationDoesNotDelayNewDraftOrOtherUpdates() {
        Server first = new Server();
        assertNull(first.sync(update()));
        Server retry = new Server();
        retry.pending.putAll(first.pending);
        retry.existing = Collections.singletonList(comment("4123456"));
        Row waiting = VisitUploadRows.commentRow(update());
        Row draft = VisitUploadRows.commentRow(comment("1797509700123"));
        Row ready = VisitUploadRows.commentRow(comment("4123456"));
        Map<Row, JsonObject> receipts = TarCommentReconciliation.sync(Arrays.asList(waiting, draft, ready), retry);
        assertEquals(2, receipts.size());
        assertFalse(receipts.containsKey(waiting));
        assertEquals(Collections.singletonList(draft), retry.sent);
        assertEquals(1, retry.reads);
    }

    @Test public void verificationBackoffPersistsCapsAndDoesNotAdvanceOnNetworkFailure() {
        Server server = new Server();
        assertNull(server.sync(update()));
        assertEquals(2, server.reads);
        assertEquals(1, server.sent.size());
        Server retry = new Server();
        retry.pending.putAll(server.pending);
        int reads = 0;
        for (int delay : new int[]{30, 60, 120, 240, 480, 900, 900}) {
            retry.now += delay - 1;
            assertNull(retry.sync(update()));
            assertEquals(reads, retry.reads);
            retry.now++;
            if (delay == 120) {
                retry.existing = null;
                assertNull(retry.sync(update()));
                assertEquals(++reads, retry.reads);
                retry.existing = Collections.emptyList();
            }
            assertNull(retry.sync(update()));
            assertEquals(++reads, retry.reads);
        }
        retry.now += 900;
        retry.existing = Collections.singletonList(comment("4219893"));
        assertNotNull(retry.sync(update()));
        assertTrue(retry.sent.isEmpty());
    }

    @Test public void legacyLookupIsImmediateAndEditedRowsDoNotWaitForPreviousTimer() {
        Server server = new Server();
        TARCommentsDB row = update();
        Row sent = VisitUploadRows.commentRow(row);
        JsonObject legacy = new JsonObject();
        legacy.addProperty("author", sent.authorId);
        legacy.addProperty("returned", "4219893");
        legacy.add("sent", sent.data);
        server.pending.put(row.id, legacy.toString());
        assertNull(server.sync(row));
        assertEquals(1, server.reads);
        assertTrue(server.sent.isEmpty());
        row.comment += " друга версія";
        assertNull(server.sync(row));
        assertEquals(1, server.sent.size());
    }

    @Test public void originalServerPairWinsAndNeedsNoPost() {
        Server server = new Server();
        server.existing = Collections.singletonList(comment("4102957"));
        assertEquals("4102957", TarCommentReconciliation.commentId(server.sync(update())));
        assertTrue(server.sent.isEmpty());
    }

    @Test public void olderClientLeftNoMarkerButExactPhotoReplyAlreadyExists() {
        Server server = new Server();
        TARCommentsDB later = comment("4266143");
        later.dt = "1797509658";
        server.existing = Arrays.asList(comment("4219893"), later, comment("4219897"));
        assertEquals("4219897", TarCommentReconciliation.commentId(server.sync(update())));
        assertTrue(server.sent.isEmpty());
        assertNull(TarCommentReconciliation.verify(VisitUploadRows.commentRow(update()),
                null, Collections.singletonList(later)));
    }

    @Test public void editedDownloadKeepsServerIdentityAndLocalDraftStillCreates() {
        TARCommentsDB imported = comment("4102957");
        imported.startUpdate = true;
        assertEquals(imported.id, VisitUploadBatch.string(VisitUploadRows.commentRow(imported).data, "comment_id"));
        TARCommentsDB draft = comment("1797509657555");
        draft.startUpdate = true;
        Row send = VisitUploadRows.commentRow(draft);
        assertFalse(send.data.has("comment_id"));
        Server server = new Server();
        JsonObject receipt = server.sync(draft);
        VisitUploadRows.applyCommentReceipt(send, receipt, draft, 1);
        assertEquals(0, server.reads);
        assertFalse(draft.startUpdate);
        assertFalse(ReclamationPhotoReceipt.pending(draft));
    }

    @Test public void exactServerHashCanResolvePhotoButAbsentHashCannot() {
        TARCommentsDB local = update();
        local.photo = "0";
        local.photo_hash = "hash";
        TARCommentsDB remote = comment("4102957");
        remote.photo_hash = null;
        Row sent = VisitUploadRows.commentRow(local);
        List<TARCommentsDB> downloaded = Collections.singletonList(remote);
        assertNull(TarCommentReconciliation.verify(sent, null, downloaded));
        remote.photo_hash = local.photo_hash;
        JsonObject receipt = TarCommentReconciliation.verify(sent, null, downloaded);
        VisitUploadRows.applyCommentReceipt(sent, receipt, local, 10);
        assertEquals("60440826", local.photo);
        assertFalse(ReclamationPhotoReceipt.pending(local));
    }

    @Test public void savedReceiptSurvivesResnapshotUntilItsApplication() {
        VisitUploadBatch batch = new VisitUploadBatch();
        Row old = VisitUploadRows.commentRow(update());
        old.reclamationBindingOnly = true;
        batch.merge(Collections.singletonList(old));
        assertTrue(batch.acknowledge(old, new JsonObject()));
        batch.reconcileRequiredComments(Collections.emptyList());
        batch.merge(Collections.emptyList());
        assertTrue(batch.tracks(VisitUploadBatch.Kind.TAR_COMMENT, old.id));
        assertFalse(batch.allAcknowledged());
        old.applied = true;
        batch.reconcileRequiredComments(Collections.emptyList());
        assertTrue(batch.allAcknowledged());
    }

    @Test public void editedPhotoInFlightIsStillPending() {
        Server server = new Server();
        server.refreshed = Collections.singletonList(comment("4219893"));
        TARCommentsDB row = update();
        JsonObject receipt = server.sync(row);
        row.photo = "70000000";
        VisitUploadRows.applyCommentReceipt(server.sent.get(0), receipt, row, 77);
        assertEquals("70000000", row.photo);
        assertTrue(row.startUpdate);
        assertTrue(ReclamationPhotoReceipt.pending(row));
        assertEquals(Long.valueOf(77), row.dtUpdate);
    }

    @Test public void rejectingAnUpdateOrMalformedBatchDoesNotAllocateNewId() {
        for (String response : Arrays.asList("{state:false,list:[{state:true,info:{comment_id:12}}]}",
                "{state:true,list:[{state:false,info:{comment_id:12}}]}",
                "{state:true,list:[{state:true,error:'failed',info:{comment_id:12}}]}",
                "{state:true,list:[{state:true,info:{comment_id:0}}]}",
                "{state:true,list:[{state:true,info:{comment_id:12}},{state:true,info:{comment_id:13}}]}")) {
            Server server = new Server();
            server.response = response;
            assertNull(server.sync(update()));
            assertTrue(server.pending.isEmpty());
        }
    }

    @Test public void mixedBatchPreservesPositionsAndDoesNotBlockIndependentCreates() {
        Server server = new Server();
        server.response = "{state:true,list:[{state:false,error:'short'},"
                + "{state:true,info:{comment_id:4219893}},{state:true,info:{comment_id:4219894}}]}";
        Row shortReply = VisitUploadRows.commentRow(comment("1797509633741"));
        Row update = VisitUploadRows.commentRow(update());
        Row create = VisitUploadRows.commentRow(comment("1797509700123"));
        List<Row> requests = Arrays.asList(shortReply, update, create);
        Map<Row, JsonObject> receipts = TarCommentReconciliation.sync(requests, server);
        assertEquals(1, receipts.size());
        assertEquals("4219894", TarCommentReconciliation.commentId(receipts.get(create)));
        assertTrue(server.pending.containsKey(update.id));
        Server retry = new Server();
        retry.pending.putAll(server.pending);
        retry.existing = null;
        TarCommentReconciliation.sync(Arrays.asList(update, create), retry);
        assertEquals(Collections.singletonList(create), retry.sent);
    }

    @Test public void twoSavedVisitsReleaseOldHistoryButKeepRequiredAnswerAndVote() {
        for (long dad2 : new long[]{1211226039573061837L, 1211226039573061848L}) {
            VisitUploadBatch saved = new VisitUploadBatch();
            saved.dad2 = dad2;
            List<Row> old = new ArrayList<>();
            for (int i = 0; i < 515; ++i) {
                Row row = VisitUploadRows.commentRow(comment(String.valueOf(4102957 + i)));
                row.reclamationBindingOnly = i % 2 == 0;
                old.add(row);
            }
            old.add(new Row(VisitUploadBatch.Kind.VOTE, "9", new JsonObject()));
            saved.merge(old);
            Gson gson = new Gson();
            VisitUploadBatch batch = gson.fromJson(gson.toJson(saved), VisitUploadBatch.class);
            TARCommentsDB current = update();
            List<Row> required = new ArrayList<>();
            VisitUploadRows.addRequiredComment(batch, required, current, true);
            batch.reconcileRequiredComments(required);
            batch.merge(required);
            assertEquals(Collections.singleton("4102957"), batch.pendingReclamationPhotos.keySet());
            assertEquals(2, batch.rows.size());
            assertTrue(batch.tracks(VisitUploadBatch.Kind.TAR_COMMENT, "4102957"));
            assertTrue(batch.tracks(VisitUploadBatch.Kind.VOTE, "9"));
            assertFalse(batch.allAcknowledged());
            Server server = new Server();
            server.refreshed = Collections.singletonList(comment("4219893"));
            VisitUploadRows.applyCommentReceipt(required.get(0), server.sync(current), current, 100);
            required.clear();
            batch.pendingReclamationPhotos.clear();
            VisitUploadRows.addRequiredComment(batch, required, current, true);
            batch.reconcileRequiredComments(required);
            batch.merge(required);
            assertTrue(batch.pendingReclamationPhotos.isEmpty());
            assertEquals(1, batch.rows.size());
            Row vote = batch.next().get(0);
            assertEquals(VisitUploadBatch.Kind.VOTE, vote.kind);
            assertTrue(batch.acknowledge(vote, new JsonObject()));
            vote.applied = true;
            assertTrue(batch.allAcknowledged());
        }
    }
}
