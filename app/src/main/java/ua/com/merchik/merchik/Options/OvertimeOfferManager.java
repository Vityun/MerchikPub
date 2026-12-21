package ua.com.merchik.merchik.Options;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Keep;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ua.com.merchik.merchik.Activities.Features.FeaturesActivity;
import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.WorkTimeRules;
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.LogRealm;
import ua.com.merchik.merchik.database.room.RoomManager;
import ua.com.merchik.merchik.features.main.DBViewModels.AchievementsSDBViewModel;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;

/** Optional post-completion flow, independent of the report-conduct outbox. Main thread only. */
public final class OvertimeOfferManager {
    public static final String EXTRA_OFFER = "overtime_offer";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Gson GSON = new Gson();
    private static final Set<String> REQUESTS = new HashSet<>();

    // The aliases are the keys written to overtime_offers by release 2026122100.
    @Keep
    public static final class Offer {
        @SerializedName(value = "userId", alternate = "a")
        public int userId;
        @SerializedName(value = "dad2", alternate = "b")
        public long dad2;
        @SerializedName(value = "clientId", alternate = "c")
        public String clientId;
        @SerializedName(value = "addrId", alternate = "d")
        public int addrId;
        @SerializedName(value = "themeId", alternate = "e")
        public int themeId;
        @SerializedName(value = "start", alternate = "f")
        public long start;
        @SerializedName(value = "end", alternate = "g")
        public long end;
        @SerializedName(value = "planSeconds", alternate = "h")
        public BigDecimal planSeconds;
        @SerializedName(value = "baselineSeconds", alternate = "i")
        public BigDecimal baselineSeconds;
        @SerializedName(value = "status", alternate = "j")
        public String status = "pending";
        @SerializedName(value = "fromWorkEnd", alternate = "k")
        boolean fromWorkEnd;

        public boolean isPlanned() { return OvertimeOfferPolicy.VITMARK.equals(clientId); }
        public double baselineMinutes() { return baselineSeconds.doubleValue() / 60.0; }
        public String baselineText() { return OvertimeOfferPolicy.minutes(baselineSeconds); }

        static Offer fromFinishedVisit(int userId, WpDataDB visit) {
            if (userId <= 0 || visit == null || visit.getCode_dad2() <= 0) return null;
            WorkTimeRules.Times times = WorkTimeRules.normalize(visit.getVisit_start_dt(), visit.getClient_start_dt(),
                    visit.getVisit_end_dt(), visit.getClient_end_dt());
            if (times.start <= 0 || times.end <= times.start) return null;
            Offer offer = new Offer();
            offer.userId = userId;
            offer.dad2 = visit.getCode_dad2();
            offer.clientId = visit.getClient_id();
            offer.addrId = visit.getAddr_id();
            offer.themeId = visit.getTheme_id();
            offer.start = times.start;
            offer.end = times.end;
            return offer;
        }

        boolean sameVisit(Offer other) {
            return other != null && userId == other.userId && dad2 == other.dad2
                    && Objects.equals(clientId, other.clientId) && addrId == other.addrId
                    && themeId == other.themeId && start == other.start && end == other.end;
        }

        Offer forCheck(Offer previous, boolean userAction) {
            if (sameVisit(previous)) {
                if (!"done".equals(previous.status)) {
                    if (!userAction) previous.fromWorkEnd = true;
                    return previous;
                }
                // "Not now" ends this attempt, not all future button presses for the visit.
                if (!userAction) return null;
            }
            fromWorkEnd = !userAction;
            return this;
        }

        LogDB choiceEvent(long chosenAt, String session, boolean declined) {
            if (!"ready".equals(status)) return null;
            BigDecimal actual = BigDecimal.valueOf(end - start);
            String comment = (declined ? OvertimeOfferPolicy.DECLINED_PREFIX : "") + "Показано предложение оформить переработку. План: "
                    + OvertimeOfferPolicy.roundedDuration(planSeconds)
                    + (isPlanned() ? ". Порог Витмарка (+" + OvertimeOfferPolicy.DEFAULT_OVERTIME_PERCENT + "%): "
                    + OvertimeOfferPolicy.roundedDuration(OvertimeOfferPolicy.thresholdSeconds(
                            planSeconds, OvertimeOfferPolicy.DEFAULT_OVERTIME_PERCENT)) : "")
                    + ". Факт: " + OvertimeOfferPolicy.roundedDuration(actual)
                    + ". Переработка сверх плана: " + OvertimeOfferPolicy.roundedDuration(actual.subtract(planSeconds)) + ".";
            LogDB event = new LogDB(null, chosenAt, comment, OvertimeOfferPolicy.ACHIEVEMENT_THEME,
                    clientId, addrId, dad2, userId, null, session, null);
            event.setCode_dad2(String.valueOf(dad2));
            return event;
        }
    }

