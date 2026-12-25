package ua.com.merchik.merchik.Options;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Objects;

import io.reactivex.rxjava3.core.Single;
import io.realm.RealmChangeListener;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.OvertimeOfferManager.Offer;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.RealmManager;

import static ua.com.merchik.merchik.Options.OvertimeOfferPolicy.ACHIEVEMENT_THEME;
import static ua.com.merchik.merchik.Options.OvertimeOfferPolicy.TEST_PREFIX;
import static ua.com.merchik.merchik.database.realm.RealmManager.INSTANCE;

/** Debug button only. The ordinary log queue owns the upload and its acknowledgement. */
public final class OvertimeLogProbe {
    public static final String TAG = "LOG_TEST_1378";

    private OvertimeLogProbe() {}

    static LogDB testEvent(Iterable<WpDataDB> visits, int user, long now, String session) {
        Offer latest = null;
        Offer overtime = null;
        for (WpDataDB visit : visits) {
            if (visit.getUser_id() != user || visit.getAddr_id() <= 0
                    || visit.getClient_id() == null || visit.getClient_id().isEmpty()) continue;
            Offer candidate = Offer.fromFinishedVisit(user, visit);
            if (candidate == null) continue;
            candidate.planSeconds = OvertimeOfferPolicy.plannedSeconds(visit.getDuration_plan());
            if (candidate.planSeconds == null) continue;
            if (latest == null || candidate.end > latest.end) latest = candidate;
            if ((overtime == null || candidate.end > overtime.end)
                    && OvertimeOfferPolicy.exceedsPlan(candidate.end - candidate.start, candidate.planSeconds, 0)) {
                overtime = candidate;
            }
        }
        Offer best = overtime == null ? latest : overtime;
        if (best == null) return null;
        best.status = "ready";
        LogDB event = best.choiceEvent(now, session, false);
        event.setComments(TEST_PREFIX + event.getComments());
        return event;
    }

    public static Single<LogDB> enqueue(int user, String session) {
        return Single.create(emitter -> {
            LogDB pending = INSTANCE.where(LogDB.class).equalTo("tp", ACHIEVEMENT_THEME)
                    .equalTo("author", user).isNull("dt").beginsWith("comments", TEST_PREFIX).findFirst();
            if (pending == null) {
                LogDB event = testEvent(INSTANCE.where(WpDataDB.class).equalTo("user_id", user)
                        .beginGroup().greaterThan("visit_end_dt", 0L).or().greaterThan("client_end_dt", 0L)
                        .endGroup().findAll(), user, System.currentTimeMillis() / 1000L, session);
                if (event == null) {
                    emitter.onError(new IllegalStateException("Немає завершених візитів із планом і фактом."));
                    return;
                }
                INSTANCE.executeTransaction(realm -> {
                    event.setId(RealmManager.getLastIdLogDB() + 1);
                    realm.insert(event);
                });
                pending = INSTANCE.where(LogDB.class).equalTo("id", event.getId()).findFirst();
            }
            LogDB row = pending;
            Globals.writeToMLOG("INFO", TAG + "/QUEUED", "element_id=" + row.getId()
                    + " code_dad2=" + row.getCode_dad2() + " obj_id2=" + row.getObj_id2()
                    + " comments=" + row.getComments());
            RealmChangeListener<LogDB> listener = current -> {
                if (current.isValid() && current.getDt() != null) emitter.onSuccess(INSTANCE.copyFromRealm(current));
            };
            row.addChangeListener(listener);
            emitter.setCancellable(() -> {
                if (row.isValid()) row.removeChangeListener(listener);
            });
        });
    }

    private static String field(JsonObject row, String name) {
        JsonElement value = row.get(name);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    public static String verify(JsonObject body, LogDB sent) {
        if (!"true".equals(field(body, "state")) || !body.has("list") || !body.get("list").isJsonArray()) {
            return "log/list: немає списку, state=" + field(body, "state");
        }
        for (JsonElement item : body.getAsJsonArray("list")) {
            if (!item.isJsonObject()) continue;
            JsonObject row = item.getAsJsonObject();
            if (!String.valueOf(ACHIEVEMENT_THEME).equals(field(row, "tp"))
                    || !String.valueOf(sent.getDt_action()).equals(field(row, "dt_action"))) continue;
            String code = field(row, "code_dad2");
            String obj = field(row, "obj_id");
            if (!sent.getCode_dad2().equals(code) && !sent.getCode_dad2().equals(obj)
                    && !sent.getComments().equals(field(row, "comments"))) continue;
            String author = field(row, row.has("user_id") ? "user_id" : "author");
            String id = field(row, row.has("ID") ? "ID" : "id");
            return "log/list: ID=" + id + ", code_dad2=" + code + ", obj_id=" + obj
                    + ", obj_id2=" + field(row, "obj_id2") + ", user_id=" + author
                    + ", client_id=" + field(row, "client_id") + ", addr_id=" + field(row, "addr_id")
                    + ", comments_match=" + Objects.equals(sent.getComments(), field(row, "comments"));
        }
        return "log/list: тестового запису ще немає у відповіді.";
    }
}
