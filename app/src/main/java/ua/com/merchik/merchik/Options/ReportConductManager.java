package ua.com.merchik.merchik.Options;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.ServerExchange.Exchange;
import ua.com.merchik.merchik.ServerExchange.VisitUploadSync;
import ua.com.merchik.merchik.ServerExchange.ReportConductRecovery;
import ua.com.merchik.merchik.Utils.TrustedTime;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.data.TestJsonUpload.StratEndWork.StartEndData;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.WpDataRealm;
import ua.com.merchik.merchik.database.realm.tables.WpWorkTimes;

public final class ReportConductManager {
    private static final String TAG = "ReportConduct";
    private static final Gson GSON = new Gson();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Set<String> IN_FLIGHT = new HashSet<>();
    private static final long RETRY_MS = 60_000L;

    private ReportConductManager() { }

    private static SharedPreferences prefs() {
        return MyApplication.getAppContext().getSharedPreferences("report_conduct", Context.MODE_PRIVATE);
    }

    private static String key(int userId, long dad2) {
        return userId + ":" + dad2;
    }

    private static String acceptedKey(int userId, long dad2) {
        return "accepted:" + key(userId, dad2);
    }

    public static ReportConductState get(long dad2) {
        return get(Globals.getCurrentUserId(), dad2);
    }

    public static boolean isAwaitingServer(long dad2) {
        ReportConductState state = get(dad2);
        return state != null && (state.stage == ReportConductState.Stage.READY
                || state.stage == ReportConductState.Stage.FINALIZING_WORK_END
                || state.stage == ReportConductState.Stage.ACCEPTED);
    }

    private static ReportConductState get(int userId, long dad2) {
        String json = prefs().getString(key(userId, dad2), null);
        if (json == null) return null;
        try {
            return GSON.fromJson(json, ReportConductState.class);
        } catch (RuntimeException e) {
            log("ERROR", dad2, "invalid saved state: " + e);
            return null;
        }
    }

    private static void save(ReportConductState state) {
        // Persist before sending: process death must not discard an approved command.
        SharedPreferences.Editor editor = prefs().edit()
                .putString(key(state.userId, state.dad2), GSON.toJson(state));
        // Keep delivery history even when a later decision dialog is cancelled.
        if (state.stage == ReportConductState.Stage.ACCEPTED || state.repeatConduct) {
            editor.putBoolean(acceptedKey(state.userId, state.dad2), true);
        }
        if (!editor.commit()) {
            throw new IllegalStateException("Cannot persist report conduct state");
        }
    }

    public static boolean begin(long dad2) {
        return begin(dad2, false, null);
    }

    public static boolean begin(long dad2, boolean requestWorkEnd, Long requestedEnd) {
        ReportConductState previous = get(dad2);
        if (previous != null && (previous.stage == ReportConductState.Stage.READY
                || previous.stage == ReportConductState.Stage.FINALIZING_WORK_END)) {
            flushPending();
            return false;
        }
        int userId = Globals.getCurrentUserId();
        if (userId <= 0 || dad2 <= 0) throw new IllegalStateException("Missing user or visit");
        ReportConductState state = !requestWorkEnd && previous != null
                && previous.awaitingDecision() && previous.workEndRequested ? previous : new ReportConductState();
        state.userId = userId;
        state.dad2 = dad2;
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        state.repeatConduct = prefs().getBoolean(acceptedKey(userId, dad2), false)
                || (previous != null && (previous.repeatConduct || previous.stage == ReportConductState.Stage.ACCEPTED))
                || (wp != null && (wp.getSetStatus() == 1 || wp.getStatus() == 1));
        if (requestWorkEnd) {
            if (!WpWorkTimes.valid(wp)) throw new IllegalStateException("Invalid visit work-time pairs");
            if (wp == null || wp.getVisit_end_dt() != 0 || wp.getClient_end_dt() != 0) {
                throw new IllegalStateException("Visit is missing or already finished");
            }
            state.requestWorkEnd(wp.getVisit_start_dt(), wp.getClient_start_dt(), requestedEnd);
        }
        state.stage = ReportConductState.Stage.WAITING_CHECK;
        save(state);
        log("INFO", dad2, "WAITING_CHECK, workEndRequested=" + state.workEndRequested
                + ", requestedEnd=" + state.requestedWorkEnd);
        return true;
    }

