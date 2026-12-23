package ua.com.merchik.merchik.ServerExchange;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Objects;

import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.Controls.ReclamationAnswerScope;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.data.TarReplyDraft;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.TARCommentsRealm;
import ua.com.merchik.merchik.database.realm.tables.WpDataRealm;
import ua.com.merchik.merchik.database.room.DaoInterfaces.TarDao;
import ua.com.merchik.merchik.database.room.RoomManager;

/** The upload marker, not a transport failure or a missing receipt, authorizes a correction. */
public final class TarCommentIssues {
    private TarCommentIssues() {}

    public static SharedPreferences preferences() {
        return MyApplication.getAppContext().getSharedPreferences("tar_comment_verification", Context.MODE_PRIVATE);
    }

    public static String noticeKey(int user, String id) { return "notice:" + user + ":" + id; }

    public static String reason(TARCommentsDB row) {
        int user = Globals.getCurrentUserId();
        if (row == null || user <= 0 || !String.valueOf(user).equals(row.getWho())) return null;
        return reason(user, row, preferences().getString(user + ":" + row.getID(), null));
    }

    static String reason(int user, TARCommentsDB row, String saved) {
        if (saved == null || !String.valueOf(user).equals(row.getWho())) return null;
        TarCommentRetry retry = TarCommentRetry.load(VisitUploadRows.commentRow(row), saved);
        return retry != null ? retry.reason : null;
    }

    public static String blockingComment(long dad2) {
        int user = Globals.getCurrentUserId();
        if (user <= 0 || dad2 <= 0) return null;
        // The same address can have many old rejections. Use the current controls' exact scope.
        WpDataDB visit = WpDataRealm.getWpDataRowByDad2Id(dad2);
        if (visit == null) return null;
        for (ReclamationAnswerScope.Reply reply : ReclamationAnswerScope.requiredReplies(visit, user)) {
            TARCommentsDB row = reply.comment;
            if ((row.startUpdate || reply.photoRequired && ReclamationPhotoReceipt.pending(row))
                    && reason(row) != null) return row.getID();
        }
        return null;
    }

    public static boolean correct(int user, String id, String parent, String original, String replacement) {
        if (user <= 0 || user != Globals.getCurrentUserId()) return false;
        TARCommentsDB row = TARCommentsRealm.getTARCommentById(id);
        if (row == null || !canCorrect(user, row, parent, original, replacement,
                preferences().getString(user + ":" + id, null))) return false;

        TarDao dao = RoomManager.SQL_DB.tarDao();
        TasksAndReclamationsSDB task = dao.getById(Integer.parseInt(parent));
        TARCommentsDB last = task != null ? ReclamationAnswerScope.currentReply(task) : null;
        boolean current = last != null && id.equals(last.getID()) && Objects.equals(task.lastAnswerUserId, user);
        RealmManager.INSTANCE.executeTransaction(realm -> {
            // Recheck after acquiring Realm's write lock. Keep the live photo, even if it
            // acquired its server ID while the editor was open.
            if (!row.isValid() || !canCorrect(user, row, parent, original, replacement,
                    preferences().getString(user + ":" + id, null))) throw new IllegalStateException("Reply changed");
            replaceText(row, replacement, System.currentTimeMillis() / 1000);
            if (current) dao.correctLastAnswer(task.id, user, task.lastAnswer, replacement);
        });
        preferences().edit().putBoolean(noticeKey(user, id), false).apply();
        if (task != null) VisitRecoveryEdits.record(user, VisitRecoveryEdits.taskVisit(task));
        VisitUploadSync.sendCorrection(user, id);
        return true;
    }

    static boolean canCorrect(int user, TARCommentsDB row, String parent, String original,
                              String replacement, String saved) {
        if (user <= 0 || !parent.equals(row.getRId()) || !original.equals(Objects.toString(row.getComment(), ""))
                || reason(user, row, saved) == null) return false;
        TarReplyDraft draft = new TarReplyDraft(user);
        draft.setText(replacement);
        return draft.canSave() && !original.trim().equals(replacement.trim());
    }

    static void replaceText(TARCommentsDB row, String text, long now) {
        row.setComment(text);
        row.dtUpdate = now;
        row.startUpdate = true;
    }
}
