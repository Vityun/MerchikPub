package ua.com.merchik.merchik.Options.Controls;

import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.data.Database.Room.CustomerSDB;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.RealmModels.ThemeDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.tables.OptionsRealm;
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm;

/** The UI and the conduct queue must select the same reclamations, including other clients at the address. */
public final class ReclamationAnswerScope {
    private ReclamationAnswerScope() {}

    static List<TasksAndReclamationsSDB> candidates(WpDataDB visit) {
        long from = Clock.getDatePeriodLong(-30) / 1000;
        long to = visit.getVisit_start_dt() > 0 ? visit.getVisit_start_dt() : System.currentTimeMillis() / 1000;
        return SQL_DB.tarDao().getTARForOptionControl(0, visit.getAddr_id(), visit.getUser_id(), 0, from, to);
    }

    static List<TasksAndReclamationsSDB> applicable(WpDataDB visit, List<TasksAndReclamationsSDB> candidates) {
        long cutoff = Clock.dateConvertToLong(Clock.getHumanTimeYYYYMMDD(visit.getDt().getTime() / 1000));
        List<String> clients = new ArrayList<>();
        for (TasksAndReclamationsSDB row : candidates) clients.add(row.client);
        Map<String, CustomerSDB> customers = new HashMap<>();
        for (CustomerSDB customer : SQL_DB.customerDao().getByIds(clients)) customers.put(customer.id, customer);
        List<TasksAndReclamationsSDB> result = new ArrayList<>();
        for (TasksAndReclamationsSDB row : candidates) {
            if (row.client == null || "0".equals(row.client) || row.dtRealPost > cutoff) continue;
            CustomerSDB customer = customers.get(row.client);
            if (customer != null && Integer.valueOf(1).equals(customer.reclReplyMode) && !row.client.equals(visit.getClient_id())) continue;
            result.add(row);
        }
        return result;
    }

    public static Map<String, String> requiredPhotoAuthors(WpDataDB visit) {
        Map<String, String> authors = new HashMap<>();
        String dad2 = String.valueOf(visit.getCode_dad2());
        if (OptionsRealm.getOption(dad2, "135330") == null && OptionsRealm.getOptionControl(dad2, "135330") == null) return authors;
        for (TasksAndReclamationsSDB row : applicable(visit, candidates(visit))) {
            if (Integer.valueOf(1).equals(row.noNeedReply)) continue;
            ThemeDB theme = ThemeRealm.getThemeById(String.valueOf(row.themeId));
            if (theme != null && "2".equals(theme.getTp()) && Integer.valueOf(1).equals(theme.need_photo)) {
                authors.put(String.valueOf(row.id), String.valueOf(row.vinovnik));
            }
        }
        return authors;
    }
}