    public static void awaitingConfirmation(long dad2) {
        ReportConductState state = get(dad2);
        if (state != null && state.awaitingDecision()) {
            state.stage = ReportConductState.Stage.WAITING_CONFIRMATION;
            save(state);
            log("INFO", dad2, "WAITING_CONFIRMATION");
        }
    }

    public static void cancelDecision(long dad2) {
        ReportConductState state = get(dad2);
        if (state != null && state.awaitingDecision()) {
            if (!prefs().edit().remove(key(state.userId, dad2)).commit()) {
                log("ERROR", dad2, "Could not clear dismissed decision");
            }
            log("INFO", dad2, "decision dismissed; no command authorized");
        }
    }

    public static void approve(long dad2) {
        ReportConductState state = get(dad2);
        if (state == null || !state.awaitingDecision()) {
            throw new IllegalStateException("Conduct decision is no longer active");
        }
        if (state.workEndRequested) {
            finishWorkEnd(dad2, true);
            return;
        }
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        if (wp == null) throw new IllegalStateException("Visit is no longer available");
        if (!WpWorkTimes.valid(wp)) throw new IllegalStateException("Invalid visit work-time pairs");
        state.visitStart = wp.getVisit_start_dt();
        state.visitEnd = wp.getVisit_end_dt();
        state.clientStart = wp.getClient_start_dt();
        state.clientEnd = wp.getClient_end_dt();
        state.workDataUploaded = !wp.startUpdate;
        state.approve();
        state.approvedAtSeconds = TrustedTime.nowServerSecOrLocalSec();
        state.visitUploadRequired = true;
        save(state);
        requestVisitUpload(dad2);
        log("INFO", dad2, "READY: command saved");
    }

    public static void finishWorkEnd(long dad2, boolean conductAfterWorkEnd) {
        ReportConductState state = get(dad2);
        if (state == null || !state.awaitingDecision() || !state.workEndRequested) {
            throw new IllegalStateException("Work-end decision is no longer active");
        }
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        finishWorkEnd(state, wp, conductAfterWorkEnd, false);
    }

    public static boolean canFinishWithoutConduct(WpDataDB wp) {
        return wp != null && ReportConductState.canFinishWithoutConduct(wp.getVisit_end_dt(),
                wp.getClient_end_dt(), wp.getFot_user_id(), wp.getDot_user_id());
    }

    public static void finishWorkEndWithoutConduct(long dad2, Long requestedEnd) {
        ReportConductState state = get(dad2);
        if (state == null || !state.awaitingDecision()) {
            throw new IllegalStateException("Work-end decision is no longer active");
        }
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        if (!canFinishWithoutConduct(wp) || !WpWorkTimes.valid(wp)) {
            throw new IllegalStateException("Visit cannot be finished without conduct");
        }
        if (!state.workEndRequested) {
            state.requestWorkEnd(wp.getVisit_start_dt(), wp.getClient_start_dt(), requestedEnd);
        }
        finishWorkEnd(state, wp, false, true);
    }

    private static void finishWorkEnd(ReportConductState state, WpDataDB wp,
                                      boolean conductAfterWorkEnd, boolean withoutConduct) {
        long dad2 = state.dad2;
        if (wp == null || !state.matchesUnfinishedWork(wp.getVisit_start_dt(), wp.getVisit_end_dt(),
                wp.getClient_start_dt(), wp.getClient_end_dt())) {
            cancelDecision(dad2);
            throw new IllegalStateException("Visit changed; repeat the work-end check");
        }
        // Journal consent first: Realm and SharedPreferences cannot share a transaction.
        if (withoutConduct) state.prepareWorkEndWithoutConduct(System.currentTimeMillis() / 1000);
        else state.prepareWorkEnd(System.currentTimeMillis() / 1000, conductAfterWorkEnd);
        save(state);
        log("INFO", dad2, "FINALIZING_WORK_END: consent saved, end=" + state.visitEnd
                + ", conduct=" + conductAfterWorkEnd + ", withoutConduct=" + withoutConduct);
        if (!commitWorkEnd(state)) throw new IllegalStateException("Visit changed before work-end commit");
    }

