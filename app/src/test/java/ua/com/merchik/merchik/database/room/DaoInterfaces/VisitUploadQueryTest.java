package ua.com.merchik.merchik.database.room.DaoInterfaces;

import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class VisitUploadQueryTest {
    @Test public void includesBothDirectLinksAndAllFourRolesOnlyAtMatchingAddressAndClient() throws Exception {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement s = db.createStatement()) {
            s.execute("CREATE TABLE tasks_and_reclamations (id INTEGER PRIMARY KEY, code_dad2_src_doc INTEGER, " +
                    "code_dad2 INTEGER, addr INTEGER, client TEXT, vinovnik INTEGER, author INTEGER, " +
                    "vinovnik2 INTEGER, zamena_user_id INTEGER)");
            s.execute("INSERT INTO tasks_and_reclamations VALUES " +
                    "(1,1161126028847061680,0,1,'x',0,0,0,0)," +
                    "(2,NULL,1161126028847061680,2,NULL,0,0,0,0)," +
                    "(3,0,0,42,'007',5,0,0,0),(4,0,0,42,'007',0,5,0,0)," +
                    "(5,0,0,42,'007',0,0,5,0),(6,0,0,42,'007',0,0,0,5)," +
                    "(7,0,0,43,'007',5,5,5,5),(8,0,0,42,'7',5,5,5,5)," +
                    "(9,0,0,42,'007',4,4,4,4),(10,0,0,42,NULL,0,0,0,5)," +
                    "(11,1161126028847061680,1161126028847061680,42,'007',5,5,5,5)");
            assertEquals(Set.of(1, 2, 3, 4, 5, 6, 11), query(db, "007"));
            assertEquals(Set.of(1, 2, 10, 11), query(db, null));
        }
    }

    private static Set<Integer> query(Connection db, String client) throws SQLException {
        try (PreparedStatement p = db.prepareStatement(TarDao.FOR_VISIT_UPLOAD)) {
            p.setLong(1, 1161126028847061680L);
            p.setInt(2, 42);
            p.setString(3, client);
            p.setInt(4, 5);
            Set<Integer> result = new HashSet<>();
            try (ResultSet rows = p.executeQuery()) {
                while (rows.next()) assertTrue(result.add(rows.getInt("id")));
            }
            return result;
        }
    }
}
