package ua.com.merchik.merchik.database.room.DaoInterfaces;

import org.junit.Test;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import static org.junit.Assert.*;

public class ComplaintUploadReceiptTest {
    @Test public void onlyServerRowForTheSameUserVisitAndOriginalIdConfirmsDelivery() throws Exception {
        try (Connection db = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement s = db.createStatement()) {
            s.execute("CREATE TABLE question_answers(ID INTEGER PRIMARY KEY, user_id INTEGER, element_id TEXT, object_id TEXT)");
            s.execute("INSERT INTO question_answers VALUES (1796210356457,141572,'1796210356457','42'),"
                    + "(256161,141572,'','42'),(256162,141572,'1796210356457','99'),(256163,100,'1796210356457','42')");
            try (PreparedStatement p = db.prepareStatement(QuestionAnswerDao.HAS_DOWNLOADED_ANSWER)) {
                p.setLong(1, 100_000_000_000L);
                p.setLong(2, 141572);
                p.setString(3, "1796210356457");
                p.setString(4, "42");
                assertFalse(found(p));
                s.execute("INSERT INTO question_answers VALUES (256164,141572,'1796210356457','42')");
                assertTrue(found(p));
            }
        }
    }

    private static boolean found(PreparedStatement p) throws Exception {
        try (ResultSet r = p.executeQuery()) {
            assertTrue(r.next());
            return r.getInt(1) == 1;
        }
    }
}
