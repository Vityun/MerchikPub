package ua.com.merchik.merchik.dialogs.EKL;

import android.content.SharedPreferences;

import java.util.Objects;

import ua.com.merchik.merchik.Utils.CodeGenerator;
import ua.com.merchik.merchik.data.Database.Room.UsersSDB;

final class EklPttData {
    private EklPttData() {}

    static synchronized boolean claimAutoRefresh(SharedPreferences prefs, int userId,
                                                 int addressId, String session) {
        if (userId <= 0 || addressId <= 0 || session == null || session.trim().isEmpty()) return false;
        String key = userId + ":" + addressId;
        String fingerprint = CodeGenerator.sha256(session);
        if (fingerprint.equals(prefs.getString(key, null))) return false;
        // Mark the attempt before dispatch: a failure or a remaining NULL must not cause a loop.
        prefs.edit().putString(key, fingerprint).apply();
        return true;
    }

    // data_list/ptt returns some identifiers as strings and others as JSON numbers.
    static Integer number(Object value) {
        if (value instanceof Number) {
            Number n = (Number) value;
            return n.doubleValue() == n.intValue() ? n.intValue() : null;
        }
        if (!(value instanceof String)) return null;
        try {
            return Integer.valueOf(((String) value).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static UsersSDB merge(UsersSDB existing, EKLRequests.PTT row, int id, int addressId) {
        // The PTT response is not a full sotr record. Keep photos, report dates and other fields.
        UsersSDB ptt = existing != null ? existing : new UsersSDB();
        ptt.id = id;
        ptt.workAddrId = addressId;
        ptt.fio = row.fio;
        ptt.tel = row.tel != null ? row.tel : "";
        ptt.tel2 = row.tel2;
        ptt.fired = row.fired;
        ptt.otdelId = number(row.otdelId);
        if (row.clientId != null) ptt.clientId = row.clientId;
        if (row.department != null) ptt.department = number(row.department);
        if (row.authorId != null) ptt.authorId = number(row.authorId);
        if (row.sendSms != null) ptt.sendSms = row.sendSms;
        return ptt;
    }

    static String sendIssue(UsersSDB selected, UsersSDB current) {
        if (selected == null || selected.id == null || selected.id <= 0) return "not_selected";
        if (current == null) return "not_eligible";
        if (!selected.id.equals(current.id)) return "id_changed";
        if (current.otdelId == null || current.otdelId == 0) return "no_department";
        if (current.tel == null || current.tel.isEmpty()) return "no_phone";
        if (!Objects.equals(selected.otdelId, current.otdelId)
                || !Objects.equals(selected.tel, current.tel)
                || !Objects.equals(selected.tel2, current.tel2)) return "details_changed";
        return null;
    }
}
