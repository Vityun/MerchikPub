package ua.com.merchik.merchik.data.RetrofitResponse.tables;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import org.junit.Test;

import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.retrofit.CleanStringAdapter;
import ua.com.merchik.merchik.retrofit.FlexibleIntegerTypeAdapter;
import ua.com.merchik.merchik.retrofit.FlexibleLongTypeAdapter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class LogListResponseTest {
    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(String.class, new CleanStringAdapter())
            .registerTypeAdapter(Integer.class, new FlexibleIntegerTypeAdapter(null))
            .registerTypeAdapter(Long.class, new FlexibleLongTypeAdapter(null))
            .create();

    @Test public void importsSurveyAuthorFromServerOrLegacyField() {
        LogDB survey = gson.fromJson("{\"state\":true,\"list\":[{\"ID\":\"42\",\"tp\":\"777\","
                + "\"user_id\":\"229169\",\"dt_action\":\"1797623619\"}]}", LogListResponse.class).list.get(0);
        assertEquals(Integer.valueOf(777), survey.getTp());
        assertEquals(Integer.valueOf(229169), survey.getAuthor());
        assertEquals(Integer.valueOf(229169), parseRow(",\"author\":229169").getAuthor());
        assertNull(parseRow(",\"user_id\":null").getAuthor());
        assertNull(parseRow("").getAuthor());
    }

    @Test public void importsCodeDad2AndNullAdditionalData() {
        LogDB row = parseRow(",\"code_dad2\":\"0\",\"additional_data\":null");
        assertEquals(Integer.valueOf(1285), row.getTp());
        assertEquals("0", row.getCode_dad2());
        assertNull(row.getAdditional_data());

        LogDB legacy = parseRow("");
        assertNull(legacy.getCode_dad2());
        assertNull(legacy.getAdditional_data());
    }

    @Test public void keepsCodeDad2AndTextWithoutChangingTheirContents() {
        LogDB row = parseRow(",\"code_dad2\":\"01261126042122061680\",\"additional_data\":\" &#039; \"");
        assertEquals("01261126042122061680", row.getCode_dad2());
        assertEquals(" &#039; ", row.getAdditional_data());
    }

    @Test public void storesStructuredAdditionalDataAsJsonText() {
        for (String data : new String[]{"{\"nested\":[1,null,true]}", "[0,{\"field\":\"value\"}]"}) {
            LogDB row = parseRow(",\"additional_data\":" + data);
            assertEquals(JsonParser.parseString(data), JsonParser.parseString(row.getAdditional_data()));
        }
    }

    private LogDB parseRow(String fields) {
        return gson.fromJson("{\"state\":true,\"list\":[{\"ID\":\"1234\",\"tp\":\"1285\"" + fields + "}]}",
                LogListResponse.class).list.get(0);
    }
}
