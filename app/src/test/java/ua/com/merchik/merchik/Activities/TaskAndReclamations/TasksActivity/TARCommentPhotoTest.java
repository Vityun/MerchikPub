package ua.com.merchik.merchik.Activities.TaskAndReclamations.TasksActivity;

import org.junit.Test;

import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

import static org.junit.Assert.*;

public class TARCommentPhotoTest {
    @Test public void savedReplyClearsDviForAnyTypeAndQueuesTheExplicitValue() {
        for (Integer initial : new Integer[]{null, 0, 1}) {
            StackPhotoDB selected = photo(18, null, initial);
            StackPhotoDB current = photo(18, null, initial);
            TARCommentsDB reply = new TARCommentsDB();
            TARCommentPhoto.attach(reply, selected, current);
            assertEquals("0", reply.getPhoto());
            assertEquals("image-hash", reply.photo_hash);
            assertEquals(Integer.valueOf(0), current.getDvi());
            assertTrue(current.isDviUpload());
            assertEquals(18, (int) current.getPhoto_type());
            assertEquals(initial, selected.getDvi());
        }
    }

    @Test public void journalPhotoUploadedWhileDialogWasOpenKeepsItsServerIdAndType() {
        StackPhotoDB selected = photo(31, null, 1);
        StackPhotoDB current = photo(31, "81726", 1);
        TARCommentsDB reply = new TARCommentsDB();
        TARCommentPhoto.attach(reply, selected, current);
        assertEquals("81726", reply.getPhoto());
        assertEquals(Integer.valueOf(0), current.getDvi());
        assertTrue(current.isDviUpload());
        assertEquals(31, (int) current.getPhoto_type());
    }

    @Test public void staleJournalSelectionCannotChangeAnotherUploadedPhoto() {
        StackPhotoDB selected = photo(31, "81726", 1);
        StackPhotoDB current = photo(31, "81727", 1);
        TARCommentsDB reply = new TARCommentsDB();
        reply.setPhoto("111");
        assertThrows(IllegalStateException.class, () -> TARCommentPhoto.attach(reply, selected, current));
        assertEquals("111", reply.getPhoto());
        assertEquals(Integer.valueOf(1), current.getDvi());
        assertFalse(current.isDviUpload());
    }

    @Test public void unlinkedPlaceholderIsNotMadeVisible() {
        StackPhotoDB photo = photo(18, "0", 1);
        photo.setPhoto_hash("0");
        TARCommentsDB reply = new TARCommentsDB();
        assertThrows(IllegalStateException.class, () -> TARCommentPhoto.attach(reply, photo, photo));
        assertEquals(Integer.valueOf(1), photo.getDvi());
        assertFalse(photo.isDviUpload());
    }

    @Test public void uploadedSelectionWithoutHashCannotCreateAnUnsendableDraft() {
        StackPhotoDB photo = photo(31, "81726", 1);
        photo.setPhoto_hash(null);
        TARCommentsDB reply = new TARCommentsDB();
        assertThrows(IllegalStateException.class, () -> TARCommentPhoto.attach(reply, photo, photo));
        assertNull(reply.photo);
        assertEquals(Integer.valueOf(1), photo.getDvi());
        assertFalse(photo.isDviUpload());
    }

    private static StackPhotoDB photo(int type, String serverId, Integer dvi) {
        StackPhotoDB photo = new StackPhotoDB();
        photo.setId(5);
        photo.setPhoto_hash("image-hash");
        photo.setPhoto_type(type);
        photo.setPhotoServerId(serverId);
        photo.setDvi(dvi);
        return photo;
    }
}
