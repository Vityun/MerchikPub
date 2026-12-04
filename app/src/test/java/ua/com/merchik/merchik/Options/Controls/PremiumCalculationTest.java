package ua.com.merchik.merchik.Options.Controls;

import org.junit.Test;
import java.util.Date;
import ua.com.merchik.merchik.data.Database.Room.UsersSDB;
import static org.junit.Assert.*;

public class PremiumCalculationTest {
    private final Date today = new Date(3000), twentieth = new Date(1000);

    @Test public void zeroComplaintsIsNotEnoughForTheBonus() {
        assertEquals(0, PremiumCalculation.decide(0, twentieth, today, 0, 2).percent);
        assertEquals(0, PremiumCalculation.decide(12, new Date(4000), today, 0, 2).percent);
    }

    @Test public void samePercentageBoundariesAsTheControl() {
        double[] rates = {0, 0.99, 1, 2, 3, 3.01};
        int[] expected = {5, 5, 0, 0, -5, -10};
        for (int i = 0; i < rates.length; i++) {
            assertEquals(expected[i], PremiumCalculation.decide(20, twentieth, today, rates[i], 2).percent);
        }
        assertEquals(-5, PremiumCalculation.decide(19, twentieth, today, 3.01, 2).percent);
    }

    @Test public void noticeNeedsConfirmedZeroAsWellAsTheBonus() {
        PremiumCalculation result = new PremiumCalculation();
        result.usersSDB = new UsersSDB();
        result.usersSDB.department = 3;
        result.usersSDB.reportDate20 = new java.sql.Date(twentieth.getTime());
        result.decision = PremiumCalculation.decide(200, twentieth, today, 0, 2);
        result.reclamationCount = 0;
        result.reclamationSourceWasNull = false;
        assertTrue(result.qualifiesForNotice());
        result.reclamationCount = 1;
        result.decision = PremiumCalculation.decide(200, twentieth, today, 0.5, 2);
        assertFalse(result.qualifiesForNotice());
        result.reclamationCount = 0;
        result.reclamationSourceWasNull = true;
        assertFalse(result.qualifiesForNotice());
        result.reclamationSourceWasNull = false;
        result.usersSDB.reportDate20 = null;
        assertFalse(result.qualifiesForNotice());
    }
}
