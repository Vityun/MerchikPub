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

    static String confirmed(String requestedComment, String sentPhoto) {
        // A create allocates the comment ID. Only an update addressed to that ID confirms the pair.
        return PhotoEvidencePolicy.hasServerPhotoId(requestedComment) && PhotoEvidencePolicy.hasServerPhotoId(sentPhoto)
                ? sentPhoto : null;
    }

    static boolean pending(TARCommentsDB row) {
        return !PhotoEvidencePolicy.hasServerPhotoId(row.photo) || !row.photo.equals(row.confirmedPhotoId)
                || row.commentId == null || row.commentId <= 0 || !String.valueOf(row.commentId).equals(row.getID());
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
