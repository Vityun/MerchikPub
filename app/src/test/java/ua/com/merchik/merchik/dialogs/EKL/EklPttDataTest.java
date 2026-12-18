package ua.com.merchik.merchik.dialogs.EKL;

import android.content.SharedPreferences;

import org.junit.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

import ua.com.merchik.merchik.data.Database.Room.UsersSDB;
import ua.com.merchik.merchik.database.room.DaoInterfaces.UsersDao;

import static org.junit.Assert.*;

public class EklPttDataTest {
    @Test public void missingStatusTriggersOnlyForTheRequestedAddressEvenWithActivePtt() throws Exception {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement s = db.createStatement()) {
            s.execute("CREATE TABLE sotr(id INTEGER PRIMARY KEY, work_addr_id INTEGER, fired INTEGER)");
            s.execute("INSERT INTO sotr VALUES (1,12,0),(2,12,1),(3,13,NULL)");
            try (PreparedStatement p = db.prepareStatement(UsersDao.EKL_PTT_MISSING_STATUS)) {
                assertFalse(hasMissingStatus(p, 12));
                assertFalse(hasMissingStatus(p, 14));
                assertTrue(hasMissingStatus(p, 13));
                s.execute("INSERT INTO sotr VALUES (4,12,NULL)");
                assertTrue(hasMissingStatus(p, 12));
                s.execute("UPDATE sotr SET fired=0 WHERE id=4");
                assertFalse(hasMissingStatus(p, 12));
            }
        }
    }

    private static boolean hasMissingStatus(PreparedStatement p, int addressId) throws Exception {
        p.setInt(1, addressId);
        try (ResultSet r = p.executeQuery()) {
            assertTrue(r.next());
            return r.getBoolean(1);
        }
    }

    @Test public void automaticAttemptIsRememberedPerAccountAddressAndSession() {
        Map<String, String> stored = new HashMap<>();
        SharedPreferences prefs = preferences(stored);
        assertFalse(EklPttData.claimAutoRefresh(prefs, 5, 12, null));
        assertFalse(EklPttData.claimAutoRefresh(prefs, 5, 12, " "));
        assertFalse(EklPttData.claimAutoRefresh(prefs, 0, 12, "first"));
        assertFalse(EklPttData.claimAutoRefresh(prefs, 5, 0, "first"));
        assertTrue(stored.isEmpty());

        assertTrue(EklPttData.claimAutoRefresh(prefs, 5, 12, "first"));
        assertFalse(EklPttData.claimAutoRefresh(prefs, 5, 12, "first"));
        assertTrue(EklPttData.claimAutoRefresh(prefs, 5, 13, "first"));
        assertTrue(EklPttData.claimAutoRefresh(prefs, 6, 12, "first"));
        assertFalse(EklPttData.claimAutoRefresh(preferences(stored), 5, 12, "first"));
        assertTrue(EklPttData.claimAutoRefresh(prefs, 5, 12, "second"));
        assertFalse(EklPttData.claimAutoRefresh(prefs, 5, 12, "second"));
        assertFalse(stored.containsValue("first"));
        assertFalse(stored.containsValue("second"));
    }

    private static SharedPreferences preferences(Map<String, String> stored) {
        ClassLoader loader = EklPttDataTest.class.getClassLoader();
        Map<String, String> pending = new HashMap<>();
        Object editor = Proxy.newProxyInstance(loader, new Class<?>[]{SharedPreferences.Editor.class},
                (self, method, args) -> {
                    switch (method.getName()) {
                        case "putString": pending.put((String) args[0], (String) args[1]); return self;
                        case "apply": stored.putAll(pending); pending.clear(); return null;
                        default: throw new AssertionError(method);
                    }
                });
        return (SharedPreferences) Proxy.newProxyInstance(loader, new Class<?>[]{SharedPreferences.class},
                (self, method, args) -> {
                    switch (method.getName()) {
                        case "getString": return stored.getOrDefault(args[0], (String) args[1]);
                        case "edit": return editor;
                        default: throw new AssertionError(method);
                    }
                });
    }

    @Test public void pickerAndLookupUseTheSameActiveStaffAndRecheckChanges() throws Exception {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement s = db.createStatement()) {
            s.execute("CREATE TABLE sotr(id INTEGER PRIMARY KEY, work_addr_id INTEGER, fired INTEGER)");
            s.execute("INSERT INTO sotr VALUES (10,12,0),(20,12,1),(30,12,NULL),(40,13,0)");
            try (PreparedStatement count = db.prepareStatement("SELECT COUNT(*)" + UsersDao.EKL_PTT_FILTER);
                 PreparedStatement list = db.prepareStatement(UsersDao.EKL_PTT);
                 PreparedStatement lookup = db.prepareStatement(UsersDao.EKL_PTT_BY_ID)) {
                count.setInt(1, 12);
                count.setObject(2, null);
                try (ResultSet r = count.executeQuery()) {
                    assertTrue(r.next());
                    assertEquals(1, r.getInt(1));
                }
                list.setInt(1, 12);
                list.setObject(2, null);
                try (ResultSet r = list.executeQuery()) {
                    assertTrue(r.next());
                    assertEquals(10, r.getInt("id"));
                    assertFalse(r.next());
                }
                lookup.setInt(1, 12);
                lookup.setObject(2, null);
                assertTrue(found(lookup, 10));
                assertFalse(found(lookup, 20));
                assertFalse(found(lookup, 30));
                assertFalse(found(lookup, 40));
                s.execute("UPDATE sotr SET fired=1 WHERE id=10");
                s.execute("INSERT INTO sotr VALUES (50,12,0),(60,12,0)");
                assertFalse(found(lookup, 10));
                assertTrue(found(lookup, 50));
                list.setInt(2, 60);
                lookup.setInt(2, 60);
                assertFalse(found(lookup, 50));
                assertTrue(found(lookup, 60));
                try (ResultSet r = list.executeQuery()) {
                    assertTrue(r.next());
                    assertEquals(60, r.getInt("id"));
                    assertFalse(r.next());
                }
            }
        }
    }

    private static boolean found(PreparedStatement lookup, int id) throws Exception {
        lookup.setInt(3, id);
        try (ResultSet r = lookup.executeQuery()) {
            return r.next();
        }
    }

    @Test public void refreshRepairsUnknownStatusWithoutLosingOtherEmployeeData() {
        UsersSDB existing = new UsersSDB();
        existing.id = 10;
        existing.img_personal_photo_stackId = 55;
        existing.reportCount = 70;
        EKLRequests.PTT row = new EKLRequests().new PTT();
        row.fired = 0;
        row.otdelId = "7";
        row.authorId = 12.0;
        row.department = "4";
        UsersSDB updated = EklPttData.merge(existing, row, 10, 12);
        assertEquals(Integer.valueOf(0), updated.fired);
        assertEquals(Integer.valueOf(7), updated.otdelId);
        assertEquals(Integer.valueOf(12), updated.authorId);
        assertEquals(Integer.valueOf(4), updated.department);
        assertEquals(Integer.valueOf(55), updated.img_personal_photo_stackId);
        assertEquals(Integer.valueOf(70), updated.reportCount);
        row.fired = 1;
        assertEquals(Integer.valueOf(1), EklPttData.merge(updated, row, 10, 12).fired);
        row.fired = null;
        assertNull(EklPttData.merge(null, row, 20, 12).fired);
    }

    @Test public void malformedIdsAreNotTruncatedOrConvertedToOtherStaff() {
        assertEquals(Integer.valueOf(42), EklPttData.number(" 42 "));
        assertNull(EklPttData.number("bad"));
        assertNull(EklPttData.number(null));
        assertNull(EklPttData.number(42.5));
        assertNull(EklPttData.number(4294967297L));
    }

    @Test public void sendingRequiresTheSameRecipientAndCurrentDetails() {
        UsersSDB selected = recipient();
        UsersSDB current = recipient();
        assertNull(EklPttData.sendIssue(selected, current));
        assertEquals("not_selected", EklPttData.sendIssue(null, current));
        assertEquals("not_eligible", EklPttData.sendIssue(selected, null));
        current.id = 11;
        assertEquals("id_changed", EklPttData.sendIssue(selected, current));
        current = recipient();
        current.otdelId = 0;
        assertEquals("no_department", EklPttData.sendIssue(selected, current));
        current.otdelId = 8;
        assertEquals("details_changed", EklPttData.sendIssue(selected, current));
        current = recipient();
        current.tel2 = "new";
        assertEquals("details_changed", EklPttData.sendIssue(selected, current));
        current.tel = "";
        assertEquals("no_phone", EklPttData.sendIssue(selected, current));
    }

    private static UsersSDB recipient() {
        UsersSDB ptt = new UsersSDB();
        ptt.id = 10;
        ptt.otdelId = 7;
        ptt.tel = "first";
        return ptt;
    }
}
