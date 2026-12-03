package ua.com.merchik.merchik.Utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Objects;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers.FaceSaveGuard;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.data.RealmModels.TovarDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.ReportPrepareServer;

public final class RpFaceAudit {
    public enum Source {
        PLUS("+"), MINUS("-"), MANUAL("manual"), TRANSFER("transfer"), HISTORY("history");

        private final String label;
        Source(String label) { this.label = label; }
    }

    private RpFaceAudit() {}

    public static String change(ReportPrepareDB row, String before, Source source, Long fromDad2) {
        String after = row.getFace();
        if (Objects.equals(before, after)) return null;
        return "EDIT dad2=" + row.getCodeDad2() + " tovar_id=" + row.getTovarId()
                + " element_id=" + row.getID() + " source=" + source.label
                + " old_face=" + display(before) + " new_face=" + display(after)
                + (fromDad2 == null ? "" : " source_dad2=" + fromDad2);
    }

    private static String display(String value) {
        return "".equals(value) ? "\"\"" : String.valueOf(value);
    }

    public static void write(String message) {
        if (message == null) return;
        try {
            Globals.writeToMLOG("INFO", "RP_FACE", message);
        } catch (RuntimeException ignored) {
            // Diagnostics must not interrupt a save or upload.
        }
    }

    public static void upload(JsonObject request, String route) {
        sentRows(request, route, RpFaceAudit::write);
    }

    public static void downloaded(ReportPrepareServer response, Function<String, TovarDB> productById,
                                  BiFunction<String, String, List<ReportPrepareDB>> storedRows,
                                  Consumer<String> log) {
        for (Map.Entry<Integer, String> candidate : response.getRawFaceCandidates().entrySet()) {
            try {
                ReportPrepareDB incoming = response.getList().get(candidate.getKey());
                String dad2 = incoming.getCodeDad2(), productId = incoming.getTovarId();
                TovarDB product = productId == null ? null : productById.apply(productId);
                int limit = FaceSaveGuard.inputLimitForProduct(product);
                String raw = candidate.getValue();
                if (!FaceValue.exceedsInputLimit(raw, limit)) continue;

                String prefix = "DOWNLOAD dad2=" + dad2 + " tovar_id=" + productId
                        + " element_id=" + incoming.getID() + " server_face=" + raw.trim()
                        + " limit=" + limit + " manufacturer_id="
                        + (product == null ? "<unknown>" : product.getManufacturerId());
                List<ReportPrepareDB> stored = storedRows.apply(dad2, productId);
                if (stored.isEmpty()) log.accept(prefix + " rp_face=<missing>");
                for (ReportPrepareDB row : stored)
                    log.accept(prefix + " rp_face=" + display(row.getFace()) + " rp_id=" + row.getID());
            } catch (RuntimeException ignored) {
                // A diagnostic lookup must not affect the merge, acknowledgement or watermark.
            }
        }
    }

    static void sentRows(JsonObject request, String route, Consumer<String> log) {
        JsonElement data = request.get("data");
        if (data == null || !data.isJsonArray()) return;
        for (JsonElement element : data.getAsJsonArray()) {
            if (!element.isJsonObject()) continue;
            JsonObject row = element.getAsJsonObject();
            log.accept("SEND dad2=" + field(row, "code_dad2") + " tovar_id=" + field(row, "tovar_id")
                    + " element_id=" + field(row, "element_id") + " face=" + field(row, "face")
                    + " route=" + route);
        }
    }

    private static String field(JsonObject row, String name) {
        JsonElement value = row.get(name);
        if (value == null) return "<missing>";
        return value.isJsonPrimitive() ? display(value.getAsString()) : value.toString();
    }
}
