package ua.com.merchik.merchik.ServerExchange;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.realm.Realm;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

/** Either the photo ID or the comment acknowledgement can arrive first. */
public final class TarCommentPhotoLinks {
    private final int user = Globals.getCurrentUserId();
    private final Set<String> queued = new LinkedHashSet<>();

    public void photoResolved(Realm realm, StackPhotoDB photo) {
        String hash = photo.getPhoto_hash();
        if (user <= 0 || !Integer.valueOf(user).equals(photo.getUser_id())
                || !PhotoEvidencePolicy.isUsableHash(hash)
                || !PhotoEvidencePolicy.hasServerPhotoId(photo.getPhotoServerId())) return;
        List<TARCommentsDB> comments = realm.where(TARCommentsDB.class)
                .equalTo("who", String.valueOf(user)).equalTo("photo_hash", hash)
                .greaterThan("commentId", 0).beginGroup().isNull("photo").or()
                .equalTo("photo", "").or().equalTo("photo", "0").endGroup().findAll();
        if (comments.isEmpty()) return;
        String id = resolvedId(realm, hash);
        for (TARCommentsDB comment : new ArrayList<>(comments)) link(comment, hash, id);
    }

    void commentAccepted(Realm realm, TARCommentsDB comment) {
        if (awaitingId(comment, user)) link(comment, comment.photo_hash, resolvedId(realm, comment.photo_hash));
    }

    void restoreRequiredBinding(Realm realm, TARCommentsDB comment) {
        Integer serverComment = ReclamationPhotoReceipt.downloadedCommentId(comment);
        if (serverComment != null) realm.executeTransaction(tx -> {
            comment.commentId = serverComment;
            // list_comment already supplied this exact pair. Never infer a receipt from a local hash.
            comment.confirmedPhotoId = ReclamationPhotoReceipt.confirmed(comment.getID(), comment.getPhoto());
        });
        if (awaitingId(comment, user) && PhotoEvidencePolicy.hasServerPhotoId(resolvedId(realm, comment.photo_hash))) {
            realm.executeTransaction(tx -> commentAccepted(tx, comment));
        }
    }

    private String resolvedId(Realm realm, String hash) {
        List<StackPhotoDB> matches = realm.where(StackPhotoDB.class)
                .equalTo("photo_hash", hash).equalTo("user_id", user).findAll();
        return uniquePhotoId(matches);
    }

    static String uniquePhotoId(List<StackPhotoDB> matches) {
        return matches.size() == 1 ? matches.get(0).getPhotoServerId() : null;
    }

    private void link(TARCommentsDB comment, String hash, String photoId) {
        if (attach(comment, user, hash, photoId, System.currentTimeMillis() / 1000)) queued.add(comment.getID());
    }

    private static boolean awaitingId(TARCommentsDB comment, int user) {
        return user > 0 && String.valueOf(user).equals(comment.getWho())
                && comment.commentId != null && comment.commentId > 0
                && String.valueOf(comment.commentId).equals(comment.getID())
                && (comment.getPhoto() == null || comment.getPhoto().isEmpty() || "0".equals(comment.getPhoto()))
                && PhotoEvidencePolicy.isUsableHash(comment.photo_hash);
    }

    static boolean attach(TARCommentsDB comment, int user, String hash, String photoId, long now) {
        if (!awaitingId(comment, user) || !comment.photo_hash.equals(hash)
                || !PhotoEvidencePolicy.hasServerPhotoId(photoId)) return false;
        comment.setPhoto(photoId);
        comment.dtUpdate = now;
        comment.startUpdate = true;
        return true;
    }

    /** Call after committing the Realm transaction, never from within it. */
    public void dispatch() {
        if (!queued.isEmpty()) VisitUploadSync.sendLinkedComments(user, queued);
    }
}
