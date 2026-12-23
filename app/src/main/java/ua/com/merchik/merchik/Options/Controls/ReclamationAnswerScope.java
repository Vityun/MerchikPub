package ua.com.merchik.merchik.Options.Controls;

import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.data.Database.Room.CustomerSDB;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import ua.com.merchik.merchik.data.RealmModels.ThemeDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.tables.OptionsRealm;
import ua.com.merchik.merchik.database.realm.tables.TARCommentsRealm;
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm;

/** The UI and conduct must use the same active tasks, reclamations and replies at the address. */
public final class ReclamationAnswerScope {
    private ReclamationAnswerScope() {}

    static List<TasksAndReclamationsSDB> candidates(WpDataDB visit, int type) {
        long from = Clock.getDatePeriodLong(-30) / 1000;
        long to = visit.getVisit_start_dt() > 0 ? visit.getVisit_start_dt() : System.currentTimeMillis() / 1000;
        return SQL_DB.tarDao().getTARForOptionControl(type, visit.getAddr_id(), visit.getUser_id(), 0, from, to);
    }

    static List<TasksAndReclamationsSDB> applicable(WpDataDB visit, List<TasksAndReclamationsSDB> candidates) {
        long cutoff = Clock.dateConvertToLong(Clock.getHumanTimeYYYYMMDD(visit.getDt().getTime() / 1000));
        List<String> clients = new ArrayList<>();
        for (TasksAndReclamationsSDB row : candidates) clients.add(row.client);
        Map<String, CustomerSDB> customers = new HashMap<>();
        for (CustomerSDB customer : SQL_DB.customerDao().getByIds(clients)) customers.put(customer.id, customer);
        List<TasksAndReclamationsSDB> result = new ArrayList<>();
        for (TasksAndReclamationsSDB row : candidates) {
            if (applies(row, cutoff, visit.getClient_id(), customers.get(row.client))) result.add(row);
        }
        return result;
    }

    static boolean applies(TasksAndReclamationsSDB row, long cutoff, String client, CustomerSDB customer) {
        if (row.client == null || "0".equals(row.client) || row.dtRealPost == null || row.dtRealPost > cutoff
                || Integer.valueOf(1).equals(row.noNeedReply)) return false;
        return customer == null || !Integer.valueOf(1).equals(customer.reclReplyMode) || row.client.equals(client);
    }

    public static final class Reply {
        public final TARCommentsDB comment;
        public final boolean photoRequired;

        Reply(TARCommentsDB comment, boolean photoRequired) {
            this.comment = comment;
            this.photoRequired = photoRequired;
        }
    }

    public static List<Reply> requiredReplies(WpDataDB visit, int user) {
        List<Reply> replies = new ArrayList<>();
        if (user <= 0 || visit.getUser_id() != user) return replies;
        addRequired(visit, 0, "135330", replies);
        addRequired(visit, 1, "135329", replies);
        return replies;
    }

    private static void addRequired(WpDataDB visit, int type, String control, List<Reply> replies) {
        String dad2 = String.valueOf(visit.getCode_dad2());
        if (OptionsRealm.getOption(dad2, control) == null && OptionsRealm.getOptionControl(dad2, control) == null) return;
        for (TasksAndReclamationsSDB row : applicable(visit, candidates(visit, type))) {
            if (!hasAnswerBy(row, visit.getUser_id())) continue;
            ThemeDB theme = ThemeRealm.getThemeById(String.valueOf(row.themeId));
            if (theme == null || !"2".equals(theme.getTp())) continue;
            TARCommentsDB current = currentReply(row);
            if (current != null) replies.add(new Reply(current, Integer.valueOf(1).equals(theme.need_photo)));
        }
    }

    static boolean hasAnswerBy(TasksAndReclamationsSDB row, int user) {
        return Integer.valueOf(user).equals(row.lastAnswerUserId)
                && !(Integer.valueOf(0).equals(row.tp) && row.lastAnswerUserId.equals(row.author))
                && row.lastAnswer != null && !row.lastAnswer.trim().isEmpty();
    }

    public static TARCommentsDB currentReply(TasksAndReclamationsSDB task) {
        return currentReply(task, TARCommentsRealm.getTARCommentByTarId(String.valueOf(task.id)));
    }

    // dtUpdate changes when an old photo resolves. Only the reply time orders the conversation.
    static TARCommentsDB currentReply(TasksAndReclamationsSDB task, Iterable<TARCommentsDB> comments) {
        if (task.lastAnswerUserId == null || task.lastAnswer == null) return null;
        String text = task.lastAnswer.trim();
        String parent = String.valueOf(task.id);
        String author = String.valueOf(task.lastAnswerUserId);
        TARCommentsDB latest = null;
        long latestTime = 0;
        for (TARCommentsDB row : comments) {
            if (!parent.equals(row.getRId()) || !author.equals(row.getWho())
                    || row.getComment() == null || !text.equals(row.getComment().trim())) continue;
            long time = number(row.getDt());
            if (latest == null || time > latestTime || time == latestTime && number(row.getID()) > number(latest.getID())) {
                latest = row;
                latestTime = time;
            }
        }
        return latest;
    }

    private static long number(String value) {
        try { return Long.parseLong(value); }
        catch (NumberFormatException invalid) { return 0; }
    }
}
