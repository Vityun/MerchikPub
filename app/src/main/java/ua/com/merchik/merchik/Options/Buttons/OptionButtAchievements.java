package ua.com.merchik.merchik.Options.Buttons;

import static ua.com.merchik.merchik.Activities.DetailedReportActivity.DetailedReportActivity.NEED_UPDATE_UI_REQUEST;
import static ua.com.merchik.merchik.Globals.userId;
import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;
import static ua.com.merchik.merchik.toolbar_menus.internetStatus;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.List;

import ua.com.merchik.merchik.Activities.Features.FeaturesActivity;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.OptionControl;
import ua.com.merchik.merchik.Options.Options;
import ua.com.merchik.merchik.Utils.UniversalAdapter.AdapterUtil;
import ua.com.merchik.merchik.Utils.UniversalAdapter.UniversalAdapterData;
import ua.com.merchik.merchik.WorkPlan;
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB;
import ua.com.merchik.merchik.data.OptionMassageType;
import ua.com.merchik.merchik.data.RealmModels.AppUsersDB;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.dataLayer.ContextUI;
import ua.com.merchik.merchik.dataLayer.ModeUI;
import ua.com.merchik.merchik.database.realm.tables.AppUserRealm;
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm;
import ua.com.merchik.merchik.dialogs.DialogAchievement.DialogAchievement;
import ua.com.merchik.merchik.dialogs.DialogAchievement.DialogCreateAchievement;
import ua.com.merchik.merchik.dialogs.DialogData;
import ua.com.merchik.merchik.features.main.DBViewModels.AchievementsSDBViewModel;
import ua.com.merchik.merchik.features.main.DBViewModels.ShowcaseDBViewModel;

public class OptionButtAchievements<T> extends OptionControl {
    public int OPTION_BUTTON_ACHIEVEMENTS_ID = 135159;
    private WpDataDB wpDataDB;
    private Long dateFrom, dateTo;
    private String clientId;
    private Integer addressId;
    private List<AchievementsSDB> achievements;
    private final WorkPlan workPlan = new WorkPlan();

    public OptionButtAchievements(Context context, T document, OptionsDB optionDB, OptionMassageType msgType, Options.NNKMode nnkMode, UnlockCodeResultListener unlockCodeResultListener) {
        this.context = context;
        this.document = document;
        this.optionDB = optionDB;
        this.msgType = msgType;
        this.nnkMode = nnkMode;
        this.unlockCodeResultListener = unlockCodeResultListener;
        getDocumentVar();
        executeOption();
    }

    private void getDocumentVar() {
        Log.e("OptionControlTask", "here");
        if (document instanceof WpDataDB) {
            this.wpDataDB = (WpDataDB) document;
            dateFrom = Clock.getDatePeriodLong(wpDataDB.getDt().getTime(), -41) / 1000;   // -41 потому что оно берет начало дня
            dateTo = Clock.getDatePeriodLong(wpDataDB.getDt().getTime(), 8) / 1000; // TODO DEBUG Тут должно быть 3
            clientId = wpDataDB.getClient_id();
            addressId = wpDataDB.getAddr_id();
        }

//        List<AchievementsSDB> test = SQL_DB.achievementsDao().getAll();

        achievements = SQL_DB.achievementsDao().getAchievementsList(dateFrom, dateTo, clientId, addressId, null);
    }

