package ua.com.merchik.merchik.Activities;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TradeMarkFieldsProbeTest {
    @Test public void distinguishesWireNamesTypesAndEmptyValuesWithoutLoggingContents() {
        String result = TradeMarkFieldsProbe.describe("{\"state\":true,\"list\":[{\"app\":\"private value\"},"
                + "{\"app\":\"  \"},{\"app\":null},{\"app\":1},{\"application\":false}]}");
        assertTrue(result.contains("rows=5"));
        assertTrue(result.contains("app: missing=1, null=1, string=2 (blank=1), number=1"));
        assertTrue(result.contains("application: missing=4, null=0, string=0 (blank=0), number=0, boolean=1"));
        assertFalse(result.contains("private value"));
    }

    @Test public void emptyListDoesNotEstablishAFieldType() {
        assertTrue(TradeMarkFieldsProbe.describe("{\"state\":1,\"list\":[]}").contains("rows=0"));
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsServerFailure() {
        TradeMarkFieldsProbe.describe("{\"state\":false,\"list\":[]}");
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsAuthChallenge() {
        TradeMarkFieldsProbe.describe("{\"state\":true,\"need_auth\":1,\"list\":[]}");
    }
}
