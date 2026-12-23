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

/** Enrich replies with available IDs and repair unconfirmed bindings left by older builds. */
public final class TarCommentPhotoLinks {
    private final int user = Globals.getCurrentUserId();
    private final Set<String> queued = new LinkedHashSet<>();

    public void photoResolved(Realm realm, StackPhotoDB photo) {
        String hash = photo.getPhoto_hash();
        if (user <= 0 || !Integer.valueOf(user).equals(photo.getUser_id())
                || !hasHash(hash)
                || !PhotoEvidencePolicy.hasServerPhotoId(photo.getPhotoServerId())) return;
        List<TARCommentsDB> comments = realm.where(TARCommentsDB.class)
                .equalTo("who", String.valueOf(user)).equalTo("photo_hash", hash)
                .beginGroup().equalTo("startUpdate", true).or().greaterThan("commentId", 0).endGroup()
                .beginGroup().isNull("photo").or()
                .equalTo("photo", "").or().equalTo("photo", "0").endGroup().findAll();
        if (comments.isEmpty()) return;
        String id = resolvedId(realm, hash);
        for (TARCommentsDB comment : new ArrayList<>(comments)) link(comment, hash, id);
    }

    void commentAccepted(Realm realm, TARCommentsDB comment) {
        if (awaitingId(comment, user)) link(comment, comment.photo_hash, resolvedId(realm, comment.photo_hash));
    }

    // The upload callback may have run before the reply was saved or in a previous session.
    void prepare(Realm realm, TARCommentsDB comment, boolean required) {
        Integer serverComment = required ? ReclamationPhotoReceipt.downloadedCommentId(comment) : null;
        if (serverComment != null) realm.executeTransaction(tx -> {
            comment.commentId = serverComment;
            // list_comment already supplied this exact pair. Never infer a receipt from a local hash.
            comment.confirmedPhotoId = ReclamationPhotoReceipt.confirmed(comment.getID(), comment.getPhoto());
        });
        if (!required && !comment.startUpdate) return;
        if (awaitingId(comment, user)) {
            String hash = comment.photo_hash;
            if (PhotoEvidencePolicy.hasServerPhotoId(resolvedId(realm, hash))) {
                // Persist before snapshotting, so compare-before-ack sees exactly what was sent.
                realm.executeTransaction(tx -> {
                    if (required && !comment.startUpdate) commentAccepted(tx, comment);
                    else attach(comment, user, hash, resolvedId(tx, hash), System.currentTimeMillis() / 1000);
                });
            }
        } else if (user > 0 && String.valueOf(user).equals(comment.getWho())
                && (comment.startUpdate || ReclamationPhotoReceipt.pending(comment))
                && PhotoEvidencePolicy.hasServerPhotoId(comment.getPhoto()) && !hasHash(comment.photo_hash)) {
            restoreHash(realm, comment);
        }
    }

    private void restoreHash(Realm realm, TARCommentsDB comment) {
        String id = comment.getPhoto();
        List<StackPhotoDB> matches = realm.where(StackPhotoDB.class)
                .equalTo("user_id", user).equalTo("photoServerId", id).findAll();
        if (matches.size() != 1 || !hasHash(matches.get(0).getPhoto_hash())) return;
        realm.executeTransaction(tx -> {
            if (id.equals(comment.getPhoto()) && !hasHash(comment.photo_hash)
                    && matches.size() == 1 && hasHash(matches.get(0).getPhoto_hash())) {
                comment.photo_hash = matches.get(0).getPhoto_hash();
            }
        });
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

    public static boolean hasHash(String hash) {
        return PhotoEvidencePolicy.isUsableHash(hash) && !"null".equalsIgnoreCase(hash.trim());
    }

    private static boolean awaitingId(TARCommentsDB comment, int user) {
        if (user <= 0 || !String.valueOf(user).equals(comment.getWho())
                || PhotoEvidencePolicy.hasServerPhotoId(comment.getPhoto()) || !hasHash(comment.photo_hash)) return false;
        if (comment.commentId == null || comment.commentId <= 0) return comment.startUpdate;
        return String.valueOf(comment.commentId).equals(comment.getID());
    }

    static boolean attach(TARCommentsDB comment, int user, String hash, String photoId, long now) {
        if (!awaitingId(comment, user) || !comment.photo_hash.equals(hash)
                || !PhotoEvidencePolicy.hasServerPhotoId(photoId)) return false;
        comment.setPhoto(photoId);
        if (ReclamationPhotoReceipt.confirmedByHash(comment)) {
            comment.confirmedPhotoId = photoId;
            return false; // Local enrichment only; do not send set_comment a second time.
        }
        comment.dtUpdate = now;
        comment.startUpdate = true;
        return true;
    }

    /** Call after committing the Realm transaction, never from within it. */
    public void dispatch() {
        if (!queued.isEmpty()) VisitUploadSync.sendLinkedComments(user, queued);
    }
}
