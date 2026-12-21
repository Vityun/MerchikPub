package ua.com.merchik.merchik.Activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PremiumOptionsProbeTest {
    @Test public void consecutiveWeeksHaveNoGapsOrWatermark() {
        LocalDate date = LocalDate.of(2026, 12, 21);
        assertEquals(JsonParser.parseString("""
                {"mod":"plan","act":"options_list","date_from":"2026-12-15","date_to":"2026-12-21"}
                """), PremiumOptionsProbe.request(date));
        assertEquals("2026-12-14", PremiumOptionsProbe.request(date.minusWeeks(1)).get("date_to").getAsString());
    }

    @Test public void preservesRawValuesOnlyForTheControlAndExecutor() {
        JsonObject body = JsonParser.parseString("""
                {"state":1,"list":[
                  {"option_id":"135412","option_control_id":"135061"},
                  {"option_id":"135061","user_id":"2","amount_max":5},
                  {"option_id":135061,"user_id":"1","code_dad2":1141226027710061812,
                   "amount_max":"5","sum_premiya":"0.00","sum_penalty":null,"notes":"private"},
                  {"option_id":"135061","user_id":1,"amount_max":-10,"sum_penalty":12.50}
                ]}
                """).getAsJsonObject();
        List<String> rows = new ArrayList<>();
        assertEquals(2, PremiumOptionsProbe.logRows(body, 1, rows::add));
        assertEquals(JsonParser.parseString("""
                {"option_id":135061,"user_id":"1","code_dad2":1141226027710061812,
                 "amount_max":"5","sum_premiya":"0.00","sum_penalty":null}
                """), JsonParser.parseString(rows.get(0)));
        assertTrue(rows.get(0).contains("1141226027710061812"));
        assertEquals(JsonParser.parseString("""
                {"option_id":"135061","user_id":1,"amount_max":-10,"sum_penalty":12.50}
                """), JsonParser.parseString(rows.get(1)));
    }

    @Test public void rejectsFailedAndUnauthorizedRepliesBeforeLogging() {
        List<String> rows = new ArrayList<>();
        for (String flags : new String[]{"\"state\":false", "\"state\":true,\"need_auth\":1"}) {
            JsonObject body = JsonParser.parseString("{" + flags + ",\"list\":[{\"option_id\":135061}]}").getAsJsonObject();
            assertThrows(JsonParseException.class, () -> PremiumOptionsProbe.logRows(body, 1, rows::add));
        }
        assertTrue(rows.isEmpty());
    }
}
