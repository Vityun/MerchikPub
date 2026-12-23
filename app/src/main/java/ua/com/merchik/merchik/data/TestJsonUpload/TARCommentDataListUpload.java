package ua.com.merchik.merchik.data.TestJsonUpload;

import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

public class TARCommentDataListUpload {


    public String id;
    public String comment_id;
    public String comment;
    public String photo_id;
    public String photo_hash;
    public String report_id;
    public String dt;

    public static TARCommentDataListUpload from(TARCommentsDB row) {
        TARCommentDataListUpload data = new TARCommentDataListUpload();
        data.id = row.getRId();
        data.comment = row.getComment();
        data.dt = row.getDt();
        if (row.commentId != null && row.commentId > 0) data.comment_id = String.valueOf(row.commentId);
        if (PhotoEvidencePolicy.hasServerPhotoId(row.getPhoto())) data.photo_id = row.getPhoto();
        if (row.photo_hash != null && !row.photo_hash.isEmpty()) data.photo_hash = row.photo_hash;
        return data;
    }

//    id - код задачи или рекламации в бд сайта
//    comment - текст комментария
//    photo_id - код фото, которое будет прикреплено к комменту
//    report_id - код отчёта, который будет прикреплён к комменту ( значение otchet_unique из таблицы отчётов или doc_num_otchet_id из wp_data при условии, что дет.отчет)

}
