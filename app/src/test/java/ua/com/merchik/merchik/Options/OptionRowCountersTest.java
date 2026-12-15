package ua.com.merchik.merchik.Options;

import org.junit.Test;

import ua.com.merchik.merchik.data.RealmModels.OptionsDB;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class OptionRowCountersTest {
    @Test public void zeroIsAResultAndDoesNotRunTheControlAgain() {
        OptionsDB button = new OptionsDB();
        OptionRowCounters counters = new OptionRowCounters();
        counters.put(button, 135329, "0");
        assertEquals("0", counters.getOrCalculate(button, 135329, () -> {
            fail("control executed twice");
            return "1";
        }));
    }

    @Test public void distinctRowsAndControlTypesHaveIndependentResults() {
        OptionsDB first = new OptionsDB();
        OptionsDB second = new OptionsDB();
        OptionRowCounters counters = new OptionRowCounters();
        counters.put(first, 160568, "1/2");
        counters.put(second, 160568, "3/4");
        assertEquals("3/4", counters.getOrCalculate(second, 160568, () -> "missing"));
        assertEquals("1/2", counters.getOrCalculate(first, 160568, () -> "missing"));
        assertEquals("fallback", counters.getOrCalculate(first, 135330, () -> "fallback"));
    }

    @Test public void aPartialRefreshDoesNotUseDataFromThePreviousPass() {
        OptionsDB button = new OptionsDB();
        OptionRowCounters first = new OptionRowCounters();
        first.put(button, 138341, "2");
        OptionRowCounters next = new OptionRowCounters();
        assertEquals("3", next.getOrCalculate(button, 138341, () -> "3"));
    }
}
