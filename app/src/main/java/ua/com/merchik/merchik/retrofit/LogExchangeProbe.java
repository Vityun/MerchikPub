package ua.com.merchik.merchik.retrofit;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

import okhttp3.Interceptor;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import retrofit2.Invocation;
import ua.com.merchik.merchik.Options.OvertimeOfferPolicy;
import ua.com.merchik.merchik.data.UploadToServ.LogUploadToServ;
import ua.com.merchik.merchik.database.realm.tables.LogRealm;

public final class LogExchangeProbe {
    private static final String SURVEY = String.valueOf(LogRealm.WORKLOAD_SURVEY_THEME);
    private static final String TAG = "LOG_SAVE_" + SURVEY + "/";
    private static final String OVERTIME = String.valueOf(OvertimeOfferPolicy.ACHIEVEMENT_THEME);
    private static final String OVERTIME_TAG = "LOG_SAVE_" + OVERTIME + "/";
    private static final long MAX_REPLY_BYTES = 1024L * 1024L;
    private static final Pattern CREDENTIAL = Pattern.compile(
            "session|sessid|token|password|passwd|cookie|authorization|api_?key", Pattern.CASE_INSENSITIVE);

    private LogExchangeProbe() {}

    public static JsonObject listRequest() {
        JsonObject request = new JsonObject();
        request.addProperty("mod", "log");
        request.addProperty("act", "list");
        return request;
    }

    static Response traceSave(Interceptor.Chain chain, BiConsumer<String, String> log) throws IOException {
        Request request = chain.request();
        boolean survey = false;
        List<String> overtimeIds = new ArrayList<>();
        try {
            survey = traceLogParts(request, log, overtimeIds);
        } catch (IOException | RuntimeException e) {
            log.accept("LOG_SAVE/REQUEST_ERROR", " error=" + e.getClass().getSimpleName());
        }
        if (!survey && overtimeIds.isEmpty()) return chain.proceed(request);

        Response response;
        try {
            response = chain.proceed(request);
        } catch (IOException e) {
            if (survey) log.accept(TAG + "ERROR", " error=" + e.getClass().getSimpleName());
            if (!overtimeIds.isEmpty()) log.accept(OVERTIME_TAG + "ERROR", " error=" + e.getClass().getSimpleName());
            throw e;
        }
        // Peek before Gson converts the reply. Retrofit must still read the original body.
        String status = " http=" + response.code();
        try (ResponseBody copy = response.peekBody(MAX_REPLY_BYTES + 1)) {
            if (copy.contentLength() > MAX_REPLY_BYTES) {
                if (survey) log.accept(TAG + "RAW", status + " reply_exceeds_bytes=" + MAX_REPLY_BYTES);
                if (!overtimeIds.isEmpty()) log.accept(OVERTIME_TAG + "RESPONSE", status + " reply_exceeds_bytes=" + MAX_REPLY_BYTES);
            } else {
                String raw = copy.string();
                if (survey) {
                    if (CREDENTIAL.matcher(raw).find()) raw = forLog(raw, JsonParser.parseString(raw));
                    log.accept(TAG + "RAW", status + " body=" + raw);
                }
                if (!overtimeIds.isEmpty()) {
                    JsonObject reply = JsonParser.parseString(raw).getAsJsonObject();
                    JsonElement receipts = reply.get("log");
                    for (String id : overtimeIds) {
                        JsonElement receipt = receipts != null && receipts.isJsonObject()
                                ? receipts.getAsJsonObject().get(id) : null;
                        log.accept(OVERTIME_TAG + "RESPONSE", status + " element_id=" + id
                                + " state=" + reply.get("state") + " receipt=" + fields(receipt, "ID", "id", "state", "code_dad2"));
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            log.accept(survey ? TAG + "RAW_ERROR" : OVERTIME_TAG + "RESPONSE_ERROR",
                    status + " error=" + e.getClass().getSimpleName());
        }
        return response;
    }

    private static String fields(JsonElement row, String... names) {
        if (row == null || !row.isJsonObject()) return "missing";
        JsonObject selected = new JsonObject();
        for (String name : names) {
            JsonElement value = row.getAsJsonObject().get(name);
            if (value != null && value.isJsonPrimitive()) selected.add(name, value);
        }
        return selected.toString();
    }

    private static boolean traceLogParts(Request request, BiConsumer<String, String> log,
                                         List<String> overtimeIds) throws IOException {
        Invocation invocation = request.tag(Invocation.class);
        if (invocation == null || !(request.body() instanceof MultipartBody)) return false;
        MultipartBody body = (MultipartBody) request.body();
        boolean found = false;
        // LOG has one data[] part per row. Read the actual encoded part, not a reserialized DTO.
        for (Object arg : invocation.arguments()) {
            if (!(arg instanceof List)) continue;
            List<?> rows = (List<?>) arg;
            if (rows.size() != body.size()) continue;
            for (int i = 0; i < rows.size(); i++) {
                Object row = rows.get(i);
                if (!(row instanceof LogUploadToServ)) continue;
                LogUploadToServ upload = (LogUploadToServ) row;
                if (!SURVEY.equals(upload.getTp()) && !OVERTIME.equals(upload.getTp())) continue;
                Buffer part = new Buffer();
                body.part(i).body().writeTo(part);
                if (OVERTIME.equals(upload.getTp())) {
                    log.accept(OVERTIME_TAG + "REQUEST", " data[]=" + fields(JsonParser.parseString(part.readUtf8()),
                            "element_id", "tp", "code_dad2", "obj_id", "obj_id2"));
                    overtimeIds.add(upload.getElement_id());
                    continue;
                }
                log.accept(TAG + "REQUEST", " part=" + (i + 1) + "/" + rows.size() + " data[]=" + part.readUtf8());
                found = true;
            }
        }
        return found;
    }

    public static String forLog(String raw, JsonElement response) {
        return maskCredentials(response) ? response.toString() : raw;
    }

    private static boolean maskCredentials(JsonElement value) {
        boolean changed = false;
        if (value.isJsonArray()) {
            for (JsonElement item : value.getAsJsonArray()) changed |= maskCredentials(item);
        } else if (value.isJsonObject()) {
            for (Map.Entry<String, JsonElement> field : value.getAsJsonObject().entrySet()) {
                JsonElement child = field.getValue();
                if (child.isJsonNull()) continue;
                if (CREDENTIAL.matcher(field.getKey()).find()) {
                    field.setValue(new JsonPrimitive("[redacted]"));
                    changed = true;
                } else {
                    changed |= maskCredentials(child);
                }
            }
        }
        return changed;
    }
}
