package ua.com.merchik.merchik.Options.Controls;

import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.TimeZone;

import io.realm.Realm;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.data.Database.Room.ReclamationPercentageSDB;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.Database.Room.UsersSDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.room.AppDatabase;

/** Read-only calculation shared by control 135061 and the work plan. */
public final class PremiumCalculation {
    enum Decision {
        NO_COMPLETED_REPORTS_IN_PERIOD(0), BEFORE_20TH_REPORT(0), BELOW_HALF_THRESHOLD_BONUS_5(5),
        NEUTRAL_RECLAMATION_RANGE(0), ABOVE_THRESHOLD_REDUCTION_5(-5),
        ABOVE_1_5_THRESHOLD_FEWER_20_REPORTS_REDUCTION_5(-5), ABOVE_1_5_THRESHOLD_REDUCTION_10(-10),
        NO_MATCHING_PERCENT_BRANCH(0);

        final int percent;
        Decision(int percent) { this.percent = percent; }
    }

    long dateFrom, dateTo;
    PremiumReclamationPeriod reclamationPeriod;
    UsersSDB usersSDB;
    Integer reportsCount, reclamationCount, sourceReclamationCount, reclamationUserId;
    Integer thresholdType, thresholdRowCount;
    ReclamationPercentageSDB thresholdRow;
    Boolean reclamationSourceWasNull;
    Double percentReclamation;
    float percentReclamationConst;
    Decision decision;
    String stage = "document";

    public void read(Realm realm, AppDatabase db, Date date, int executor, int reclamationUser) {
        dateFrom = Clock.getDatePeriodLong(date.getTime(), -15);
        dateTo = Clock.getDatePeriodLong(date.getTime(), -1);
        reclamationPeriod = new PremiumReclamationPeriod(date, TimeZone.getDefault());
        stage = "reports";
        reportsCount = (int) realm.where(WpDataDB.class).between("dt", new Date(dateFrom), new Date(dateTo))
                .equalTo("status", 1).equalTo("user_id", executor).count();
        stage = "executor";
        usersSDB = db.usersDao().getById(executor);
        if (usersSDB == null) return;

        stage = "reclamations";
        reclamationUserId = reclamationUser;
        List<TasksAndReclamationsSDB> rows = db.tarDao().getTARForOptionControl135061(
                0, reclamationPeriod.fromSeconds, reclamationPeriod.toExclusiveSeconds, reclamationUser);
        reclamationSourceWasNull = rows == null;
        sourceReclamationCount = rows == null ? 0 : rows.size();
        int count = 0;
        if (rows != null) {
            for (TasksAndReclamationsSDB row : rows) {
                if (PremiumReclamationPeriod.afterTwentiethReport(row.dtRealPost, usersSDB.reportDate20)) count++;
            }
        }
        reclamationCount = count;
        stage = "threshold";
        boolean kyiv = Objects.equals(usersSDB.department, 3) || Objects.equals(usersSDB.department, 8);
        thresholdType = kyiv ? 1 : 2;
        List<ReclamationPercentageSDB> thresholds = db.reclamationPercentageDao().getAll(
                new java.sql.Date(dateFrom), new java.sql.Date(dateTo), thresholdType);
        thresholdRowCount = thresholds == null ? 0 : thresholds.size();
        thresholdRow = thresholdRowCount == 0 ? null : thresholds.get(0);
        percentReclamationConst = thresholdRow == null ? (kyiv ? 1.6f : 1.8f) : thresholdRow.percent;

        stage = "percentage";
        percentReclamation = reportsCount == 0 ? 0.0 : 100.0 * count / reportsCount;
        decision = decide(reportsCount, usersSDB.reportDate20, date, percentReclamation, percentReclamationConst);
    }

    static Decision decide(int reports, Date twentieth, Date date, double rate, float threshold) {
        if (reports == 0) return Decision.NO_COMPLETED_REPORTS_IN_PERIOD;
        if (twentieth != null && twentieth.after(date)) return Decision.BEFORE_20TH_REPORT;
        if (rate < threshold / 2) return Decision.BELOW_HALF_THRESHOLD_BONUS_5;
        if (rate >= threshold / 2 && rate <= threshold) return Decision.NEUTRAL_RECLAMATION_RANGE;
        if (rate >= threshold && rate <= threshold * 1.5) return Decision.ABOVE_THRESHOLD_REDUCTION_5;
        if (rate > threshold * 1.5) return reports < 20
                ? Decision.ABOVE_1_5_THRESHOLD_FEWER_20_REPORTS_REDUCTION_5 : Decision.ABOVE_1_5_THRESHOLD_REDUCTION_10;
        return Decision.NO_MATCHING_PERCENT_BRANCH;
    }

    public boolean qualifiesForNotice() {
        return decision == Decision.BELOW_HALF_THRESHOLD_BONUS_5 && Integer.valueOf(0).equals(reclamationCount)
                && Boolean.FALSE.equals(reclamationSourceWasNull) && usersSDB != null && usersSDB.department != null
                && usersSDB.reportDate20 != null && usersSDB.reportDate20.getTime() > 0;
    }

    public String getFromText() { return Clock.getHumanTimeSecPattern(dateFrom / 1000, "dd.MM.yyyy"); }
    public String getToText() { return Clock.getHumanTimeSecPattern(dateTo / 1000, "dd.MM.yyyy"); }
}
