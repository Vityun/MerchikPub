package ua.com.merchik.merchik.Activities;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.navigation.NavigationView;
import com.google.gson.JsonObject;

import java.io.IOException;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.ServerExchange.RnoVisitDataExchange;
import ua.com.merchik.merchik.ServerExchange.TablesExchange.OptionsExchange;
import ua.com.merchik.merchik.Utils.CodeGenerator;
import ua.com.merchik.merchik.data.RealmModels.AppUsersDB;
import ua.com.merchik.merchik.database.realm.tables.AppUserRealm;
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder;
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;
import ua.com.merchik.merchik.toolbar_menus;

public class MenuMainActivity extends toolbar_menus {
    private enum Probe {
        OPTIONS("OPTIONS_BY_DAD2_TEST", "plan / options_list"),
        MANUFACTURERS("MANUFACTURER_FIELDS_TEST", "data_list / tovar_manufacturer_list");

        final String tag, title;
        Probe(String tag, String title) { this.tag = tag; this.title = title; }
    }
    private static final String TEST_DAD2 = "1261126041569061574";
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
            Probe shortClickProbe = "ua.com.merchik.merchik_test".equals(getPackageName())
                    ? Probe.MANUFACTURERS : Probe.OPTIONS;
            test.setOnClickListener(button -> requestTest(shortClickProbe));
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

    private void requestTest(Probe probe) {
        if (activeRequest != null) return;
        try {
            if (probe == Probe.MANUFACTURERS) {
                activeRequest = RetrofitBuilder.getRetrofitInterface().probeTradeMarkFields();
            } else {
                JsonObject request = OptionsExchange.createRequest(null, null, TEST_DAD2);
                RnoVisitDataExchange.authorizeTargetedRequest(request);
                logResult(probe, "REQUEST plan/options_list code_dad2=" + TEST_DAD2);
                activeRequest = RetrofitBuilder.getRetrofitInterface()
                        .rawMobileAppResponse(RetrofitBuilder.contentType, request);
            }
            activeRequest.enqueue(new Callback<ResponseBody>() {
                @Override
                public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                    String status = "HTTP " + response.code();
                    try (ResponseBody body = response.isSuccessful() ? response.body() : response.errorBody()) {
                        if (call.isCanceled()) return;
                        if (probe == Probe.MANUFACTURERS && (!response.isSuccessful() || body == null)) {
                            deliverResult(call, probe, false, status + "\nСписок не отримано.");
                            return;
                        }
                        String raw = body == null ? "" : body.string();
                        if (probe == Probe.MANUFACTURERS) {
                            String summary = TradeMarkFieldsProbe.describe(raw);
                            deliverResult(call, probe, true, status + "\n" + summary);
                            return;
                        }
                        Globals.writeToMLOG("INFO", probe.tag + "/RAW", raw);
                        CoordOnMapProbe.logChunks(raw, (part, chunk) ->
                                Log.i(probe.tag, "RAW[" + part + "] " + chunk));
                        deliverResult(call, probe, response.isSuccessful() && !raw.isEmpty(),
                                status + (raw.isEmpty() ? "\nПорожня відповідь."
                                        : "\nВідповідь записано в m_log і Logcat: " + probe.tag));
                    } catch (IOException | RuntimeException error) {
                        deliverResult(call, probe, false, status + "\nНе вдалося обробити відповідь: "
                                + error.getClass().getSimpleName());
                    }
                }

                @Override
                public void onFailure(Call<ResponseBody> call, Throwable error) {
                    deliverResult(call, probe, false,
                            "Не вдалося отримати відповідь: " + error.getClass().getSimpleName());
                }
            });
        } catch (RuntimeException error) {
            finishProbe(probe, false, "Не вдалося виконати запит: " + error.getClass().getSimpleName());
        }
    }

    private void deliverResult(Call<ResponseBody> call, Probe probe, boolean ok, String message) {
        runOnUiThread(() -> {
            if (call == activeRequest) finishProbe(probe, ok, message);
        });
    }

    private void finishProbe(Probe probe, boolean ok, String message) {
        activeRequest = null;
        logResult(probe, message);
        if (isFinishing() || isDestroyed()) return;
        new MessageDialogBuilder(this)
                .setTitle(probe.title)
                .setStatus(ok ? DialogStatus.INFO : DialogStatus.ERROR)
                .setMessage(message)
                .show();
    }

    private static void logResult(Probe probe, String message) {
        for (String line : message.split("\n")) Log.i(probe.tag, line);
        Globals.writeToMLOG("INFO", probe.tag, message);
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
