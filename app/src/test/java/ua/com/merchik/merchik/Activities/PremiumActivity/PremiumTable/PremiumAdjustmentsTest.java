package ua.com.merchik.merchik.Activities.PremiumActivity.PremiumTable;

import org.junit.Test;

import java.io.IOException;
import java.io.StringReader;

import ua.com.merchik.merchik.data.RetrofitResponse.tables.Premial.PremiumPremium.Detailed;

import static org.junit.Assert.*;

public class PremiumAdjustmentsTest {
    private static final long DAD2 = 1141226027710061812L;

    private static Detailed report(long dad2, double plan, double fact) {
        Detailed row = new Detailed();
        row.docNom = "АОи-03269899";
        row.codeDad2 = dad2;
        row.sumPlan = plan;
        row.prihod = fact;
        return row;
    }

    private static PremiumAdjustments read(String rows) throws IOException {
        return PremiumAdjustments.read(new StringReader("{\"state\":true,\"list\":[" + rows + "]}"), 176053);
    }

    @Test public void signedPercentIsIndependentOfPlanAndFactAndPreservesLongKeys() throws IOException {
        PremiumAdjustments data = read("""
                {"user_id":"176053","code_dad2":"1141226027710061812","option_id":"135061",
                 "proveden":"0","is_signal":"0","percent":"0","sum_premiya":"0.00","sum_penalty":"0.00",
                 "amount_min":"0","amount_max":"5","dt_change":"1797468996"},
                {"option_id":135061,"code_dad2":1141226027710061813,"user_id":176053,"amount_max":-5},
                {"option_id":135061,"code_dad2":"1141226028847061776","user_id":176053,"amount_max":"5,00"}
                """);
        Detailed higher = report(DAD2, 188.38, 202.87);
        Detailed lower = report(1141226028847061776L, 87.10, 80.40);
        lower.docNom = "АОи-03268666";
        assertEquals(5, data.find(higher).percent);
        assertEquals(5, data.find(lower).percent);
        assertEquals(5, data.find(report(DAD2, 188.38, 188.38)).percent);
        assertEquals(-5, data.find(report(DAD2 + 1, 188.38, 202.87)).percent);
        assertNull(data.find(report(DAD2 + 2, 188.38, 202.87)));
        PremiumBasisFormatter.Breakdown bonus = PremiumBasisFormatter.breakdown(higher, data.find(higher), 0, 0d);
        assertTrue(bonus.note.contains("без рекламацій"));
        assertTrue(bonus.table.contains("+5%"));
        assertTrue(bonus.table.replace(',', '.').contains("+14.49 грн"));
        assertTrue(bonus.table.replace(',', '.').contains("Зниження:\t0.00 грн"));
        PremiumBasisFormatter.Breakdown reduced = PremiumBasisFormatter.breakdown(lower, data.find(lower), 87.10, 13.40);
        assertFalse(reduced.note.contains("без рекламацій"));
        assertTrue(reduced.table.replace(',', '.').contains("+6.70 грн\nЗниження:\t-13.40 грн\nФакт:\t80.40 грн"));
    }

    @Test public void equalPlanAndFactKeepBothBonusAndDeduction() throws IOException {
        PremiumAdjustments data = read("""
                {"user_id":"176053","code_dad2":"1141226028847061688","option_id":"135061",
                 "amount_min":"0","amount_max":"5","sum_penalty":"0.00","sum_premiya":"0.00"}
                """);
        Detailed row = report(1141226028847061688L, 111.80, 111.80);
        row.docNom = "АОи-03268271";
        PremiumBasisFormatter.Breakdown result = PremiumBasisFormatter.breakdown(row, data.find(row), 111.80, 8.60);
        assertEquals("План:\t111.80 грн\nНадбавка (+5%):\t+8.60 грн\nЗниження:\t-8.60 грн\nФакт:\t111.80 грн",
                result.table.replace(',', '.'));
    }

