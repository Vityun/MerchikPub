package ua.com.merchik.merchik.data.UploadToServ;

import com.google.gson.annotations.SerializedName;

import ua.com.merchik.merchik.Options.OvertimeOfferPolicy;
import ua.com.merchik.merchik.data.RealmModels.LogDB;

public class LogUploadToServ {

    private String element_id;
    private String dt_action;       //
    private String comments;        //
    private String tp;              //
    private String client_id;       //
    private String addr_id;         //
    private String obj_id;          //
    private String upload_date;     //
    private String obj_id2;
    private String obj_id2_theme_id;
    @SerializedName("code_dad2")
    private String code_dad2;
    @SerializedName("additional_data")
    private String additional_data;


    public LogUploadToServ() {
    }

    public LogUploadToServ(String element_id, String dt_action, String comments, String tp, String client_id, String addr_id, String obj_id, String upload_date, String objId2, String objId2ThemeId) {
        this.element_id = element_id;
        this.dt_action = dt_action;
        this.comments = comments;
        this.tp = tp;
        this.client_id = client_id;
        this.addr_id = addr_id;
        this.obj_id = obj_id;
        this.upload_date = upload_date;
        this.obj_id2 = objId2;
        this.obj_id2_theme_id = objId2ThemeId;
    }

    public static LogUploadToServ forExchange(LogDB row, long uploadTime) {
        return from(row, String.valueOf(uploadTime),
                String.valueOf(row.getObj_id2()), String.valueOf(row.getObj_id2_theme_id()));
    }

    public static LogUploadToServ forVisitSnapshot(LogDB row) {
        return from(row, null, row.getObj_id2(), row.getObj_id2_theme_id());
    }

    private static LogUploadToServ from(LogDB row, String uploadDate, String objectId2, String objectThemeId2) {
        LogUploadToServ upload = new LogUploadToServ(String.valueOf(row.getId()), String.valueOf(row.getDt_action()),
                row.getComments(), String.valueOf(row.getTp()), row.getClient_id(), String.valueOf(row.getAddr_id()),
                String.valueOf(row.getObj_id()), uploadDate, objectId2, objectThemeId2);
        if (Integer.valueOf(OvertimeOfferPolicy.ACHIEVEMENT_THEME).equals(row.getTp())) {
            upload.code_dad2 = row.getCode_dad2();
            // Older overtime events kept the visit code only in obj_id.
            if ((upload.code_dad2 == null || upload.code_dad2.trim().isEmpty()
                    || "0".equals(upload.code_dad2) || "null".equalsIgnoreCase(upload.code_dad2))
                    && row.getObj_id() != null && row.getObj_id() > 0) {
                upload.code_dad2 = String.valueOf(row.getObj_id());
            }
            upload.additional_data = row.getAdditional_data();
        }
        return upload;
    }

    public String getElement_id() {
        return element_id;
    }

    public void setElement_id(String element_id) {
        this.element_id = element_id;
    }

    public String getDt_action() {
        return dt_action;
    }

    public void setDt_action(String dt_action) {
        this.dt_action = dt_action;
    }

    public String getComments() {
        return comments;
    }

    public void setComments(String comments) {
        this.comments = comments;
    }

    public String getTp() {
        return tp;
    }

    public void setTp(String tp) {
        this.tp = tp;
    }

    public String getClient_id() {
        return client_id;
    }

    public void setClient_id(String client_id) {
        this.client_id = client_id;
    }

    public String getAddr_id() {
        return addr_id;
    }

    public void setAddr_id(String addr_id) {
        this.addr_id = addr_id;
    }

    public String getObj_id() {
        return obj_id;
    }

    public void setObj_id(String obj_id) {
        this.obj_id = obj_id;
    }

    public String getUpload_date() {
        return upload_date;
    }

    public void setUpload_date(String upload_date) {
        this.upload_date = upload_date;
    }

    public String getObj_id2() {
        return obj_id2;
    }

    public void setObj_id2(String obj_id2) {
        this.obj_id2 = obj_id2;
    }

    public String getObj_id2_theme_id() {
        return obj_id2_theme_id;
    }

    public void setObj_id2_theme_id(String obj_id2_theme_id) {
        this.obj_id2_theme_id = obj_id2_theme_id;
    }
}
