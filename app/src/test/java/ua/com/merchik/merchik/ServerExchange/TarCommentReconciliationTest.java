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

    private static TARCommentsDB comment(String id) {
        TARCommentsDB row = new TARCommentsDB();
        row.id = id;
        row.rId = "2698692";
        row.who = "252634";
        row.dt = "1797509657";
        row.comment = "Виконано завдання на вітрині";
        row.photo = "60440826";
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
        String response = RESPONSE;

        @Override public String lookup(Row row) { return pending.get(row.id); }
        @Override public void remember(Map<Row, String> conflicts) {
            conflicts.forEach((row, id) -> pending.put(row.id, TarCommentReconciliation.pending(row, id)));
        }
        @Override public List<TARCommentsDB> read(List<Row> updates) {
            reads++;
            if (!sent.isEmpty()) assertFalse("lookup must survive before re-reading", pending.isEmpty());
            return sent.isEmpty() ? existing : refreshed;
        }
        @Override public JsonObject write(List<Row> outgoing) {
            sent.addAll(outgoing);
            return JsonParser.parseString(response).getAsJsonObject();
        }

        JsonObject sync(TARCommentsDB row) {
            Row request = VisitUploadRows.commentRow(row);
            return TarCommentReconciliation.sync(Collections.singletonList(request), this).get(request);
        }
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
        assertEquals("4219893", TarCommentReconciliation.commentId(retry.sync(update())));
        assertEquals(3, retry.reads);
        assertTrue(retry.sent.isEmpty());
    }

    @Test public void wrongRecordCannotConfirmOrTriggerAnotherUpload() {
        Server server = new Server();
        TARCommentsDB local = update();
        local.photo_hash = "expected";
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
            assertNull(field, retry.sync(local));
        }
        assertTrue(retry.sent.isEmpty());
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
        assertTrue(ReclamationPhotoReceipt.pending(draft));
    }

    @Test public void exactServerHashCanResolvePhotoButAbsentHashCannot() {
        TARCommentsDB local = update();
        local.photo = "0";
        local.photo_hash = "hash";
        TARCommentsDB remote = comment("4102957");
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
