package ua.com.merchik.merchik.database.realm;

import org.junit.Test;

import static org.junit.Assert.*;

public class MyMigrationTest {
    @Test public void localPpaFlagKeepsExistingSyncCursors() {
        assertFalse(MyMigration.requiresSyncReset(38, 39));
    }

    @Test public void otherUpgradesStillRequestTheNormalSyncReset() {
        assertTrue(MyMigration.requiresSyncReset(37, 38));
        assertTrue(MyMigration.requiresSyncReset(37, 39));
        assertTrue(MyMigration.requiresSyncReset(38, 40));
        assertTrue(MyMigration.requiresSyncReset(39, 40));
    }
}
