package ua.com.merchik.merchik.Options;

import java.util.IdentityHashMap;
import java.util.function.Supplier;

import ua.com.merchik.merchik.data.RealmModels.OptionsDB;

/** One loadOptionRows pass. Sorting the detached buttons preserves their identity. */
public final class OptionRowCounters {
    private final IdentityHashMap<OptionsDB, Counter> values = new IdentityHashMap<>();

    void put(OptionsDB button, int controlId, String text) {
        if (text != null) values.put(button, new Counter(controlId, text));
    }

    public String getOrCalculate(OptionsDB button, int expectedControl, Supplier<String> fallback) {
        Counter value = values.get(button);
        if (value != null && value.controlId == expectedControl) return value.text;
        return fallback.get();
    }

    private static final class Counter {
        final int controlId;
        final String text;

        Counter(int controlId, String text) {
            this.controlId = controlId;
            this.text = text;
        }
    }
}
