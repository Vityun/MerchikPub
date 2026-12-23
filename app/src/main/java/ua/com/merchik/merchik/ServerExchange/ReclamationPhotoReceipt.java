package ua.com.merchik.merchik.ServerExchange;

import java.util.Objects;
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

final class ReclamationPhotoReceipt {
    private ReclamationPhotoReceipt() {}

    static boolean hasError(String error) {
        return error != null && !error.trim().isEmpty() && !"0".equals(error.trim()) && !"false".equalsIgnoreCase(error.trim());
    }

    static boolean matches(String requestedComment, String returnedComment, String sentPhoto, String... echoedPhotos) {
        if (!PhotoEvidencePolicy.hasServerPhotoId(returnedComment) || requestedComment != null
                && !requestedComment.isEmpty() && !requestedComment.equals(returnedComment)) return false;
        if (PhotoEvidencePolicy.hasServerPhotoId(sentPhoto)) {
            for (String echoed : echoedPhotos) if (echoed != null && !Objects.equals(sentPhoto, echoed)) return false;
        }
        return true;
    }

    static String confirmed(String confirmedComment, String sentPhoto) {
        return PhotoEvidencePolicy.hasServerPhotoId(confirmedComment) && PhotoEvidencePolicy.hasServerPhotoId(sentPhoto)
                ? sentPhoto : null;
    }

    static String forReply(VisitUploadBatch.Row sent, TARCommentsDB row) {
        if (PhotoEvidencePolicy.hasServerPhotoId(row.photo)) return confirmed(row.getID(), row.photo);
        // Only a successful submission with the ID omitted confirms a hash-only attachment.
        String hash = VisitUploadBatch.string(sent.data, "photo_hash");
        return !sent.data.has("photo_id") && TarCommentPhotoLinks.hasHash(hash) && hash.equals(row.photo_hash)
                ? "hash:" + hash : null;
    }

    static boolean confirmedByHash(TARCommentsDB row) {
        return TarCommentPhotoLinks.hasHash(row.photo_hash) && ("hash:" + row.photo_hash).equals(row.confirmedPhotoId);
    }

    static boolean pending(TARCommentsDB row) {
        if (row.commentId == null || row.commentId <= 0 || !String.valueOf(row.commentId).equals(row.getID())) return true;
        return !confirmedByHash(row) && (!PhotoEvidencePolicy.hasServerPhotoId(row.photo)
                || !row.photo.equals(row.confirmedPhotoId));
    }

    static Integer downloadedCommentId(TARCommentsDB row) {
        // list_comment uses ID; a local draft uses currentTimeMillis() and is pending upload.
        if (row.startUpdate || row.commentId != null && row.commentId > 0) return null;
        try {
            int id = Integer.parseInt(row.getID());
            return id > 0 && Integer.toString(id).equals(row.getID()) ? id : null;
        } catch (NumberFormatException invalid) {
            return null;
        }
    }
}
