package ua.com.merchik.merchik.Activities;

import android.os.Bundle;
import android.util.AtomicFile;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.Toolbar;
import androidx.lifecycle.ViewModelProvider;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ua.com.merchik.merchik.BuildConfig;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.OvertimeLogProbe;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.Utils.CodeGenerator;
import ua.com.merchik.merchik.data.RealmModels.AppUsersDB;
import ua.com.merchik.merchik.database.realm.tables.AppUserRealm;
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder;
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus;
import ua.com.merchik.merchik.features.main.chat.ChatNotifications;
import ua.com.merchik.merchik.retrofit.LogExchangeProbe;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;
import ua.com.merchik.merchik.toolbar_menus;

public class MenuMainActivity extends toolbar_menus {
    private static final String PROBE_TAG = "LOG_LIST_TEST";
    private static final String PROBE_RAW_FILE = "log_list_test.raw.json";
    private Call<ResponseBody> activeRequest;
    private Disposable optionsProbe;
    private Disposable overtimeProbe;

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
            if (BuildConfig.DEBUG) test.setOnClickListener(button -> ChatNotifications.showPreview(this));
            test.setOnLongClickListener(button -> {
                testLong();
                return true;
            });
            initDrawerStuff(findViewById(R.id.drawer_layout), findViewById(R.id.my_toolbar), findViewById(R.id.nav_view));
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

    private void testOvertimeLog() {
        if (overtimeProbe != null && !overtimeProbe.isDisposed()) return;
        int user = Globals.getCurrentUserId();
        String session = Globals.getCurrentSessionId();
        String title = "log / save · 1378";
        if (user <= 0 || !Globals.autoSend) {
            showProbeResult(title, false, "Увійдіть у застосунок та увімкніть автообмін.");
            return;
        }
        Toast.makeText(this, "Тест 1378: очікуємо на вигрузку журналу…", Toast.LENGTH_LONG).show();
        overtimeProbe = OvertimeLogProbe.enqueue(user, session)
                .timeout(60, TimeUnit.SECONDS, AndroidSchedulers.mainThread())
                .flatMap(sent -> {
                    checkProbeSession(user, session);
                    return RetrofitBuilder.getSilentRetrofitInterface()
                            .TEST_JSON_UPLOAD_RX(RetrofitBuilder.contentType, LogExchangeProbe.listRequest())
                            .subscribeOn(Schedulers.io())
                            .map(body -> {
                                checkProbeSession(user, session);
                                return "ДАД2: " + sent.getCode_dad2() + "\n" + OvertimeLogProbe.verify(body, sent);
                            });
                })
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(result -> {
                    Globals.writeToMLOG("INFO", OvertimeLogProbe.TAG + "/LIST", result.replace('\n', ' '));
                    showProbeResult(title, true, result);
                }, error -> {
                    String message = error instanceof TimeoutException ? "Немає підтвердження за 60 секунд."
                            : error instanceof IllegalStateException ? error.getMessage()
                            : "Помилка перевірки: " + error.getClass().getSimpleName();
                    Globals.writeToMLOG("ERROR", OvertimeLogProbe.TAG, message);
                    showProbeResult(title, false, message);
                });
    }

    private void requestPremiumOptions() {
        if (optionsProbe != null && !optionsProbe.isDisposed()) return;
        int user = Globals.getCurrentUserId();
        String session = Globals.getCurrentSessionId();
        if (user <= 0) {
            showProbeResult("plan / options_list · 135061", false, "Спочатку увійдіть у застосунок.");
            return;
        }
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Kiev"));
        Toast.makeText(this, "Запит опції 135061 за 4 тижні…", Toast.LENGTH_SHORT).show();
        optionsProbe = Observable.range(0, 4)
                .concatMapSingle(week -> {
                    checkProbeSession(user, session);
                    JsonObject request = PremiumOptionsProbe.request(today.minusWeeks(week));
                    Globals.writeToMLOG("INFO", "OPTIONS_135061/REQUEST", request.toString());
                    return RetrofitBuilder.getSilentRetrofitInterface()
                            .TEST_JSON_UPLOAD_RX(RetrofitBuilder.contentType, request)
                            .map(body -> {
                                checkProbeSession(user, session);
                                Globals.writeToMLOG("INFO", "OPTIONS_135061/RESPONSE",
                                        "state=" + CoordOnMapProbe.flag(body, "state")
                                                + ", need_auth=" + CoordOnMapProbe.flag(body, "need_auth")
                                                + ", rows=" + (body.has("list") && body.get("list").isJsonArray()
                                                ? body.getAsJsonArray("list").size() : "missing"));
                                return PremiumOptionsProbe.logRows(body, user, row ->
                                        Globals.writeToMLOG("INFO", "OPTIONS_135061/RAW", row));
                            });
                })
                .reduce(0, Integer::sum)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(count -> finishOptionsProbe(true, "Опція 135061: " + count + " записів за 4 тижні."),
                        error -> finishOptionsProbe(false, "Запит перервано: " + error.getClass().getSimpleName()));
    }

    private static void checkProbeSession(int user, String session) {
        if (user != Globals.getCurrentUserId() || !Objects.equals(session, Globals.getCurrentSessionId())) {
            throw new IllegalStateException("Session changed");
        }
    }

    private void finishOptionsProbe(boolean ok, String message) {
        Globals.writeToMLOG(ok ? "INFO" : "ERROR", "OPTIONS_135061/DONE", message);
        showProbeResult("plan / options_list · 135061", ok, message);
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
            JsonObject request = LogExchangeProbe.listRequest();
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
                        if (raw.length == 0) {
                            deliverResult(call, false, status + "\nПорожня відповідь." + rawLocation);
                            return;
                        }
                        String text = new String(raw, StandardCharsets.UTF_8);
                        JsonElement json = JsonParser.parseString(text);
                        CoordOnMapProbe.logChunks(LogExchangeProbe.forLog(text, json), (part, chunk) ->
                                Globals.writeToMLOG("INFO", PROBE_TAG + "/RAW[" + part + "]", chunk));
                        JsonElement list = json.isJsonObject() ? json.getAsJsonObject().get("list") : null;
                        boolean hasList = list != null && list.isJsonArray();
                        int count = hasList ? list.getAsJsonArray().size() : 0;
                        CoordOnMapProbe.logChunks(CoordOnMapProbe.describe(json, count), (part, chunk) ->
                                Globals.writeToMLOG("INFO", PROBE_TAG + "/SCHEMA[" + part + "]", chunk));
                        boolean ok = response.isSuccessful() && !CoordOnMapProbe.failed(json) && hasList;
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
        // Only the private cache keeps the original bytes, including any session fields.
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
        showProbeResult("log / list", ok, message);
    }

    private void showProbeResult(String title, boolean ok, String message) {
        if (isFinishing() || isDestroyed()) return;
        new MessageDialogBuilder(this)
                .setTitle(title)
                .setStatus(ok ? DialogStatus.INFO : DialogStatus.ERROR)
                .setMessage(message)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (overtimeProbe != null) overtimeProbe.dispose();
        if (optionsProbe != null) optionsProbe.dispose();
        if (activeRequest != null) {
            activeRequest.cancel();
            activeRequest = null;
        }
        super.onDestroy();
    }
}
