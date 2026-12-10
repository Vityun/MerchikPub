package ua.com.merchik.merchik.database.room;

import androidx.sqlite.db.SupportSQLiteDatabase;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import ua.com.merchik.merchik.database.room.DaoInterfaces.CoordOnMapDao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AddressGeoCodeMigrationTest {
    @Test public void preservesAddressesAndJoinsOnlyPositiveGeoCodes() throws Exception {
        assertEquals(92, RoomManager.MIGRATION_92_93.startVersion);
        assertEquals(93, RoomManager.MIGRATION_92_93.endVersion);
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement sql = conn.createStatement()) {
            sql.execute("CREATE TABLE address (id INTEGER NOT NULL PRIMARY KEY, nm TEXT, city_id INTEGER, "
                    + "coord_id INTEGER, tp_id INTEGER, obl_id INTEGER, tt_id INTEGER, dt_update INTEGER, "
                    + "location_xd REAL, location_yd REAL, kol_kass INTEGER, kol_kass_so INTEGER, "
                    + "nomer_tt INTEGER, kps INTEGER)");
            sql.execute("INSERT INTO address VALUES(42122,'Store',2,105,7381,3,34,1795838567,50.4,30.4,1,0,0,4)");
            sql.execute("INSERT INTO address(id,coord_id) VALUES(1,0),(2,NULL),(3,102)");
            sql.execute("CREATE TABLE coord_on_map(ID INTEGER PRIMARY KEY, operator_id INTEGER)");
            sql.execute("INSERT INTO coord_on_map VALUES(105,194466),(42122,777),(0,888)");
            SupportSQLiteDatabase db = (SupportSQLiteDatabase) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[]{SupportSQLiteDatabase.class}, (proxy, method, args) -> {
                        if (!"execSQL".equals(method.getName())) throw new UnsupportedOperationException(method.getName());
                        sql.execute((String) args[0]);
                        return null;
                    });

            RoomManager.MIGRATION_92_93.migrate(db);

            try (ResultSet row = sql.executeQuery("SELECT * FROM address WHERE id=42122")) {
                assertTrue(row.next());
                assertEquals(14, row.getMetaData().getColumnCount());
                assertEquals("geo_code", row.getMetaData().getColumnName(4));
                assertEquals("Store", row.getString("nm"));
                assertEquals(1795838567L, row.getLong("dt_update"));
                assertEquals(50.4, row.getDouble("location_xd"), 0.00001);
                assertEquals(4, row.getInt("kps"));
            }
            try (PreparedStatement query = conn.prepareStatement(CoordOnMapDao.SELECT_ADDRESS_OPERATOR)) {
                assertOperator(query, 42122, 105L, 194466L);
                assertOperator(query, 1, 0L, null);
                assertOperator(query, 2, null, null);
                assertOperator(query, 3, 102L, null);
                query.setInt(1, 105);
                try (ResultSet row = query.executeQuery()) {
                    assertFalse(row.next());
                }
            }
        }
    }

    private static void assertOperator(PreparedStatement query, int addrId, Long geoCode, Long operator) throws Exception {
        query.setInt(1, addrId);
        try (ResultSet row = query.executeQuery()) {
            assertTrue(row.next());
            assertEquals(geoCode, nullableLong(row, "geoCode"));
            assertEquals(operator, nullableLong(row, "operatorId"));
            assertFalse(row.next());
        }
    }

    private static Long nullableLong(ResultSet row, String column) throws Exception {
        long value = row.getLong(column);
        return row.wasNull() ? null : value;
    }
}
