package ua.com.merchik.merchik.Activities;

import static ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanPremiumNoticeKt.showWorkPlanPremiumPreview;

import android.os.Bundle;
import android.util.AtomicFile;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.navigation.NavigationView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ua.com.merchik.merchik.BuildConfig;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.Utils.CodeGenerator;
import ua.com.merchik.merchik.data.RealmModels.AppUsersDB;
import ua.com.merchik.merchik.database.realm.tables.AppUserRealm;
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder;
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;
import ua.com.merchik.merchik.toolbar_menus;

public class MenuMainActivity extends toolbar_menus {
    private static final String PROBE_TAG = "LOG_LIST_TEST";
    private static final String PROBE_RAW_FILE = "log_list_test.raw.json";
    private Call<ResponseBody> activeRequest;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.toolbar_new);
        setSupportActionBar((Toolbar) findViewById(R.id.my_toolbar));
        getSupportActionBar().setDisplayShowTitleEnabled(false);
        ((TextView) findViewById(R.id.activity_title)).setText(R.string.title_activity_menu_main);
        new ViewModelProvider(this).get(CronchikViewModel.class);

        try {
            View test = findViewById(R.id.fab);
            test.setOnClickListener(button -> {
                if (BuildConfig.DEBUG) requestLogList();
//                else showWorkPlanPremiumPreview(this);
            });
            test.setOnLongClickListener(button -> {
                testLong();
                return true;
            });
            NavigationView navigation = findViewById(R.id.nav_view);
            initDrawerStuff(findViewById(R.id.drawer_layout), findViewById(R.id.my_toolbar), navigation);
            navigation.setCheckedItem(R.id.nav_home);
        } catch (Exception e) {
            globals.alertDialogMsg(this, "ОшибкаMain: " + e);
        }
    }

    private void testLong() {
        AppUsersDB appUsersDB = AppUserRealm.getAppUser();
        if (appUsersDB != null && appUsersDB.getUserId() != 172906) {
            String res = CodeGenerator.getCode();
            Toast.makeText(getApplicationContext(), "" + res, Toast.LENGTH_LONG).show();
        }
    }

    private void requestLogList() {
        if (activeRequest != null) return;
        final int requestUser = Globals.getCurrentUserId();
        final String requestSession = Globals.getCurrentSessionId();
        if (requestUser <= 0) {
            finishProbe(false, "Спочатку увійдіть у застосунок.");
            return;
        }
        try {
            JsonObject request = new JsonObject();
            request.addProperty("mod", "log");
            request.addProperty("act", "list");
            request.addProperty("dt_change_from", "0");
            Globals.writeToMLOG("INFO", PROBE_TAG + "/REQUEST", request.toString());
            activeRequest = RetrofitBuilder.getSilentRetrofitInterface()
                    .rawMobileAppResponse(RetrofitBuilder.contentType, request);
            activeRequest.enqueue(new Callback<ResponseBody>() {
                @Override
                public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                    String status = "HTTP " + response.code();
                    String rawLocation = "\nСира відповідь: " + PROBE_RAW_FILE;
                    try (ResponseBody body = response.isSuccessful() ? response.body() : response.errorBody()) {
                        if (call.isCanceled()) return;
                        byte[] raw = body == null ? new byte[0] : body.bytes();
                        if (call.isCanceled()) return;
                        if (requestUser != Globals.getCurrentUserId()
                                || !Objects.equals(requestSession, Globals.getCurrentSessionId())) {
                            deliverResult(call, false, status + "\nСесія змінилася. Відповідь не записано.");
                            return;
                        }
                        saveLogListReply(raw);
                        if (!response.isSuccessful() || raw.length == 0) {
                            deliverResult(call, false, status + (raw.length == 0 ? "\nПорожня відповідь." : "") + rawLocation);
                            return;
                        }
                        JsonElement json = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8));
                        JsonElement list = json.isJsonObject() ? json.getAsJsonObject().get("list") : null;
                        boolean hasList = list != null && list.isJsonArray();
                        int count = hasList ? list.getAsJsonArray().size() : 0;
                        CoordOnMapProbe.logChunks(CoordOnMapProbe.describe(json, count), (part, chunk) ->
                                Globals.writeToMLOG("INFO", PROBE_TAG + "/SCHEMA[" + part + "]", chunk));
                        boolean ok = !CoordOnMapProbe.failed(json) && hasList;
                        deliverResult(call, ok, status + "\nstate=" + CoordOnMapProbe.flag(json, "state")
                                + (hasList ? "\nКількість записів: " + count : "\nСписок записів відсутній.")
                                + rawLocation);
                    } catch (JsonParseException error) {
                        deliverResult(call, false, status + "\nНекоректний JSON." + rawLocation);
                    } catch (IOException | RuntimeException error) {
                        deliverResult(call, false, status + "\nНе вдалося прочитати або зберегти відповідь: "
                                + error.getClass().getSimpleName());
                    }
                }

                @Override
                public void onFailure(Call<ResponseBody> call, Throwable error) {
                    deliverResult(call, false,
                            "Не вдалося отримати відповідь: " + error.getClass().getSimpleName());
                }
            });
        } catch (RuntimeException error) {
            finishProbe(false, "Не вдалося виконати запит: " + error.getClass().getSimpleName());
        }
    }

    private void saveLogListReply(byte[] raw) throws IOException {
        // Keep potential session data out of the app logs that users can export.
        AtomicFile file = new AtomicFile(new File(getCacheDir(), PROBE_RAW_FILE));
        FileOutputStream output = file.startWrite();
        try {
            output.write(raw);
            file.finishWrite(output);
        } catch (IOException | RuntimeException error) {
            file.failWrite(output);
            throw error;
        }
    }

    private void deliverResult(Call<ResponseBody> call, boolean ok, String message) {
        runOnUiThread(() -> {
            if (call == activeRequest) finishProbe(ok, message);
        });
    }

    private void finishProbe(boolean ok, String message) {
        activeRequest = null;
        Globals.writeToMLOG(ok ? "INFO" : "ERROR", PROBE_TAG, message);
        if (isFinishing() || isDestroyed()) return;
        new MessageDialogBuilder(this)
                .setTitle("log / list")
                .setStatus(ok ? DialogStatus.INFO : DialogStatus.ERROR)
                .setMessage(message)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (activeRequest != null) {
            activeRequest.cancel();
            activeRequest = null;
        }
        super.onDestroy();
    }
}
