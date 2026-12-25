package ua.com.merchik.merchik.ServerExchange;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import okhttp3.MultipartBody;
import okhttp3.Request;
import okio.Buffer;
import org.junit.Test;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.io.IOException;
import java.util.Collections;

import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.UploadToServ.LogUploadToServ;
import ua.com.merchik.merchik.retrofit.CleanStringAdapter;
import ua.com.merchik.merchik.retrofit.RetrofitInterface;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LogUploadToServTest {
    private static final long DAD2 = 1041226031282061812L;
    private static final String COMMENT = "Plan: 78 min. Actual: 193 min.";
    private final Gson snapshotGson = new Gson();
    private final Gson wireGson = new GsonBuilder().registerTypeAdapter(String.class, new CleanStringAdapter()).create();
    private final RetrofitInterface api = new Retrofit.Builder().baseUrl("https://example.invalid/")
            .addConverterFactory(GsonConverterFactory.create(wireGson)).build().create(RetrofitInterface.class);

    @Test public void bothLogSavePathsSendVisitCodeAndCommentFor1378() throws IOException {
        LogDB row = event(1378);
        row.setCode_dad2(String.valueOf(DAD2));
        row.setObj_id2("1");

        for (LogUploadToServ upload : new LogUploadToServ[]{LogUploadToServ.forExchange(row, 2050), afterSnapshot(row)}) {
            JsonObject payload = logSavePart(upload);
            assertTrue(payload.get("code_dad2").getAsJsonPrimitive().isString());
            assertEquals(String.valueOf(DAD2), payload.get("code_dad2").getAsString());
            assertEquals("1", payload.get("obj_id2").getAsString());
            assertEquals(COMMENT, payload.get("comments").getAsString());
            assertFalse(payload.has("additional_data"));
        }
    }

    @Test public void bothPathsRecoverMissingOvertimeCodeAndKeepZeroAnswer() throws IOException {
        LogDB row = event(1378);
        row.setObj_id2("0");
        for (String missing : new String[]{null, "", " ", "0", "null"}) {
            row.setCode_dad2(missing);
            for (LogUploadToServ upload : new LogUploadToServ[]{LogUploadToServ.forExchange(row, 2050), afterSnapshot(row)}) {
                JsonObject payload = logSavePart(upload);
                assertEquals(String.valueOf(DAD2), payload.get("code_dad2").getAsString());
                assertEquals(String.valueOf(DAD2), payload.get("obj_id").getAsString());
                assertEquals("0", payload.get("obj_id2").getAsString());
            }
        }
    }

    @Test public void explicitVisitCodeTakesPriorityOverObjectId() throws IOException {
        LogDB row = event(1378);
        row.setCode_dad2(String.valueOf(DAD2));
        row.setObj_id(15L);
        assertEquals(String.valueOf(DAD2), logSavePart(afterSnapshot(row)).get("code_dad2").getAsString());
    }

    @Test public void bothPathsPassAdditionalDataIfPresentFor1378() throws IOException {
        LogDB row = event(1378);
        row.setCode_dad2(String.valueOf(DAD2));
        row.setAdditional_data("{\"value\":1}");

        assertEquals(row.getAdditional_data(), logSavePart(LogUploadToServ.forExchange(row, 2050))
                .get("additional_data").getAsString());
        assertEquals(row.getAdditional_data(), logSavePart(afterSnapshot(row)).get("additional_data").getAsString());
    }

    @Test public void anotherThemeKeepsTheExistingPayloadInEachPath() throws IOException {
        LogDB row = event(1285);
        row.setCode_dad2(String.valueOf(DAD2));
        row.setAdditional_data("ignored");
        LogUploadToServ oldExchange = new LogUploadToServ("1", "2000", COMMENT, "1285", "42", "17",
                String.valueOf(DAD2), "2050", "null", "null");
        LogUploadToServ oldVisit = new LogUploadToServ("1", "2000", COMMENT, "1285", "42", "17",
                String.valueOf(DAD2), "2050", null, null);

        assertEquals(logSavePart(oldExchange), logSavePart(LogUploadToServ.forExchange(row, 2050)));
        assertEquals(logSavePart(oldVisit), logSavePart(afterSnapshot(row)));
    }

    private static LogDB event(int theme) {
        return new LogDB(1, 2000L, COMMENT, theme, "42", 17, DAD2, 40, null, null, null);
    }

    private LogUploadToServ afterSnapshot(LogDB row) {
        LogUploadToServ upload = snapshotGson.fromJson(snapshotGson.toJsonTree(LogUploadToServ.forVisitSnapshot(row)),
                LogUploadToServ.class);
        upload.setUpload_date("2050");
        return upload;
    }

    private JsonObject logSavePart(LogUploadToServ upload) throws IOException {
        Request request = api.LOG("log", "save", Collections.singletonList(upload)).request();
        assertEquals("log", request.url().queryParameter("mod"));
        assertEquals("save", request.url().queryParameter("act"));
        Buffer json = new Buffer();
        ((MultipartBody) request.body()).part(0).body().writeTo(json);
        return wireGson.fromJson(json.readUtf8(), JsonObject.class);
    }
}
