package ua.com.merchik.merchik.Activities.PremiumActivity.PremiumTable;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

import ua.com.merchik.merchik.Options.Controls.PremiumPercentagePolicy;
import ua.com.merchik.merchik.data.RetrofitResponse.tables.Premial.PremiumPremium.Detailed;

/** A read-only snapshot for one premium period. Never merge these rows into the working visit. */
public final class PremiumAdjustments {
    private final Map<Long, Adjustment> byVisit = new HashMap<>();

    static final class Adjustment {
        final int percent;
        final boolean noReclamations;
        final long changed;

        Adjustment(int percent, boolean noReclamations, long changed) {
            this.percent = percent;
            this.noReclamations = noReclamations;
            this.changed = changed;
        }
    }

    public static boolean isReport(Detailed row) {
        // A task or a complaint in the same table can also refer to this visit.
        return row != null && row.codeDad2 != null && row.codeDad2 > 0 && row.docNom != null
                && row.docNom.trim().regionMatches(true, 0, "АОи-", 0, 4);
    }

    Adjustment find(Detailed row) {
        Adjustment value = isReport(row) ? byVisit.get(row.codeDad2) : null;
        return value != null && value.percent != 0 ? value : null;
    }

    public static PremiumAdjustments read(Reader source, int userId) throws IOException {
        PremiumAdjustments result = new PremiumAdjustments();
        boolean success = false, needsAuth = false, hasList = false;
        try (JsonReader reader = new JsonReader(source)) {
            reader.beginObject();
            while (reader.hasNext()) {
                switch (reader.nextName()) {
                    case "state" -> success = flag(reader);
                    case "need_auth" -> needsAuth = flag(reader);
                    case "list" -> {
                        if (reader.peek() != JsonToken.BEGIN_ARRAY) {
                            reader.skipValue();
                            continue;
                        }
                        hasList = true;
                        reader.beginArray();
                        while (reader.hasNext()) {
                            if (reader.peek() == JsonToken.BEGIN_OBJECT) result.readRow(reader, userId);
                            else reader.skipValue();
                        }
                        reader.endArray();
                    }
                    default -> reader.skipValue();
                }
            }
            reader.endObject();
            if (!success || needsAuth || !hasList || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new IOException("Invalid plan/options_list response");
            }
        }
        return result;
    }

    private void readRow(JsonReader reader, int userId) throws IOException {
        long dad2 = 0, owner = 0, option = 0, changed = 0;
        String percent = null;
        boolean noReclamations = false, deleted = false;
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            if (option != 0 && option != 135061) {
                reader.skipValue();
                continue;
            }
            switch (key) {
                case "option_id" -> option = number(reader);
                case "code_dad2" -> dad2 = number(reader);
                case "user_id" -> owner = number(reader);
                case "dt_change" -> changed = number(reader);
                case "amount_max" -> percent = scalar(reader);
                case "amount_min" -> noReclamations = "0".equals(scalar(reader));
                case "deleted" -> deleted = flag(reader);
                default -> reader.skipValue();
            }
        }
        reader.endObject();
        if (option != 135061 || dad2 <= 0 || userId <= 0 || owner != userId) return;
        Adjustment previous = byVisit.get(dad2);
        if (previous == null || changed >= previous.changed) {
            int value = deleted ? 0 : PremiumPercentagePolicy.readPercent(percent);
            byVisit.put(dad2, new Adjustment(value, noReclamations, changed));
        }
    }

    private static String scalar(JsonReader reader) throws IOException {
        return switch (reader.peek()) {
            case STRING, NUMBER -> reader.nextString().trim();
            case BOOLEAN -> Boolean.toString(reader.nextBoolean());
            default -> {
                reader.skipValue();
                yield null;
            }
        };
    }

    private static boolean flag(JsonReader reader) throws IOException {
        String value = scalar(reader);
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }

    private static long number(JsonReader reader) throws IOException {
        String value = scalar(reader);
        if (value == null) return 0;
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
