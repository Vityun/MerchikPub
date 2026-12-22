package ua.com.merchik.merchik.ServerExchange;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.dataLayer.common.VizitShowcase;

import static org.junit.Assert.*;

public class VisitRecoveryEditsTest {
    private static final long DAD2 = 1211226036471061848L;
    private final Map<String, Long> values = new HashMap<>();
    private final SharedPreferences prefs = (SharedPreferences) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "getLong": return values.getOrDefault(args[0], (Long) args[1]);
                    case "edit": return Proxy.newProxyInstance(getClass().getClassLoader(),
                            new Class<?>[]{SharedPreferences.Editor.class}, (editor, call, params) -> {
                                switch (call.getName()) {
                                    case "putLong": values.put((String) params[0], (Long) params[1]); return editor;
                                    case "apply": return null;
                                    default: throw new AssertionError(call);
                                }
                            });
                    default: throw new AssertionError(method);
                }
            });

    @Test public void onlyEditsToTheSameVisitByTheSameAccountAfterFirstFailureCount() {
        VisitRecoveryEdits.record(prefs, 1, DAD2);
        assertTrue(values.isEmpty());
        VisitUploadBatch batch = new VisitUploadBatch();
        assertTrue(recover(batch, 100));
        VisitRecoveryEdits.watch(prefs, 2, DAD2, 0);
        VisitRecoveryEdits.watch(prefs, 1, DAD2 + 1, 0);
        VisitRecoveryEdits.record(prefs, 2, DAD2);
        VisitRecoveryEdits.record(prefs, 1, DAD2 + 1);
        assertFalse(recover(batch, 101));
        VisitRecoveryEdits.record(prefs, 1, DAD2);
        VisitRecoveryEdits.record(prefs, 1, DAD2);
        assertTrue(recover(batch, 102));
        assertEquals(2L, batch.recoveryEditVersion);
        assertFalse(recover(batch, 103));
    }

    @Test public void restoringCounterFromJournalDoesNotRearmRecovery() {
        VisitUploadBatch batch = new VisitUploadBatch();
        assertTrue(batch.retryAfterConductFailures(Set.of(1), null, 7));
        assertFalse(recover(batch, 2));
        VisitRecoveryEdits.record(prefs, 1, DAD2);
        assertTrue(recover(batch, 3));
        assertEquals(8L, batch.recoveryEditVersion);
    }

    @Test public void planogramRefreshDoesNotCountAsAnotherLocalSelection() {
        VizitShowcase selection = new VizitShowcase(1, 41, 10, 0, "");
        assertFalse(selection.selectionSaved(41, 10, null, null));
        selection.setPhotoDoHash("selected");
        assertTrue(selection.selectionSaved(41, 10, null, selection.getPhotoDoHash()));
        assertFalse(selection.selectionSaved(41, 10, 0, "selected"));
    }

    @Test public void taskUsesOnlyAnExplicitVisitLink() {
        TasksAndReclamationsSDB task = new TasksAndReclamationsSDB();
        assertEquals(0, VisitRecoveryEdits.taskVisit(task));
        task.codeDad2 = 123L;
        assertEquals(123L, VisitRecoveryEdits.taskVisit(task));
        task.codeDad2SrcDoc = DAD2;
        assertEquals(DAD2, VisitRecoveryEdits.taskVisit(task));
    }

    private boolean recover(VisitUploadBatch batch, int id) {
        long version = VisitRecoveryEdits.watch(prefs, 1, DAD2, batch.recoveryEditVersion);
        return batch.retryAfterConductFailures(Set.of(id), null, version);
    }
}