    @Test public void unknownPenaltyIsNotInferredFromTheDifferenceAndFactIsNeverRecalculated() throws IOException {
        Detailed row = report(1, 140.11, 155.40);
        PremiumAdjustments data = read("""
                {"code_dad2":1,"user_id":176053,"option_id":135061,"amount_max":5}
                """);
        PremiumBasisFormatter.Breakdown pending = PremiumBasisFormatter.breakdown(row, data.find(row), 0, null);
        assertTrue(pending.table.replace(',', '.').contains("Зниження:\tнемає даних\nФакт:\t155.40 грн"));
        PremiumBasisFormatter.Breakdown loaded = PremiumBasisFormatter.breakdown(row, data.find(row), 140.11, 11.95);
        assertTrue(loaded.table.replace(',', '.').endsWith("Зниження:\t-11.95 грн\nФакт:\t155.40 грн"));
    }

    @Test public void reductionsUseVisitBaseAndShowTheOriginalOptionPercentage() throws IOException {
        PremiumAdjustments data = read("""
                {"code_dad2":"1","user_id":176053,"option_id":"135061","amount_max":"-5"},
                {"code_dad2":"2","user_id":176053,"option_id":"135061","amount_max":-10}
                """);
        Detailed first = report(1, 150, 200);
        Detailed second = report(2, 150, 200);
        PremiumBasisFormatter.Breakdown one = PremiumBasisFormatter.breakdown(first, data.find(first), 100, 12.50);
        assertTrue(one.note.contains("-5%"));
        assertTrue(one.note.replace(',', '.').contains("-7.69 грн"));
        assertEquals("План:\t150.00 грн\nЗниження:\t-12.50 грн\nФакт:\t200.00 грн", one.table.replace(',', '.'));
        PremiumBasisFormatter.Breakdown two = PremiumBasisFormatter.breakdown(second, data.find(second), 100, -15.39);
        assertTrue(two.note.contains("-10%"));
        assertTrue(two.note.replace(',', '.').contains("-15.39 грн"));
        assertTrue(two.table.replace(',', '.').contains("Зниження:\t-15.39 грн"));
    }

    @Test public void ignoresOtherUsersButtonsUnrelatedDocumentsAndNeutralValues() throws IOException {
        PremiumAdjustments data = read("""
                null,{"option_id":"135412","option_control_id":"135061","code_dad2":"1","user_id":176053,"amount_max":5},
                {"option_id":"135061","user_id":2,"code_dad2":"1","amount_max":5},
                {"option_id":"135061","user_id":176053,"code_dad2":"2","amount_max":0},
                {"option_id":"135061","user_id":176053,"code_dad2":"3","amount_max":"bad"},
                {"option_id":"135061","user_id":176053,"code_dad2":"4","amount_max":5}
                """);
        for (int id = 1; id <= 3; id++) assertNull(data.find(report(id, 1, 2)));
        Detailed complaint = report(4, 1, 2);
        complaint.docNom = "АРек-280493";
        assertNull(data.find(complaint));
        PremiumBasisFormatter.Breakdown neutral = PremiumBasisFormatter.breakdown(report(2, 123, 123), null, 123, 0d);
        assertTrue(neutral.note.isEmpty());
        assertFalse(neutral.table.contains("Надбавка"));
    }

    @Test public void newestDeletedOrNeutralResultWinsEvenWhenRowsAreReordered() throws IOException {
        PremiumAdjustments data = read("""
                {"code_dad2":1,"option_id":135061,"user_id":176053,"amount_max":5,"dt_change":3,"deleted":"1"},
                {"code_dad2":1,"option_id":135061,"user_id":176053,"amount_max":5,"dt_change":2},
                {"code_dad2":2,"option_id":135061,"user_id":176053,"amount_max":-10,"dt_change":1},
                {"code_dad2":2,"option_id":135061,"user_id":176053,"amount_max":0,"dt_change":3}
                """);
        assertNull(data.find(report(1, 5, 5)));
        assertNull(data.find(report(2, 5, 5)));
    }

    @Test public void badResponseIsNotPublishedEvenWhenStateComesLast() throws IOException {
        assertNull(read("").find(report(1, 5, 5)));
        for (String flags : new String[]{"\"state\":false", "\"state\":1,\"need_auth\":true", "\"other\":1"}) {
            String body = "{\"list\":[{\"code_dad2\":1,\"option_id\":135061,\"user_id\":176053,\"amount_max\":5}]," + flags + "}";
            assertThrows(IOException.class, () -> PremiumAdjustments.read(new StringReader(body), 176053));
        }
    }
}
