package ua.com.merchik.merchik.ServerExchange;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;
import java.util.Collections;
import java.util.Arrays;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import static org.junit.Assert.*;

public class ReclamationPhotoReceiptTest {
    private static TARCommentsDB acceptedComment() {
        TARCommentsDB c = new TARCommentsDB();
        c.commentId = 4008851;
        c.id = "4008851";
        c.photo_hash = "hash";
        c.photo = "0";
        return c;
    }

    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test public void conductNeedsConfirmedCurrentPairNotHashUploadOrPriorCommentAck() {
        VisitUploadBatch batch = new VisitUploadBatch();
        TARCommentsDB c = acceptedComment();
        c.confirmedPhotoId = ReclamationPhotoReceipt.confirmed(null, "0");
        batch.photoHttpReceipts.put("3044", "hash:hash");
        batch.observeReclamationPhoto(true, c);
        assertFalse(batch.allAcknowledged());
        c.photo = "60325242";
        assertFalse(readyAfterReload(batch, c, true));
        c.confirmedPhotoId = ReclamationPhotoReceipt.confirmed(c.id, c.photo);
        assertTrue(readyAfterReload(batch, c, true));
        c.photo = "60325243";
        assertFalse(readyAfterReload(batch, c, true));
    }

    private static boolean readyAfterReload(VisitUploadBatch batch, TARCommentsDB row, boolean required) {
        VisitUploadBatch reloaded = new Gson().fromJson(new Gson().toJson(batch), VisitUploadBatch.class);
        reloaded.observeReclamationPhoto(required, row);
        return reloaded.allAcknowledged(Collections.singleton("unrelated-photo-without-id"));
    }

    @Test public void positiveAckMustBeForRequestedCommentAndNotContradictPhoto() {
        VisitUploadBatch.Row send = new VisitUploadBatch.Row(VisitUploadBatch.Kind.TAR_COMMENT, "4008851",
                json("{comment_id:'4008851',photo_id:'60325242'}"));
        assertNull(VisitUploadBatch.accepted(send, json("{state:true,list:[{state:true,info:{comment_id:12}}]}")));
        assertNull(VisitUploadBatch.accepted(send, json("{state:true,list:[{state:true,info:{comment_id:4008851,photo_id:0}}]}")));
        assertNull(VisitUploadBatch.accepted(send, json("{state:true,list:[{state:true,photo_id:12,info:{comment_id:4008851}}]}")));
        assertNull(VisitUploadBatch.accepted(send, json("{state:false,list:[{state:true,info:{comment_id:4008851}}]}")));
        assertNotNull(VisitUploadBatch.accepted(send, json("{state:true,list:[{state:true,info:{comment_id:4008851}}]}")));
        assertNotNull(VisitUploadBatch.accepted(send, json("{state:true,list:[{state:true,info:{comment_id:4008851,photo_id:60325242}}]}")));
        assertNull(ReclamationPhotoReceipt.confirmed(null, "60325242"));
    }

    @Test public void unrelatedPhotosDontBlockButDownloadedCommentIsNotAnAckForMissingPhoto() {
        TARCommentsDB row = acceptedComment();
        assertTrue(readyAfterReload(new VisitUploadBatch(), row, false));
        row.commentId = null;
        assertFalse(readyAfterReload(new VisitUploadBatch(), row, true));
        assertEquals(Integer.valueOf(4008851), ReclamationPhotoReceipt.downloadedCommentId(row));
        row.startUpdate = true;
        assertNull(ReclamationPhotoReceipt.downloadedCommentId(row));
        assertFalse(readyAfterReload(new VisitUploadBatch(), row, true));
        row.startUpdate = false;
        row.setID("1796629115545");
        assertNull(ReclamationPhotoReceipt.downloadedCommentId(row));
    }

    @Test public void leavingScopeDropsOnlyTheConductOnlyUpdate() {
        VisitUploadBatch batch = new VisitUploadBatch();
        VisitUploadBatch.Row required = new VisitUploadBatch.Row(VisitUploadBatch.Kind.TAR_COMMENT, "1", json("{photo_id:10}"));
        required.reclamationBindingOnly = true;
        VisitUploadBatch.Row edit = new VisitUploadBatch.Row(VisitUploadBatch.Kind.TAR_COMMENT, "2", json("{photo_id:20}"));
        batch.merge(Arrays.asList(required, edit));
        assertTrue(batch.merge(Collections.emptyList()));
        assertFalse(batch.tracks(VisitUploadBatch.Kind.TAR_COMMENT, "1"));
        assertTrue(batch.tracks(VisitUploadBatch.Kind.TAR_COMMENT, "2"));
    }
}
