package ua.com.merchik.merchik.Activities;

import static ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.WorkPlanPremiumNoticeKt.showWorkPlanPremiumPreview;

import android.os.Bundle;
import android.util.Log;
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

import java.io.IOException;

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
    private static final String PROBE_TAG = "ADDR_LIST_TEST";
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
                if (BuildConfig.DEBUG) requestAddressList();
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

    private void requestAddressList() {
        if (activeRequest != null) return;
        final int requestUser = Globals.userId;
        try {
            JsonObject request = new JsonObject();
            request.addProperty("mod", "data_list");
            request.addProperty("act", "addr_list");
            request.addProperty("dt_change_from", "0");
            Globals.writeToMLOG("INFO", PROBE_TAG + "/REQUEST", request.toString());
            activeRequest = RetrofitBuilder.getSilentRetrofitInterface()
                    .rawMobileAppResponse(RetrofitBuilder.contentType, request);
            activeRequest.enqueue(new Callback<ResponseBody>() {
                @Override
                public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                    String status = "HTTP " + response.code();
                    String rawLocation = "\nm_log: " + PROBE_TAG + "/RAW";
                    try (ResponseBody body = response.isSuccessful() ? response.body() : response.errorBody()) {
                        if (call.isCanceled()) return;
                        String raw = body == null ? "" : body.string();
                        if (call.isCanceled()) return;
                        if (requestUser != Globals.userId) {
                            deliverResult(call, false, status + "\nКористувач змінився. Відповідь не записано.");
                            return;
                        }
                        Globals.writeToMLOG("INFO", PROBE_TAG + "/RAW", raw);
                        CoordOnMapProbe.logChunks(raw, (part, chunk) ->
                                Log.i(PROBE_TAG, "RAW[" + part + "] " + chunk));
                        if (!response.isSuccessful() || raw.isEmpty()) {
                            deliverResult(call, false, status + (raw.isEmpty() ? "\nПорожня відповідь." : "") + rawLocation);
                            return;
                        }
                        JsonElement json = JsonParser.parseString(raw);
                        JsonElement list = json.isJsonObject() ? json.getAsJsonObject().get("list") : null;
                        boolean ok = !CoordOnMapProbe.failed(json) && list != null && list.isJsonArray();
                        deliverResult(call, ok, status + (ok ? "\nКількість адрес: " + list.getAsJsonArray().size()
                                : "\nНе отримано список адрес.") + rawLocation);
                    } catch (JsonParseException error) {
                        deliverResult(call, false, status + "\nНекоректний JSON." + rawLocation);
                    } catch (IOException | RuntimeException error) {
                        deliverResult(call, false, status + "\nНе вдалося прочитати відповідь: "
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
                .setTitle("data_list / addr_list")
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
