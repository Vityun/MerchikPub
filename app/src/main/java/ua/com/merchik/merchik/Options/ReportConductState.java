package ua.com.merchik.merchik.Options;

import java.util.UUID;
import androidx.annotation.Keep;
import ua.com.merchik.merchik.Utils.WorkTimeRules;

/** Local delivery state, independent of the work-plan upload flag. */
@Keep
public final class ReportConductState {
    @Keep
    public enum Stage { WAITING_CHECK, WAITING_CONFIRMATION, FINALIZING_WORK_END, READY, ACCEPTED, REJECTED, FINISHED_WITHOUT_CONDUCT }

    public int userId;
    public long dad2;
    public String revision = UUID.randomUUID().toString();
    public Stage stage = Stage.WAITING_CHECK;
    public long retryAfter;
    public String message = "";
    public boolean resultPending;
    public boolean serverError;
    public boolean repeatConduct;
    public long visitStart;
    public long visitEnd;
    public long clientStart;
    public long clientEnd;
    public boolean workDataUploaded;
    public boolean visitUploadRequired;
    public boolean workEndRequested;
    public Long requestedWorkEnd;
    public boolean conductAfterWorkEnd;
    public boolean finishWithoutConduct;
    public long approvedAtSeconds;
    // Unlike revision, this survives rejection of the command and late HTTP callbacks.
    public String approvalId;

    public static boolean canFinishWithoutConduct(long visitEnd, long clientEnd, int fotUserId, int dotUserId) {
        return visitEnd == 0 && clientEnd == 0 && (fotUserId > 0 || dotUserId > 0);
    }

    public void requestWorkEnd(long visitStart, long clientStart, Long requestedEnd) {
        if (!WorkTimeRules.consistent(visitStart, clientStart, 0, 0)) {
            throw new IllegalStateException("Inconsistent work start");
        }
        if (visitStart <= 0) throw new IllegalStateException("Work has not started");
        this.visitStart = visitStart;
        this.clientStart = clientStart;
        workEndRequested = true;
        requestedWorkEnd = requestedEnd;
    }

    public boolean matchesUnfinishedWork(long visitStart, long visitEnd, long clientStart, long clientEnd) {
        return workEndRequested && this.visitStart == visitStart && this.clientStart == clientStart
                && visitEnd == 0 && clientEnd == 0;
    }

    public long resolveWorkEnd(long nowSeconds) {
        long end = requestedWorkEnd != null ? requestedWorkEnd : nowSeconds;
        if (WorkTimeRules.seconds(end) != end) throw new IllegalStateException("Work end must be seconds");
        if (end < visitStart || end < clientStart) {
            throw new IllegalStateException("Work end precedes work start");
        }
        return end;
    }

    public void prepareWorkEnd(long nowSeconds, boolean conductAfterWorkEnd) {
        if (!workEndRequested || !awaitingDecision()) {
            throw new IllegalStateException("Work-end decision is no longer active");
        }
        visitEnd = clientEnd = resolveWorkEnd(nowSeconds);
        this.conductAfterWorkEnd = conductAfterWorkEnd;
        finishWithoutConduct = false;
        stage = Stage.FINALIZING_WORK_END;
    }

    public void prepareWorkEndWithoutConduct(long nowSeconds) {
        prepareWorkEnd(nowSeconds, false);
        finishWithoutConduct = true;
    }

    public boolean canApplyWorkEnd(long visitStart, long visitEnd, long clientStart, long clientEnd) {
        return stage == Stage.FINALIZING_WORK_END
                && (matchesUnfinishedWork(visitStart, visitEnd, clientStart, clientEnd)
                || matchesWorkTimes(visitStart, visitEnd, clientStart, clientEnd));
    }

    public void workEndSaved() {
        if (stage != Stage.FINALIZING_WORK_END) throw new IllegalStateException("Work end was not authorized");
        workEndRequested = false;
        requestedWorkEnd = null;
        workDataUploaded = false;
        stage = finishWithoutConduct ? Stage.FINISHED_WITHOUT_CONDUCT : Stage.WAITING_CHECK;
        if (conductAfterWorkEnd) approve();
    }

    public boolean matchesWorkTimes(long visitStart, long visitEnd, long clientStart, long clientEnd) {
        return this.visitStart == visitStart && this.visitEnd == visitEnd
                && this.clientStart == clientStart && this.clientEnd == clientEnd;
    }

    public boolean awaitingDecision() {
        return stage == Stage.WAITING_CHECK || stage == Stage.WAITING_CONFIRMATION;
    }

    public boolean canSend(long now) {
        return stage == Stage.READY && retryAfter <= now;
    }

    public void approve() {
        if (finishWithoutConduct) throw new IllegalStateException("A new decision is required to conduct this report");
        if (workEndRequested) throw new IllegalStateException("Work end must be committed before delivery");
        stage = Stage.READY;
        approvalId = UUID.randomUUID().toString();
        retryAfter = 0;
        message = "";
        resultPending = false;
        serverError = false;
        approvedAtSeconds = System.currentTimeMillis() / 1000;
    }

    public boolean predatesApproval(long messageTime) {
        return approvedAtSeconds > 0 && messageTime < approvedAtSeconds;
    }

    public boolean rejectFromChat(long messageTime) {
        if ((stage != Stage.READY && stage != Stage.ACCEPTED) || messageTime <= 0
                || predatesApproval(messageTime)) return false;
        // Ignore a late HTTP callback for the failed command as well as its retry timer.
        revision = UUID.randomUUID().toString();
        completeFromServer(false, "Провести звіт не вдалося. Дані буде повторно вивантажено без команди проведення.");
        resultPending = false;
        retryAfter = 0;
        return true;
    }

    public void complete(boolean accepted, String message) {
        stage = accepted ? Stage.ACCEPTED : Stage.REJECTED;
        this.message = message == null ? "" : message;
        resultPending = true;
        serverError = false;
    }

    public void completeFromServer(boolean accepted, String message) {
        complete(accepted, message);
        serverError = !accepted;
    }

    public String resultSubtitle() {
        return stage == Stage.REJECTED && serverError ? "Вiдповiдь вiд сервера" : "";
    }

    public String acceptedMessage() {
        return "Команда на " + (repeatConduct ? "ПереПроведення" : "Проведення")
                + " звiту передана на сервер i буде виконана на протязi 1-2 хвилин. "
                + "По результату ви отримаете сповiщення у Чат";
    }
}