    private static boolean commitWorkEnd(ReportConductState state) {
        if (!ReportWorkEndPersistence.save(RealmManager.INSTANCE, state, System.currentTimeMillis() / 1000)) {
            state.complete(false, "Дані відвідування змінилися. Повторіть завершення роботи.");
            state.workEndRequested = false;
            save(state);
            log("ERROR", state.dad2, "Work-end commit rejected: visit missing or work times changed");
            return false;
        }
        OvertimeOfferManager.workEndSaved(state.dad2);
        state.workEndSaved();
        if (state.stage == ReportConductState.Stage.READY) state.approvedAtSeconds = TrustedTime.nowServerSecOrLocalSec();
        state.visitUploadRequired = true;
        save(state);
        requestVisitUpload(state.dad2);
        log("INFO", state.dad2, "WORK_END_SAVED: end=" + state.visitEnd);
        if (state.stage == ReportConductState.Stage.FINISHED_WITHOUT_CONDUCT) {
            log("INFO", state.dad2, "FINISHED_WITHOUT_CONDUCT: no command authorized");
        }
        if (state.stage == ReportConductState.Stage.READY) log("INFO", state.dad2, "READY: command saved");
        ReportConductUi.workEndSaved(state.dad2);
        return true;
    }

    private static void requestVisitUpload(long dad2) {
        try {
            VisitUploadSync.request(dad2);
        } catch (Exception error) {
            // The durable visitUploadRequired intent will retry; work end is already committed.
            log("ERROR", dad2, "Upload preparation kept pending: " + error.getClass().getSimpleName());
        }
    }

