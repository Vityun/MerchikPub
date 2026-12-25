package ua.com.merchik.merchik.retrofit;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import okhttp3.Interceptor;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.ResponseBody;
import okio.Buffer;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.UploadToServ.LogUploadToServ;

import static org.junit.Assert.*;

public class LogExchangeProbeTest {
    @Test public void diagnosticRequestHasNoWatermarkOrFilters() {
        assertEquals(JsonParser.parseString("{\"mod\":\"log\",\"act\":\"list\"}"), LogExchangeProbe.listRequest());
    }

    @Test public void preservesOriginalFieldsTypesAndFormatting() {
        String raw = "{\"state\":true, \"list\":[{\"tp\":\"777\",\"author\":null,\"user_id\":229169}]}\n";
        assertEquals(raw, LogExchangeProbe.forLog(raw, JsonParser.parseString(raw)));
    }

    @Test public void masksSessionsWithoutLosingAuthorOrTopic() {
        String raw = "{\"auth\":true,\"list\":[{\"session\":\"secret1\",\"tp\":777,\"author\":\"229169\"},"
                + "{\"additional_data\":{\"access_token\":\"secret2\"},\"author\":null}]}";
        JsonElement response = JsonParser.parseString(raw);
        String logged = LogExchangeProbe.forLog(raw, response);
        assertFalse(logged.contains("secret"));
        JsonObject row = JsonParser.parseString(logged).getAsJsonObject().getAsJsonArray("list")
                .get(0).getAsJsonObject();
        assertEquals(777, row.get("tp").getAsInt());
        assertEquals("229169", row.get("author").getAsString());
    }

    private final List<String> trace = new ArrayList<>();
    private final List<String> overtime = new ArrayList<>();
    private final List<String> parts = new ArrayList<>();
    private int sends;

    private Response<JsonObject> save(int status, String raw, LogUploadToServ... rows) throws IOException {
        Interceptor transport = chain -> {
            sends++;
            MultipartBody body = (MultipartBody) chain.request().body();
            for (MultipartBody.Part item : body.parts()) {
                Buffer buffer = new Buffer();
                item.body().writeTo(buffer);
                parts.add(buffer.readUtf8());
            }
            if (raw == null) throw new IOException("transport failed");
            return new okhttp3.Response.Builder().protocol(Protocol.HTTP_1_1).request(chain.request())
                    .code(status).message("test").body(ResponseBody.create(null, raw)).build();
        };
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(ExchangeRequestTiming::dispatch)
                .addInterceptor(transport).build();
        RetrofitInterface api = new Retrofit.Builder().baseUrl("https://example.invalid/")
                .addConverterFactory(GsonConverterFactory.create())
                .callFactory(ExchangeRequestTiming.calls(client, () -> 0L, (time, stage, details) -> {
                    if (stage.startsWith("LOG_SAVE_777/")) trace.add(stage + " " + details);
                    if (stage.startsWith("LOG_SAVE_1378/")) overtime.add(stage + " " + details);
                })).build().create(RetrofitInterface.class);
        return api.LOG("log", "save", Arrays.asList(rows)).execute();
    }

    private static LogUploadToServ row(String id, String topic) {
        return new LogUploadToServ(id, "2000", "answer " + topic, topic, "42", "17",
                "2", "2050", "1", null);
    }

    @Test public void tracesOnlySurveyPartAndUnmodifiedReplyOnce() throws IOException {
        String raw = "{ \"log\": {\"23\":{\"ID\":\"456\"}} }\n";
        Response<JsonObject> reply = save(200, raw, row("22", "1285"), row("23", "777"));
        assertEquals(1, sends);
        assertEquals(JsonParser.parseString(raw), reply.body());
        assertEquals(2, trace.size());
        assertTrue(trace.get(0).startsWith("LOG_SAVE_777/REQUEST "));
        assertTrue(trace.get(0).endsWith("data[]=" + parts.get(1)));
        assertFalse(trace.get(0).contains("answer 1285"));
        assertTrue(trace.get(1).startsWith("LOG_SAVE_777/RAW "));
        assertTrue(trace.get(1).endsWith("http=200 body=" + raw));
        assertEquals(trace.get(0).split(" ")[1], trace.get(1).split(" ")[1]);
    }

    @Test public void otherTopicsProduceNoSurveyTrace() throws IOException {
        save(200, "{}", row("1", "1378"), row("2", "1285"));
        assertTrue(trace.isEmpty());
    }

    @Test public void tracesOvertimeFromEncodedPartAndOnlyItsReceiptInMixedBatch() throws IOException {
        LogDB choice = new LogDB(54, 2000L, "private comment", 1378, "42", 17,
                1041226031282061812L, 40, null, null, null);
        choice.setCode_dad2("1041226031282061812");
        choice.setObj_id2("0");
        choice.setAdditional_data("private data");
        String raw = "{\"log\":{\"54\":{\"ID\":\"456\"},\"23\":{\"ID\":\"789\"}}}";
        Response<JsonObject> reply = save(200, raw, row("23", "777"), LogUploadToServ.forExchange(choice, 2050));
        assertEquals(1, sends);
        assertEquals(JsonParser.parseString(raw), reply.body());
        assertEquals(2, trace.size());
        assertEquals(2, overtime.size());
        assertTrue(overtime.get(0).startsWith("LOG_SAVE_1378/REQUEST "));
        assertTrue(overtime.get(0).contains("\"code_dad2\":\"1041226031282061812\""));
        assertTrue(overtime.get(0).contains("\"obj_id2\":\"0\""));
        assertFalse(overtime.get(0).contains("private"));
        assertTrue(overtime.get(1).contains("element_id=54"));
        assertTrue(overtime.get(1).contains("\"ID\":\"456\""));
        assertFalse(overtime.get(1).contains("789"));
    }

    @Test public void overtimeProbeDoesNotConsumeAnHttpError() throws IOException {
        Response<JsonObject> reply = save(503, "service unavailable", row("54", "1378"));
        assertEquals("service unavailable", reply.errorBody().string());
        assertTrue(overtime.get(1).contains("http=503"));
        assertEquals(1, sends);
    }

    @Test public void httpErrorBodyRemainsReadable() throws IOException {
        String raw = "service unavailable";
        Response<JsonObject> reply = save(503, raw, row("1", "777"));
        assertEquals(raw, reply.errorBody().string());
        assertTrue(trace.get(1).endsWith("http=503 body=" + raw));
    }

    @Test public void networkFailurePropagatesWithoutRetry() {
        assertThrows(IOException.class, () -> save(0, null, row("1", "777")));
        assertEquals(1, sends);
        assertTrue(trace.get(1).startsWith("LOG_SAVE_777/ERROR "));
    }
}
