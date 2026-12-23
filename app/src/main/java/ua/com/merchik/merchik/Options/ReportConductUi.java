package ua.com.merchik.merchik.Options;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.Map;

import kotlin.Unit;
import ua.com.merchik.merchik.Activities.DetailedReportActivity.DetailedReportActivity;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.dialogs.DialogData;
import ua.com.merchik.merchik.dialogs.features.DialogDismissListener;
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder;
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus;
import ua.com.merchik.merchik.features.main.tar.TarCommentNotices;

/** Owns only visible UI; durable decisions and requests live in ReportConductManager. */
public final class ReportConductUi {
    private static final Map<Activity, Session> SESSIONS = new HashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final class Session {
        long dad2;
        int userId;
        String revision;
        Runnable dismiss;
        Object dialogToken;
        LifecycleEventObserver observer;
        boolean conducting;
        boolean resultShowing;
        boolean overtimeShowing;
        MessageDialogBuilder workEndNotice;
        Runnable onWorkEndSaved;

        void closeWorkEndNotice() {
            if (workEndNotice != null) workEndNotice.dismiss();
        }
    }

    private ReportConductUi() { }

    public static Activity activity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) return (Activity) context;
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    public static boolean canShow(Context context) {
        Activity activity = activity(context);
        return activity instanceof LifecycleOwner && !activity.isFinishing() && !activity.isDestroyed()
                && ((LifecycleOwner) activity).getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED);
    }

    public static void resume(Activity activity, long dad2) {
        if (!canShow(activity)) return;
        ReportConductManager.flushPending();
        Session session = register(activity, dad2);
        showResult(dad2);
        ReportConductState state = ReportConductManager.get(dad2);
        if (!session.conducting && state != null && state.awaitingDecision()) {
            Options.resumePendingConduct(activity, dad2);
        }
        ReportConductManager.flushPending();
        OvertimeOfferManager.resume(dad2);
        TarCommentNotices.checkReport(activity, dad2);
    }

    public static boolean begin(Context context, long dad2) {
        return begin(context, dad2, false, null, null);
    }

    public static boolean begin(Context context, long dad2, boolean requestWorkEnd,
                                Long requestedEnd, Runnable onWorkEndSaved) {
        Activity activity = activity(context);
        Session session = SESSIONS.get(activity);
        if (session != null && (session.conducting || session.resultShowing || session.overtimeShowing)) return false;
        if (!ReportConductManager.begin(dad2, requestWorkEnd, requestedEnd)) {
            if (TarCommentNotices.checkReport(activity, dad2)) return false;
            Toast.makeText(context, "Команда вже збережена та очікує передачі на сервер.", Toast.LENGTH_LONG).show();
            return false;
        }
        if (!canShow(context)) {
            ReportConductManager.log("INFO", dad2, "UI deferred until visit resumes");
            return false;
        }
        session = register(activity, dad2);
        session.conducting = true;
        session.revision = ReportConductManager.get(dad2).revision;
        session.onWorkEndSaved = onWorkEndSaved;
        return true;
    }

    private static Session register(Activity activity, long dad2) {
        Session current = SESSIONS.get(activity);
        if (current != null && current.dad2 == dad2 && current.userId == Globals.getCurrentUserId()) return current;
        if (current != null) stop(activity);
        Session session = new Session();
        session.dad2 = dad2;
        session.userId = Globals.getCurrentUserId();
        session.observer = (owner, event) -> {
            if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_DESTROY) stop(activity);
        };
        SESSIONS.put(activity, session);
        ((LifecycleOwner) activity).getLifecycle().addObserver(session.observer);
        return session;
    }

    private static void stop(Activity activity) {
        Session session = SESSIONS.remove(activity);
        if (session == null) return;
        ((LifecycleOwner) activity).getLifecycle().removeObserver(session.observer);
        // Remove ownership before dismissing, so lifecycle changes do not cancel the decision.
        session.closeWorkEndNotice();
        if (session.dismiss != null) session.dismiss.run();
        if (session.conducting) ReportConductManager.log("INFO", session.dad2, "UI stopped; decision retained");
    }

    public static boolean canSubmit(Context context, long dad2) {
        Session session = SESSIONS.get(activity(context));
        ReportConductState state = ReportConductManager.get(dad2);
        return canShow(context) && session != null && session.dad2 == dad2
                && session.userId == Globals.getCurrentUserId() && session.conducting
                && state != null && state.awaitingDecision() && state.revision.equals(session.revision);
    }

    public static void workEndSaved(long dad2) {
        ReportConductState state = ReportConductManager.get(dad2);
        for (Map.Entry<Activity, Session> entry : new ArrayList<>(SESSIONS.entrySet())) {
            Session session = entry.getValue();
            if (session.dad2 != dad2 || session.userId != Globals.getCurrentUserId()) continue;
            Runnable callback = session.onWorkEndSaved;
            session.onWorkEndSaved = null;
            if (canShow(entry.getKey())) {
                try {
                    if (callback != null) callback.run();
                    // A resumed decision no longer has the original option-click callback.
                    if (entry.getKey() instanceof DetailedReportActivity) {
                        ((DetailedReportActivity) entry.getKey()).refreshAdapterFragmentB();
                    }
                } catch (Exception e) { ReportConductManager.log("ERROR", dad2, "work-end UI refresh: " + e); }
            }
            if (state != null && (state.stage == ReportConductState.Stage.READY
                    || state.stage == ReportConductState.Stage.FINISHED_WITHOUT_CONDUCT)) {
                closeApprovedDialog(entry.getKey());
            }
        }
    }

    public static void show(Context context, long dad2, DialogData dialog) {
        Session session = SESSIONS.get(activity(context));
        if (session == null || !canShow(context)) return;
        Object token = new Object();
        session.dialogToken = token;
        session.dismiss = dialog::dismiss;
        dialog.setOnDismissAction(() -> dismissed(context, dad2, session, token));
        dialog.show();
        ReportConductManager.log("INFO", dad2, "decision dialog shown");
    }

    public static void show(Context context, long dad2, MessageDialogBuilder dialog) {
        Session session = SESSIONS.get(activity(context));
        if (session == null || !canShow(context)) return;
        Object token = new Object();
        session.dialogToken = token;
        session.dismiss = dialog::dismiss;
        dialog.setOnDismissListener((DialogDismissListener) () -> dismissed(context, dad2, session, token));
        dialog.show();
        ReportConductManager.log("INFO", dad2, "photo upload confirmation shown");
    }

    private static void dismissed(Context context, long dad2, Session expected, Object token) {
        if (SESSIONS.get(activity(context)) != expected || expected.dialogToken != token
                || expected.userId != Globals.getCurrentUserId()) return;
        expected.dismiss = null;
        expected.dialogToken = null;
        expected.conducting = false;
        expected.onWorkEndSaved = null;
        ReportConductState state = ReportConductManager.get(dad2);
        if (canShow(context) && state != null && state.revision.equals(expected.revision)) {
            ReportConductManager.cancelDecision(dad2);
        }
        deferOvertimeOffer(dad2);
    }

    public static void release(Context context) {
        Session session = SESSIONS.get(activity(context));
        if (session != null) {
            session.conducting = false;
            deferOvertimeOffer(session.dad2);
        }
    }

    public static void closeApprovedDialog(Context context) {
        Session session = SESSIONS.get(activity(context));
        if (session == null) return;
        session.conducting = false;
        Runnable dismiss = session.dismiss;
        session.dismiss = null;
        session.dialogToken = null;
        if (dismiss != null) dismiss.run();
        deferOvertimeOffer(session.dad2);
        TarCommentNotices.checkReport(activity(context), session.dad2);
    }

    private static void deferOvertimeOffer(long dad2) {
        MAIN.post(() -> showOvertimeOffer(dad2));
    }

    static void workAlreadyFinished(Context context, long dad2, boolean userAction) {
        if (!canShow(context)) return;
        Activity activity = activity(context);
        Session session = register(activity, dad2);
        if (userAction) OvertimeOfferManager.onVisitAction(dad2);
        if (session.conducting || session.dialogToken != null || session.workEndNotice != null) return;
        MessageDialogBuilder notice = new MessageDialogBuilder(activity)
                .setTitle(context.getString(R.string.your_click))
                .setSubTitle(context.getString(R.string.end_work))
                .setStatus(DialogStatus.ALERT)
                .setMessage("Работа вже завершена")
                .setOnConfirmAction(() -> Unit.INSTANCE);
        session.workEndNotice = notice;
        notice.setOnDismissListener((DialogDismissListener) () -> session.workEndNotice = null);
        notice.show();
    }

    public static void showOvertimeOffer(long dad2) {
        try { showOvertimeOfferNow(dad2); }
        catch (Exception e) { ReportConductManager.log("ERROR", dad2, "overtime UI: " + e); }
    }

    private static void showOvertimeOfferNow(long dad2) {
        OvertimeOfferManager.Offer offer = OvertimeOfferManager.ready(dad2);
        if (offer == null) return;
        ReportConductState state = ReportConductManager.get(dad2);
        if (state != null && (state.awaitingDecision() || state.resultPending)) return;
        for (Session session : SESSIONS.values()) {
            if (session.dad2 == dad2 && session.userId == Globals.getCurrentUserId()
                    && session.overtimeShowing) return;
        }
        for (Map.Entry<Activity, Session> entry : SESSIONS.entrySet()) {
            Activity activity = entry.getKey();
            Session session = entry.getValue();
            if (session.dad2 != dad2 || session.userId != Globals.getCurrentUserId()
                    || session.conducting || session.resultShowing || session.overtimeShowing
                    || session.dialogToken != null || !canShow(activity)) continue;
            session.closeWorkEndNotice();
            Object token = new Object();
            boolean[] declined = {false};
            MessageDialogBuilder dialog = new MessageDialogBuilder(activity)
                    .setTitle("Перепрацювання")
                    .setStatus(DialogStatus.NORMAL)
                    .setMessage(OvertimeOfferManager.message(offer))
                    .setConfirmButtonFirst(true)
                    .setOnConfirmAction("ТАК", () -> {
                        if (ownsOvertimeDialog(activity, session, token)) {
                            OvertimeOfferManager.recordOfferChoice(offer, false);
                            OvertimeOfferManager.open(activity, offer);
                        }
                        return Unit.INSTANCE;
                    })
                    .setOnCancelAction("НІ", () -> {
                        if (ownsOvertimeDialog(activity, session, token)) {
                            declined[0] = true;
                            OvertimeOfferManager.recordOfferChoice(offer, true);
                        }
                        return Unit.INSTANCE;
                    })
                    .setOnShownListener(() -> {
                        if (ownsOvertimeDialog(activity, session, token)) OvertimeOfferManager.recordOfferShown(offer);
                    });
            session.overtimeShowing = true;
            session.dialogToken = token;
            session.dismiss = dialog::dismiss;
            dialog.setOnDismissListener((DialogDismissListener) () -> {
                if (!ownsOvertimeDialog(activity, session, token)) return;
                OvertimeOfferManager.dismiss(offer);
                if (declined[0] && canShow(activity)) showOvertimeDeclineNotice(activity, session);
                else finishOvertimeDialog(activity, session, token);
            });
            dialog.show();
            return;
        }
    }

    private static boolean ownsOvertimeDialog(Activity activity, Session session, Object token) {
        return SESSIONS.get(activity) == session && session.dialogToken == token
                && session.userId == Globals.getCurrentUserId();
    }

    private static void showOvertimeDeclineNotice(Activity activity, Session session) {
        Object token = new Object();
        MessageDialogBuilder notice = new MessageDialogBuilder(activity)
                .setTitle("Перепрацювання")
                .setStatus(DialogStatus.INFO)
                .setMessage(activity.getString(R.string.overtime_offer_declined_info))
                .setOnConfirmAction(() -> Unit.INSTANCE)
                .setOnDismissListener((DialogDismissListener) () -> finishOvertimeDialog(activity, session, token));
        session.dialogToken = token;
        session.dismiss = notice::dismiss;
        try {
            notice.show();
        } catch (Exception e) {
            ReportConductManager.log("ERROR", session.dad2, "overtime decline notice: " + e);
            finishOvertimeDialog(activity, session, token);
        }
    }

    private static void finishOvertimeDialog(Activity activity, Session session, Object token) {
        if (!ownsOvertimeDialog(activity, session, token)) return;
        session.overtimeShowing = false;
        session.dialogToken = null;
        session.dismiss = null;
        showResult(session.dad2);
    }

    public static void showResult(long dad2) {
        ReportConductState state = ReportConductManager.get(dad2);
        if (state == null || !state.resultPending) return;
        for (Map.Entry<Activity, Session> entry : SESSIONS.entrySet()) {
            Session session = entry.getValue();
            if (session.dad2 != dad2 || session.userId != Globals.getCurrentUserId()
                    || session.conducting || session.resultShowing || session.overtimeShowing
                    || !canShow(entry.getKey())) continue;
            Activity activity = entry.getKey();
            session.closeWorkEndNotice();
            Object token = new Object();
            MessageDialogBuilder dialog = new MessageDialogBuilder(activity)
                    .setTitle("Команда на проведення звіту")
                    .setSubTitle(state.resultSubtitle())
                    .setStatus(state.stage == ReportConductState.Stage.ACCEPTED ? DialogStatus.NORMAL : DialogStatus.ERROR)
                    .setMessage(state.message)
                    .setOnConfirmAction(() -> Unit.INSTANCE);
            dialog.setOnDismissListener((DialogDismissListener) () -> {
                if (SESSIONS.get(activity) != session || session.dialogToken != token
                        || session.userId != Globals.getCurrentUserId()) return;
                session.resultShowing = false;
                session.dismiss = null;
                session.dialogToken = null;
                if (canShow(activity)) ReportConductManager.resultShown(dad2, state.revision);
                deferOvertimeOffer(dad2);
            });
            session.resultShowing = true;
            session.dialogToken = token;
            session.dismiss = dialog::dismiss;
            dialog.show();
            return;
        }
    }
}
