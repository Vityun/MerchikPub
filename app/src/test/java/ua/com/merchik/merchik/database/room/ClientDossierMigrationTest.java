package ua.com.merchik.merchik.database.room;

import androidx.sqlite.db.SupportSQLiteDatabase;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;
import ua.com.merchik.merchik.Utils.ClientPhotoSizePolicy;
import ua.com.merchik.merchik.database.room.DaoInterfaces.ClientDossierDao;

public class ClientDossierMigrationTest {
    @Test public void addsOnlyTheNewTableAndItsLookupIndex() throws Exception {
        assertEquals(91, RoomManager.MIGRATION_91_92.startVersion);
        assertEquals(92, RoomManager.MIGRATION_91_92.endVersion);
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement sql = conn.createStatement()) {
            sql.execute("CREATE TABLE address(id INTEGER PRIMARY KEY, coord_id INTEGER)");
            sql.execute("INSERT INTO address VALUES(7, 12)");
            SupportSQLiteDatabase db = (SupportSQLiteDatabase) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[]{SupportSQLiteDatabase.class}, (proxy, method, args) -> {
                        if (!"execSQL".equals(method.getName())) throw new UnsupportedOperationException(method.getName());
                        sql.execute((String) args[0]);
                        return null;
                    });
            RoomManager.MIGRATION_91_92.migrate(db);
            try (ResultSet existing = sql.executeQuery("SELECT coord_id FROM address WHERE id=7")) {
                assertTrue(existing.next());
                assertEquals(12, existing.getInt(1));
            }
            List<String> columns = new ArrayList<>();
            try (ResultSet schema = sql.executeQuery("PRAGMA table_info(client_dosie)")) {
                while (schema.next()) {
                    String name = schema.getString("name");
                    columns.add(name);
                    assertEquals("TEXT", schema.getString("type"));
                    assertEquals("ID".equals(name) ? 1 : 0, schema.getInt("pk"));
                    assertEquals("ID".equals(name) ? 1 : 0, schema.getInt("notnull"));
                }
            }
            assertEquals(Arrays.asList("ID", "ID_1c", "nm", "client_id", "client_id2", "addr_id", "opinion_id",
                    "dt", "doc_num", "notes", "controller_id", "theme_id", "amount", "duration", "total",
                    "author_id", "dt_change"), columns);
            List<String> indexed = new ArrayList<>();
            try (ResultSet index = sql.executeQuery("PRAGMA index_info(index_client_dosie_client_id_theme_id)")) {
                while (index.next()) indexed.add(index.getString("name"));
            }
            assertEquals(Arrays.asList("client_id", "theme_id"), indexed);
            sql.execute("INSERT INTO client_dosie(ID,client_id,theme_id,amount) VALUES"
                    + "('1','03693','1298','3000.00'),('2','03693','1298','2000.00'),('3','3693','1298','1000.00')");
            sql.execute("INSERT OR REPLACE INTO client_dosie(ID,client_id,theme_id,amount)"
                    + " VALUES('1','03693','1298','4000.00')");
            try (ResultSet matches = sql.executeQuery("SELECT ID,amount FROM client_dosie "
                    + "WHERE client_id='03693' AND theme_id='1298' ORDER BY ID")) {
                assertTrue(matches.next());
                assertEquals("1", matches.getString(1));
                assertEquals("4000.00", matches.getString(2));
                assertTrue(matches.next());
                assertEquals("2", matches.getString(1));
                assertFalse(matches.next());
            }
            sql.execute("INSERT INTO client_dosie(ID,client_id,theme_id,amount) VALUES"
                    + "('4','8537','1271','2000'),('5','8537','1298','0'),('6','040','1298','0.1'),"
                    + "('7','040','1298','2999.5'),('8','40','1298','1200')");
            try (PreparedStatement lookup = conn.prepareStatement(ClientDossierDao.PHOTO_SIDE_AMOUNT)) {
                assertLimit(lookup, "03693", 4000);
                assertLimit(lookup, "8537", 1000);
                assertLimit(lookup, "040", 3000);
                assertLimit(lookup, "40", 1200);
                assertLimit(lookup, "404", 1000);
            }
        }
    }

    private static void assertLimit(PreparedStatement query, String client, int expected) throws Exception {
        query.setString(1, client);
        try (ResultSet row = query.executeQuery()) {
            assertEquals(expected, ClientPhotoSizePolicy.maxSide(row.next() ? row.getString(1) : null));
        }
    }
}