    private void executeOption() {
        try {
//            showAchievementDialog();
            Intent intent = new Intent(context, FeaturesActivity.class);
            Bundle bundle = new Bundle();
            bundle.putString("viewModel", AchievementsSDBViewModel.class.getCanonicalName());
            bundle.putString("contextUI", ContextUI.ACHIEVEMENT.toString());
            bundle.putString("modeUI", ModeUI.ONE_SELECT.toString());
            JsonObject dataJson = new JsonObject();
            dataJson.addProperty("wpDataDBId", String.valueOf(wpDataDB.getCode_dad2()));
            bundle.putString("dataJson", new Gson().toJson(dataJson));
            bundle.putString("title", "Досягнення");
            bundle.putString("subTitle", "Представлені досягнення за обраною адресою, клієнтом та періодом");
            intent.putExtras(bundle);
            ActivityCompat.startActivityForResult((Activity) context, intent, NEED_UPDATE_UI_REQUEST, null);


        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "OptionButtAchievements/executeOption", "Exception e: " + e);
        }
    }

    private void showAchievementDialog() {
        DialogData dialog = new DialogData(context);
        dialog.setTitle("Досягнення");
        dialog.setText("Оберіть досягнення, або створіть нове!");
        dialog.setClose(dialog::dismiss);
        dialog.showFilter(() -> {
            // Тут я должен обработать данные, что я внёс в фильтре и закинуть их на обновление
        });
        dialog.setRecycler(createAdapter(dialog.context, achievements), new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false));
        dialog.setRecyclerFilterSearch();
        dialog.setClose(dialog::dismiss);
        dialog.setOkRv("Створення досягнення (додаток)", () -> {


            DialogCreateAchievement dialogCreateAchievement = new DialogCreateAchievement(context);
            dialogCreateAchievement.setData(wpDataDB);
            dialogCreateAchievement.setClose(dialogCreateAchievement::dismiss);
            dialogCreateAchievement.setOption(optionDB);
            dialogCreateAchievement.setTitle("Створення нового Досягнення");
            dialogCreateAchievement.buttonPhotoTo();
            dialogCreateAchievement.buttonPhotoAfter();
            dialogCreateAchievement.show();

            DialogData dialogData = new DialogData(context);
            dialogData.setTitle("Створення досягнення");
            dialogData.setText("У разі, якщо ви покращили розташування товару клієнта на вітрині, по зрівнянню з попереднім ДОСЯГНЕННЯМ, то введіть поточне Досягнення на підставі попереднього. " +
                    "Для цього, закрийте це віконце та натисніть довгим кліком на ПОПЕРЕДНЬОМУ Досягненні.Це суттєво збільшить шанс на отримання додаткової премії.");
            dialogData.setClose(dialogData::dismiss);
            dialogData.show();
        });
//        dialog.setCancel2("Створення досягнення (МВС)", this::openAchievementMVS);
        dialog.show();
    }

    private RecyclerView.Adapter createAdapter(Context context, List<AchievementsSDB> achievements) {
        UniversalAdapterData data = new UniversalAdapterData();
        data.achievementsSDBS = achievements;
        AdapterUtil adapter = new AdapterUtil(context, data, Globals.ReferencesEnum.ACHIEVEMENTS);
        return adapter;
    }

    private void openAchievementMVS() {
        if (internetStatus == 1) {
            // Получаю ВСЕ выгруженные фото по данному отчёту.
            List<StackPhotoDB> stackPhotoDBS = StackPhotoRealm.getUploadedStackPhotoByDAD2(wpDataDB.getCode_dad2());

            if (stackPhotoDBS != null && stackPhotoDBS.size() >= 1) {
                String dateFrom = Clock.getHumanTimeSecPattern(Clock.getDatePeriodLong(wpDataDB.getDt().getTime(), -31) / 1000, "yyyy-MM-dd");
                String dateTo = Clock.getHumanTimeSecPattern(Clock.getDatePeriodLong(wpDataDB.getDt().getTime(), +2) / 1000, "yyyy-MM-dd");

                String link = String.format("/mobile.php?mod=images_achieve**act=list_achieve**code_dad2_create=%s**client_id=%s**addr_id=%s**date_from=%s**date_to=%s", wpDataDB.getCode_dad2(), wpDataDB.getClient_id(), wpDataDB.getAddr_id(), dateFrom, dateTo);
                AppUsersDB appUser = AppUserRealm.getAppUserById(userId);

                String hash = String.format("%s%s%s", appUser.getUserId(), appUser.getPassword(), "AvgrgsYihSHp6Ok9yQXfSHp6Ok9nXdXr3OSHp6Ok9UPBTzTjrF20Nsz3");
                hash = Globals.getSha1Hex(hash);

                String format = String.format("https://merchik.com.ua/sa.php?&u=%s&s=%s&l=%s", userId, hash, link);

                Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(format));
                context.startActivity(browserIntent);
            } else {
                DialogData dialogData = new DialogData(context);
                dialogData.setTitle("Не бачу фото");
                dialogData.setText("Не можу знайти фотографії для створення Досягнення.\n\nВи або не зробили фото або фото ще не потрапили на сторону серверу. " +
                        "Треба дочекатися виватаження всіх фото по цьому звіту.");
                dialogData.setClose(dialogData::dismiss);
                dialogData.show();
            }
        } else {
            DialogData dialogData = new DialogData(context);
            dialogData.setTitle("Помилка!");
            dialogData.setText("Обнаружена проблема с сетью, проверьте интернет соединение и повторите попытку позже.");
            dialogData.setClose(dialogData::dismiss);
            dialogData.show();
            Globals.writeToMLOG("RESP", "OptionButtAchievements/executeOption", "Обнаружена проблема с сетью, проверьте интернет соединение и повторите попытку позже.");
        }
    }
}
