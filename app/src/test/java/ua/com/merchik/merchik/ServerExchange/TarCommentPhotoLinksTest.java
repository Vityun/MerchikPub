package ua.com.merchik.merchik.ServerExchange;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import ua.com.merchik.merchik.data.TestJsonUpload.TARCommentDataListUpload;

import static org.junit.Assert.*;

public class TarCommentPhotoLinksTest {
    private static final String HASH = "317bb733b4c9003e06731acf990b462f";
    private static final int USER = 256916;

    private static TARCommentsDB draft() {
        TARCommentsDB row = new TARCommentsDB();
        row.setID("1796629115545");
        row.setRId("2694591");
        row.setWho(String.valueOf(USER));
        row.setComment("reply");
        row.setPhoto("0");
        row.photo_hash = HASH;
        return row;
    }

    private static void acknowledge(TARCommentsDB row) {
        row.setID("4008851");
        row.commentId = 4008851;
        row.startUpdate = false;
    }

    @Test public void lateIdUpdatesExistingCommentOnlyOnce() {
        TARCommentsDB row = draft();
        assertNull(TARCommentDataListUpload.from(row).comment_id);
        acknowledge(row);
        assertTrue(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 10));
        TARCommentDataListUpload update = TARCommentDataListUpload.from(row);
        assertEquals("2694591", update.id);
        assertEquals("4008851", update.comment_id);
        assertEquals("60325242", update.photo_id);
        assertEquals(HASH, update.photo_hash);
        assertEquals("reply", update.comment);
        assertTrue(row.startUpdate);
        assertEquals(Long.valueOf(10), row.dtUpdate);
        assertFalse(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 20));
        assertEquals(Long.valueOf(10), row.dtUpdate);
    }

    @Test public void ignoresUnqueuedDraftAndMismatchedServerIdentity() {
        TARCommentsDB row = draft();
        assertFalse(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 1));
        assertEquals("0", row.getPhoto());
        row.commentId = 4008851;
        assertFalse(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 2));
        acknowledge(row);
        assertTrue(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 3));
        assertEquals("4008851", TARCommentDataListUpload.from(row).comment_id);
    }

    @Test public void ignoresUnrelatedOrUnresolvedPhotosAndPreservesEdits() {
        TARCommentsDB row = draft();
        acknowledge(row);
        assertFalse(TarCommentPhotoLinks.attach(row, USER + 1, HASH, "60325242", 10));
        assertFalse(TarCommentPhotoLinks.attach(row, USER, HASH, null, 10));
        assertFalse(TarCommentPhotoLinks.attach(row, USER, HASH, "0", 10));
        row.photo_hash = "new-attachment";
        assertFalse(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 10));
        assertFalse(row.startUpdate);
        assertNull(row.dtUpdate);
        assertEquals("0", row.getPhoto());
    }

    @Test public void absentPhotoIdStillRequiresAttachmentHash() {
        TARCommentsDB row = draft();
        acknowledge(row);
        row.setPhoto(null);
        row.photo_hash = null;
        assertFalse(TarCommentPhotoLinks.attach(row, USER, null, "60325242", 1));
        row.photo_hash = HASH;
        assertTrue(TarCommentPhotoLinks.attach(row, USER, HASH, "60325242", 2));
    }

    @Test public void doesNotGuessBetweenDifferentPhotosOfSameUserWithSameHash() {
        StackPhotoDB first = new StackPhotoDB();
        first.setPhotoServerId("60325242");
        StackPhotoDB second = new StackPhotoDB();
        second.setPhotoServerId("60325243");
        assertEquals("60325242", TarCommentPhotoLinks.uniquePhotoId(Collections.singletonList(first)));
        assertNull(TarCommentPhotoLinks.uniquePhotoId(Arrays.asList(first, second)));
    }
}