    public static void workDataUploaded(int userId, List<StartEndData> snapshot) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            MAIN.post(() -> workDataUploaded(userId, snapshot));
            return;
        }
        for (StartEndData sent : snapshot) {
            try {
                ReportConductState state = get(userId, Long.parseLong(sent.code_dad2));
                if (state == null || state.stage != ReportConductState.Stage.READY || state.workDataUploaded) continue;
                if (String.valueOf(state.visitStart).equals(sent.visit_start_dt)
                        && String.valueOf(state.visitEnd).equals(sent.visit_end_dt)
                        && String.valueOf(state.clientStart).equals(sent.client_start_dt)
                        && String.valueOf(state.clientEnd).equals(sent.client_end_dt)) {
                    state.workDataUploaded = true;
                    save(state);
                    log("INFO", state.dad2, "work-time upload succeeded");
                }
            } catch (Exception e) {
                Globals.writeToMLOG("ERROR", TAG + "/workDataUploaded", e.toString());
            }
        }
    }

    public static void resultShown(long dad2, String revision) {
        try {
            ReportConductState state = get(dad2);
            if (state != null && state.resultPending && revision.equals(state.revision)) {
                state.resultPending = false;
                save(state);
            }
        } catch (Exception e) {
            log("ERROR", dad2, "saving result acknowledgement: " + e);
        }
    }

    public static ReportConductState onChatConductFailure(long dad2, long messageTime) {
        ReportConductState state = get(dad2);
        if (state == null || state.predatesApproval(messageTime)) return state;
        boolean rejected = state.rejectFromChat(messageTime);
        // Retry persistence even when a previous failed commit changed the in-memory preferences.
        save(state);
        if (rejected) {
            log("INFO", dad2, "Chat conduct failure: old command retry stopped; upload only");
        }
        return state;
    }

    public static void flushPending() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            MAIN.post(ReportConductManager::flushPending);
            return;
        }
        int userId = Globals.getCurrentUserId();
        if (userId <= 0) return;
        // resume() drains the chat recovery inbox before checking the upload queue.
        VisitUploadSync.resume();
        for (Map.Entry<String, ?> entry : new ArrayList<>(prefs().getAll().entrySet())) {
            if (!entry.getKey().startsWith(userId + ":") || !(entry.getValue() instanceof String)) continue;
            try {
                ReportConductState state = GSON.fromJson((String) entry.getValue(), ReportConductState.class);
                if (state == null || state.userId != userId) continue;
                if (state.stage == ReportConductState.Stage.FINALIZING_WORK_END) {
                    if (!commitWorkEnd(state)) ReportConductUi.showResult(state.dad2);
                }
                if (state.visitUploadRequired) VisitUploadSync.ensureRequested(state.dad2);
                if (!state.canSend(System.currentTimeMillis())) continue;
                String key = key(userId, state.dad2);
                if (IN_FLIGHT.contains(key)) continue;
                WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(state.dad2);
                if (wp == null) continue;
                if (ReportConductRecovery.blocksConduct(wp)) continue;
                // An approved repeat must reach the server even if the report is already conducted.
                if (wp.getStatus() == 1) state.repeatConduct = true;
                if (!WpWorkTimes.valid(wp) || !state.matchesWorkTimes(wp.getVisit_start_dt(), wp.getVisit_end_dt(),
                        wp.getClient_start_dt(), wp.getClient_end_dt())) {
                    state.stage = ReportConductState.Stage.WAITING_CHECK;
                    save(state);
                    log("INFO", state.dad2, "work times changed; recheck required");
                    continue;
                }
                if (!VisitUploadSync.ready(state.dad2)) {
                    VisitUploadSync.ensureRequested(state.dad2);
                    continue;
                }
                state.retryAfter = System.currentTimeMillis() + RETRY_MS;
                save(state);
                IN_FLIGHT.add(key);
                log("INFO", state.dad2, "SEND document_complete");
                try {
                    Exchange.conductingOnServerWpData(state.dad2, new Exchange.ConductCallback() {
                        @Override public void onAccepted(String notice) { finish(state, true, false, notice); }
                        @Override public void onRejected(String error) { finish(state, false, false, error); }
                        @Override public void onRetry(String error) { finish(state, false, true, error); }
                    });
                } catch (Exception e) {
                    finish(state, false, true, e.toString());
                }
            } catch (Exception e) {
                Globals.writeToMLOG("ERROR", TAG + "/flush", e.toString());
            }
        }
    }

    /** Final network-boundary check; a direct legacy call cannot bypass the upload queue. */
    public static boolean isDispatchAllowed(long dad2) {
        if (Looper.myLooper() != Looper.getMainLooper()) return false;
        int userId = Globals.getCurrentUserId();
        if (userId <= 0 || dad2 <= 0 || !IN_FLIGHT.contains(key(userId, dad2))) return false;
        ReportConductState state = get(userId, dad2);
        if (state == null || state.userId != userId || state.dad2 != dad2
                || state.stage != ReportConductState.Stage.READY) return false;
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(dad2);
        return WpWorkTimes.valid(wp)
                && state.matchesWorkTimes(wp.getVisit_start_dt(), wp.getVisit_end_dt(),
                        wp.getClient_start_dt(), wp.getClient_end_dt())
                && !ReportConductRecovery.blocksConduct(wp)
                && VisitUploadSync.ready(dad2);
    }

    private static void finish(ReportConductState sent, boolean accepted, boolean retry, String message) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            MAIN.post(() -> finish(sent, accepted, retry, message));
            return;
        }
        IN_FLIGHT.remove(key(sent.userId, sent.dad2));
        try {
            ReportConductState current = get(sent.userId, sent.dad2);
            if (current == null || !sent.revision.equals(current.revision)) return;
            if (retry) {
                current.retryAfter = System.currentTimeMillis() + RETRY_MS;
                current.message = message;
            } else {
                current.completeFromServer(accepted, accepted ? current.acceptedMessage() : message);
            }
            save(current);
            log(retry || !accepted ? "ERROR" : "INFO", sent.dad2,
                    (retry ? "RETRY" : current.stage.name()) + ": " + message);
            if (!retry && sent.userId == Globals.getCurrentUserId()) ReportConductUi.showResult(sent.dad2);
        } catch (Exception e) {
            log("ERROR", sent.dad2, "saving response: " + e);
        }
    }

    public static void log(String level, long dad2, String message) {
        Globals.writeToMLOG(level, TAG, "dad2=" + dad2 + ", " + message);
    }
}