    private OvertimeOfferManager() { }

    private static SharedPreferences prefs() {
        return MyApplication.getAppContext().getSharedPreferences("overtime_offers", Context.MODE_PRIVATE);
    }

    private static String key(int userId, long dad2) { return userId + ":" + dad2; }

    private static Offer load(long dad2) {
        return GSON.fromJson(prefs().getString(key(Globals.getCurrentUserId(), dad2), null), Offer.class);
    }

    private static void save(Offer offer) {
        prefs().edit().putString(key(offer.userId, offer.dad2), GSON.toJson(offer)).apply();
    }

    private static void log(long dad2, String message) {
        Globals.writeToMLOG("INFO", "OvertimeOffer", "dad2=" + dad2 + ", " + message);
    }

    private static void skip(Offer offer, String reason) {
        offer.status = "done";
        save(offer);
        log(offer.dad2, "skip=" + reason);
    }

    public static void workEndSaved(long dad2) {
        enqueue(dad2, false);
    }

    static void onVisitAction(long dad2) {
        enqueue(dad2, true);
    }

    private static void enqueue(long dad2, boolean userAction) {
        try {
            int userId = Globals.getCurrentUserId();
            if (dad2 <= 0 || userId <= 0) return;
            Offer snapshot = Offer.fromFinishedVisit(userId, RealmManager.getWorkPlanRowByCodeDad2(dad2));
            if (snapshot == null) return;
            Offer previous = load(dad2);
            Offer offer = snapshot.forCheck(previous, userAction);
            if (offer == null) return;
            if (offer != previous || !userAction) save(offer);
            MAIN.post(() -> {
                if (userId == Globals.getCurrentUserId()) resume(dad2);
            });
        } catch (Exception e) { log(dad2, "enqueue failed: " + e); }
    }

    public static boolean matches(Offer offer, WpDataDB visit) {
        return offer != null && offer.sameVisit(Offer.fromFinishedVisit(Globals.getCurrentUserId(), visit));
    }

    private static boolean hasAchievement(Offer offer) {
        for (AchievementsSDB achievement : RoomManager.SQL_DB.achievementsDao().getByDad2(offer.dad2)) {
            // Unsynced local achievements do not yet have userId; dad2 already scopes the visit.
            if (Integer.valueOf(OvertimeOfferPolicy.ACHIEVEMENT_THEME).equals(achievement.themeId)) return true;
        }
        return false;
    }

