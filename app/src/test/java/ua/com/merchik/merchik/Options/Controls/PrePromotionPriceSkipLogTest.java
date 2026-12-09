package ua.com.merchik.merchik.Options.Controls;

import org.junit.Test;

import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.data.RealmModels.TovarDB;

import static org.junit.Assert.assertEquals;
import static ua.com.merchik.merchik.Options.Controls.OptionControlAvailabilityOfPrices.skippedProductMessage;

public class PrePromotionPriceSkipLogTest {
    private static final String TRACE = "run=3, dad2=1101226000000000001, report=R1, mode=BLOCK";

    @Test
    public void noFaceStillRecordsOsvAndBothRawBeforePrices() {
        ReportPrepareDB row = new ReportPrepareDB();
        row.setID(51L);
        row.setFace("0");
        row.setPrice("83,90");
        row.setPriceMin("99.90");
        row.setPriceMax("100.00");
        TovarDB product = new TovarDB();
        product.setBarcode("0012345");

        assertEquals(TRACE + ", rpId=51, tovar_id=72, barcode=0012345, face=0, isOsv=true"
                        + ", price=83,90, priceMin=99.90, priceMax=100.00, reason=FACE_NOT_POSITIVE",
                skippedProductMessage(TRACE, row, "72", product, true, "FACE_NOT_POSITIVE"));
    }

    @Test
    public void missingBarcodeAndPricesStayEmptyForEitherOsvSkip() {
        ReportPrepareDB row = new ReportPrepareDB();
        row.setID(52L);
        row.setFace("1");
        row.setPrice(null);
        row.setPriceMin("");
        row.setPriceMax("0");

        for (String reason : new String[]{"NOT_IN_OSV_LIST", "OSV_LIST_EMPTY"}) {
            assertEquals(TRACE + ", rpId=52, tovar_id=73, barcode=, face=1, isOsv=false"
                            + ", price=, priceMin=, priceMax=0, reason=" + reason,
                    skippedProductMessage(TRACE, row, "73", null, false, reason));
        }
    }

    @Test
    public void eachSkippedRowStaysOnItsOwnLineAfterTheOldPreviewLimit() {
        ReportPrepareDB row = new ReportPrepareDB();
        row.setFace("0");
        TovarDB product = new TovarDB();
        product.setBarcode("123\r\n456");
        StringBuilder log = new StringBuilder();
        for (int id = 1; id <= 96; id++) {
            row.setID((long) id);
            log.append(skippedProductMessage(TRACE, row, String.valueOf(id), product, false, "FACE_NOT_POSITIVE"))
                    .append('\n');
        }

        String[] lines = log.toString().split("\n");
        assertEquals(96, lines.length);
        for (int id = 1; id <= lines.length; id++) {
            assertEquals(TRACE + ", rpId=" + id + ", tovar_id=" + id + ", barcode=123\\r\\n456, face=0, isOsv=false"
                    + ", price=, priceMin=, priceMax=, reason=FACE_NOT_POSITIVE", lines[id - 1]);
        }
    }
}
