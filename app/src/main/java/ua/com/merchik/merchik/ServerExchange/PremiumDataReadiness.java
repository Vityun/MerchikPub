package ua.com.merchik.merchik.ServerExchange;

import java.util.Objects;
import androidx.annotation.WorkerThread;
import kotlinx.coroutines.flow.MutableStateFlow;
import kotlinx.coroutines.flow.StateFlow;
import kotlinx.coroutines.flow.StateFlowKt;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.ServerExchange.TablesExchange.ReclamationSyncPolicy;
import ua.com.merchik.merchik.Utils.CodeGenerator;
import ua.com.merchik.merchik.database.room.AppDatabase;
import ua.com.merchik.merchik.database.room.RoomManager;

/** Successful reads, including empty deltas. A download watermark cannot represent the latter. */
public final class PremiumDataReadiness {
    public static final class Scope {
        public final AppDatabase db = RoomManager.SQL_DB;
        public final int userId = Globals.getCurrentUserId();
        private final String session = Globals.getCurrentSessionId();

        public boolean isCurrent() {
            return db != null && db == RoomManager.SQL_DB && userId > 0
                    && userId == Globals.getCurrentUserId() && Objects.equals(session, Globals.getCurrentSessionId());
        }

        public void requireCurrent() {
            if (!isCurrent()) throw new IllegalStateException("Account/session/database changed");
        }

        public String sessionFingerprint() { return CodeGenerator.sha256(session); }
    }

    public final Scope scope;
    private final boolean history, thresholds;
    private static final MutableStateFlow<PremiumDataReadiness> state = StateFlowKt.MutableStateFlow(null);

    private PremiumDataReadiness(Scope scope, boolean history, boolean thresholds) {
        this.scope = scope;
        this.history = history;
        this.thresholds = thresholds;
    }

    public static StateFlow<PremiumDataReadiness> changes() { return state; }
    @WorkerThread
    public boolean isReady() {
        return thresholds && scope.isCurrent()
                && (history || ReclamationSyncPolicy.hasConfirmedHistory(scope.db, scope.userId));
    }
    public static void historyLoaded(Scope scope) { record(scope, true); }
    public static void thresholdsLoaded(Scope scope) { record(scope, false); }

    private static synchronized void record(Scope scope, boolean history) {
        if (!scope.isCurrent() || scope.session == null || scope.session.trim().isEmpty()) return;
        PremiumDataReadiness previous = state.getValue();
        boolean same = previous != null && previous.scope.db == scope.db && previous.scope.userId == scope.userId
                && scope.session.equals(previous.scope.session);
        state.setValue(new PremiumDataReadiness(scope, history || (same && previous.history),
                !history || (same && previous.thresholds)));
    }
}