    public static void resume(long dad2) {
        try {
            Offer offer = load(dad2);
            if (offer == null || "done".equals(offer.status)) return;
            WpDataDB visit = RealmManager.getWorkPlanRowByCodeDad2(dad2);
            if (!matches(offer, visit)) { skip(offer, "visit_changed"); return; }
            if (offer.themeId == OvertimeOfferPolicy.SUPPR_THEME) { skip(offer, "suppr"); return; }
            if (hasAchievement(offer)) { skip(offer, "achievement_exists"); return; }
            BigDecimal plan = eligiblePlan(offer, visit);
            if (plan == null) return;
            if ("ready".equals(offer.status) && matchesEvaluatedPlan(offer, plan)) {
                if (OvertimeOfferPolicy.exceedsPlan(offer.end - offer.start, plan,
                        overtimePercent(offer, offer.baselineSeconds))) {
                    ReportConductUi.showOvertimeOffer(dad2);
                } else skip(offer, "plan_threshold_not_exceeded");
                return;
            }
            if (offer.isPlanned()) {
                evaluated(offer, plan, plan);
                return;
            }
            if (offer.clientId == null || offer.clientId.isEmpty() || offer.addrId <= 0 || offer.themeId <= 0) {
                skip(offer, "missing_request_parameters"); return;
            }
            if ("ready".equals(offer.status)) {
                // A saved offer without a matching plan may still contain the old duration units.
                offer.status = "pending";
                offer.planSeconds = null;
                offer.baselineSeconds = null;
                save(offer);
            }
            String requestKey = key(offer.userId, dad2);
            if (!REQUESTS.add(requestKey)) return;
            try {
                RetrofitBuilder.getSilentRetrofitInterface().GET_AVERAGE_WORK_TIME(
                        OvertimeOfferPolicy.averageRequest(offer.clientId, offer.addrId, offer.themeId, dad2))
                        .enqueue(new Callback<JsonObject>() {
                            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                                MAIN.post(() -> {
                                    REQUESTS.remove(requestKey);
                                    complete(offer, response.isSuccessful()
                                            ? OvertimeOfferPolicy.averageSeconds(response.body()) : null);
                                });
                            }
                            @Override public void onFailure(Call<JsonObject> call, Throwable error) {
                                MAIN.post(() -> {
                                    REQUESTS.remove(requestKey);
                                    log(dad2, "avg_time failed: " + error);
                                    complete(offer, null);
                                });
                            }
                        });
            } catch (Exception e) { REQUESTS.remove(requestKey); throw e; }
        } catch (Exception e) { log(dad2, "evaluation failed: " + e); }
    }

    private static BigDecimal eligiblePlan(Offer offer, WpDataDB visit) {
        BigDecimal plan = OvertimeOfferPolicy.plannedSeconds(visit.getDuration_plan());
        if (plan == null) {
            skip(offer, "invalid_plan");
            return null;
        }
        long actual = offer.end - offer.start;
        // The server response selects the exact threshold; do not filter out a possible 10% case.
        int precheckPercent = offer.isPlanned() ? OvertimeOfferPolicy.DEFAULT_OVERTIME_PERCENT
                : OvertimeOfferPolicy.MIN_OVERTIME_PERCENT;
        log(offer.dad2, "actualSeconds=" + actual + ", planSeconds=" + plan + ", precheckPercent=" + precheckPercent);
        if (!OvertimeOfferPolicy.exceedsPlan(actual, plan, precheckPercent)) {
            skip(offer, "plan_threshold_not_exceeded");
            return null;
        }
        return plan;
    }

    private static void complete(Offer offer, BigDecimal average) {
        try {
            // Login/visit changes while the request is in flight must not affect another visit.
            if (offer.userId != Globals.getCurrentUserId()) return;
            Offer current = load(offer.dad2);
            if (current == null || !"pending".equals(current.status)) return;
            if (!offer.sameVisit(current)) {
                // A newer visit snapshot shared the in-flight request slot. Evaluate it with its own average.
                resume(current.dad2);
                return;
            }
            WpDataDB visit = RealmManager.getWorkPlanRowByCodeDad2(current.dad2);
            if (!matches(current, visit)) {
                skip(current, "visit_changed_during_request"); return;
            }
            if (hasAchievement(current)) { skip(current, "achievement_exists"); return; }
            BigDecimal plan = eligiblePlan(current, visit);
            if (plan != null) evaluated(current, plan, average);
        } catch (Exception e) { log(offer.dad2, "response failed: " + e); }
    }

    private static void evaluated(Offer offer, BigDecimal plan, BigDecimal baseline) {
        if (baseline == null) { skip(offer, "average_unavailable"); return; }
        int overtimePercent = overtimePercent(offer, baseline);
        log(offer.dad2, "source=" + (offer.isPlanned() ? "plan" : "server_average")
                + ", planSeconds=" + plan + ", baselineSeconds=" + baseline + ", overtimePercent=" + overtimePercent);
        if (!offer.isPlanned() && !OvertimeOfferPolicy.acceptsAverage(plan, baseline)) {
            skip(offer, "average_too_short_for_plan"); return;
        }
        if (!OvertimeOfferPolicy.exceedsPlan(offer.end - offer.start, plan, overtimePercent)) {
            skip(offer, "plan_threshold_not_exceeded"); return;
        }
        offer.planSeconds = plan;
        offer.baselineSeconds = baseline;
        offer.status = "ready";
        save(offer);
        ReportConductUi.showOvertimeOffer(offer.dad2);
    }

    private static int overtimePercent(Offer offer, BigDecimal baseline) {
        return offer.isPlanned() ? OvertimeOfferPolicy.DEFAULT_OVERTIME_PERCENT
                : OvertimeOfferPolicy.overtimePercentForAverage(baseline);
    }

    private static boolean matchesEvaluatedPlan(Offer offer, BigDecimal plan) {
        return plan != null && offer.planSeconds != null && plan.compareTo(offer.planSeconds) == 0
                && (offer.isPlanned() ? offer.baselineSeconds != null && plan.compareTo(offer.baselineSeconds) == 0
                : OvertimeOfferPolicy.acceptsAverage(plan, offer.baselineSeconds));
    }

    public static boolean isApplicable(Offer offer, WpDataDB visit) {
        if (!matches(offer, visit)) return false;
        BigDecimal plan = OvertimeOfferPolicy.plannedSeconds(visit.getDuration_plan());
        return matchesEvaluatedPlan(offer, plan) && OvertimeOfferPolicy.exceedsPlan(
                offer.end - offer.start, plan, overtimePercent(offer, offer.baselineSeconds));
    }

    public static Offer ready(long dad2) {
        try {
            Offer offer = load(dad2);
            return offer != null && "ready".equals(offer.status)
                    && isApplicable(offer, RealmManager.getWorkPlanRowByCodeDad2(dad2))
                    && !hasAchievement(offer) ? offer : null;
        } catch (Exception e) { log(dad2, "ready failed: " + e); return null; }
    }

    public static String message(Offer offer) {
        BigDecimal actualSeconds = BigDecimal.valueOf(offer.end - offer.start);
        return "Фактическая продолжительность визита: " + OvertimeOfferPolicy.minutes(actualSeconds) + " мин."
                + "<br>Плановая продолжительность: " + OvertimeOfferPolicy.minutes(offer.planSeconds) + " мин."
                + (offer.isPlanned() ? "" : "<br>Средняя продолжительность предыдущих визитов: " + offer.baselineText() + " мин.")
                + "<br>Текущая работа заняла на "
                + OvertimeOfferPolicy.minutes(actualSeconds.subtract(offer.planSeconds)) + " мин. больше плана."
                + "<br>У вас есть возможность получить дополнительную оплату от клиента за эту переработку. " +
                        "Для этого необходимо оформить заявку которая будет передана клиенту на рассмотрение."
                + "<br>Бажаєте оформити заявку на разове підвищення оплати за перепрацювання?";
    }

    static void recordOfferShown(Offer offer) {
        log(offer.dad2, "offer_shown, source=" + (offer.fromWorkEnd ? "work_end" : "visit_action"));
    }

    static void recordOfferChoice(Offer offer, boolean declined) {
        try {
            LogDB event = offer.choiceEvent(System.currentTimeMillis() / 1000L, Globals.session, declined);
            if (event != null) {
                LogRealm.insertOnceForObjectAndTheme(event);
                log(offer.dad2, "offer_choice=" + (declined ? "declined" : "accepted"));
            }
        } catch (Exception e) { log(offer.dad2, "offer choice LogDB write failed: " + e); }
    }

    public static void onAchievementSaved(AchievementsSDB achievement) {
        if (!Integer.valueOf(OvertimeOfferPolicy.ACHIEVEMENT_THEME).equals(achievement.themeId)
                || achievement.codeDad2 == null || achievement.codeDad2 <= 0) return;
        int author = Globals.getCurrentUserId();
        if (author <= 0) return;
        try {
            if (LogRealm.clearOvertimeRefusal(achievement.codeDad2, author)) {
                log(achievement.codeDad2, "offer_refusal_cleared_after_request_saved");
            }
        } catch (Exception e) { log(achievement.codeDad2, "offer refusal LogDB update failed: " + e); }
    }

    public static void dismiss(Offer offer) {
        try {
            Offer current = load(offer.dad2);
            if (!offer.sameVisit(current) || !"ready".equals(current.status)) return;
            current.status = "done";
            save(current);
            log(offer.dad2, "offer_closed");
        }
        catch (Exception e) { log(offer.dad2, "dismiss failed: " + e); }
    }

    public static void open(Activity activity, Offer offer) {
        try {
            Offer current = ready(offer.dad2);
            if (!offer.sameVisit(current)) return;
            Intent intent = new Intent(activity, FeaturesActivity.class);
            intent.putExtra("viewModel", AchievementsSDBViewModel.class.getCanonicalName());
            intent.putExtra("contextUI", "ACHIEVEMENT");
            intent.putExtra("modeUI", "DEFAULT");
            intent.putExtra("dataJson", GSON.toJson(offer.dad2));
            intent.putExtra("title", "Досягнення");
            intent.putExtra("one_time_payment_increase", true);
            intent.putExtra(EXTRA_OFFER, GSON.toJson(current));
            // Keep the visit activity underneath the achievement and its two dialogs.
            activity.startActivity(intent);
            dismiss(current);
        } catch (Exception e) { log(offer.dad2, "open failed: " + e); }
    }
}
