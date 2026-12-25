package ua.com.merchik.merchik.database.realm.tables;

import static ua.com.merchik.merchik.database.realm.RealmManager.INSTANCE;
import static ua.com.merchik.merchik.database.realm.RealmManager.getLastIdLogDB;

import java.util.List;
import java.util.Objects;

import ua.com.merchik.merchik.Options.OvertimeOfferPolicy;
import ua.com.merchik.merchik.data.RealmModels.LogDB;

public class LogRealm {
    public static final int WORKLOAD_SURVEY_THEME = 777;

    public static long lastWorkloadAnswerAt(int author) {
        // dt is the upload acknowledgement; dt_action is the time the performer answered.
        Number latest = INSTANCE.where(LogDB.class)
                .equalTo("tp", WORKLOAD_SURVEY_THEME)
                .equalTo("author", author)
                .max("dt_action");
        return latest == null ? 0L : latest.longValue();
    }

    public static void setLogTable(List<LogDB> data) {
        INSTANCE.beginTransaction();
        INSTANCE.delete(LogDB.class);
        INSTANCE.copyToRealmOrUpdate(data);
        INSTANCE.commitTransaction();
    }

    public static LogDB getLogDbById(Integer id) {
        return INSTANCE.where(LogDB.class)
                .equalTo("id", id)
                .findFirst();
    }

    public static LogDB getLogDbByKodOb(Long kodOb) {
        LogDB res =  INSTANCE.where(LogDB.class)
                .equalTo("obj_id", kodOb)
                .findFirst();
        if (res != null) {
            return INSTANCE.copyFromRealm(res);
        }else {
            return null;
        }

    }

    public static LogDB getLogByODADandTheme(Long kodOb, int themeId) {

        LogDB res = INSTANCE.where(LogDB.class)
                .equalTo("obj_id", kodOb)
                .equalTo("tp", themeId)
                .findFirst();

        if (res != null) {
            return INSTANCE.copyFromRealm(res);
        }else {
            return null;
        }
    }

    public static void saveOvertimeChoice(LogDB event) {
        INSTANCE.executeTransaction(realm -> {
            LogDB existing = realm.where(LogDB.class)
                    .equalTo("tp", OvertimeOfferPolicy.ACHIEVEMENT_THEME)
                    .equalTo("author", event.getAuthor())
                    .not().beginsWith("comments", OvertimeOfferPolicy.TEST_PREFIX)
                    .beginGroup().equalTo("code_dad2", event.getCode_dad2())
                    .or().equalTo("obj_id", event.getObj_id()).endGroup()
                    .findFirst();
            if (existing != null) {
                updateOvertimeChoice(existing, event);
                return;
            }
            event.setId(getLastIdLogDB() + 1);
            realm.insert(event);
        });
    }

    static void updateOvertimeChoice(LogDB row, LogDB choice) {
        if (Objects.equals(row.getObj_id2(), choice.getObj_id2())
                && Objects.equals(row.getCode_dad2(), choice.getCode_dad2())
                && Objects.equals(row.getComments(), choice.getComments())) return;
        // Keep the original element_id and upload receipt: log/save may insert on replay.
        row.setCode_dad2(choice.getCode_dad2());
        row.setObj_id2(choice.getObj_id2());
        row.setComments(choice.getComments());
        row.setDt_action(choice.getDt_action());
    }

    // Legacy refusals only. New events describe the dialog choice, not the saved achievement.
    public static boolean clearOvertimeRefusal(long dad2, int author) {
        boolean[] updated = {false};
        INSTANCE.executeTransaction(realm -> {
            LogDB row = realm.where(LogDB.class)
                    .equalTo("tp", OvertimeOfferPolicy.ACHIEVEMENT_THEME)
                    .equalTo("author", author)
                    .beginGroup()
                    .equalTo("code_dad2", String.valueOf(dad2))
                    .or()
                    .isNull("code_dad2").equalTo("obj_id", dad2)
                    .endGroup()
                    .beginsWith("comments", OvertimeOfferPolicy.DECLINED_PREFIX)
                    .findFirst();
            updated[0] = clearRefusalComment(row);
        });
        return updated[0];
    }

    static boolean clearRefusalComment(LogDB row) {
        if (row == null || row.getComments() == null
                || !row.getComments().startsWith(OvertimeOfferPolicy.DECLINED_PREFIX)) return false;
        row.setComments(row.getComments().substring(OvertimeOfferPolicy.DECLINED_PREFIX.length()));
        return true;
    }

}
