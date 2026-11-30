package ua.com.merchik.merchik.Options.Buttons;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.google.gson.JsonObject;

import ua.com.merchik.merchik.Activities.Features.FeaturesActivity;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.MakePhoto.MakePhoto;
import ua.com.merchik.merchik.Options.Controls.OptionControlAvailabilityControlPhotoRemainingGoods;
import ua.com.merchik.merchik.Options.OptionControl;
import ua.com.merchik.merchik.Options.Options;
import ua.com.merchik.merchik.WorkPlan;
import ua.com.merchik.merchik.data.OptionMassageType;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.data.WPDataObj;
import ua.com.merchik.merchik.dataLayer.ContextUI;
import ua.com.merchik.merchik.features.main.DBViewModels.SamplePhotoSDBViewModel;

public class OptionButtonPhotoFOT<T> extends OptionControl {
    public int OPTION_BUTTON_PHOTO_PhotoFOT_ID = 135158;


    private WpDataDB wpDataDB;
    private final WorkPlan workPlan = new WorkPlan();

    public static void openSamples(Context context, long visitId, String tradeMarkId, OptionsDB photoButton) {
        JsonObject data = new JsonObject();
        data.addProperty("tradeMarkDBId", tradeMarkId);
        data.addProperty("wpDataDBId", String.valueOf(visitId));
        if (photoButton != null) data.addProperty("optionDBId", photoButton.getID());
        context.startActivity(new Intent(context, FeaturesActivity.class)
                .putExtra("viewModel", SamplePhotoSDBViewModel.class.getCanonicalName())
                .putExtra("contextUI", ContextUI.SAMPLE_PHOTO_FROM_OPTION_135158.toString())
                .putExtra("dataJson", data.toString())
                .putExtra("title", R.string.title_samplephotosdb + ", ")
                .putExtra("subTitle", "В списке представлены образцы фотоотчетов. " +
                        "Для того, чтобы изготовить 'Фото Остатков Товаров (ФОТ)' нажмите на соответствующую фотографию. " +
                        "Затем увеличьте ее до размера экрана и выполните фото, нажав на кнопку фотоаппарата в правом нижнем углу. "));
    }

    public OptionButtonPhotoFOT(Context context, T document, OptionsDB optionDB, OptionMassageType msgType, Options.NNKMode nnkMode, UnlockCodeResultListener unlockCodeResultListener) {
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
        if (document instanceof WpDataDB) {
            this.wpDataDB = (WpDataDB) document;
        }
    }

    private void executeOption() {
        new Globals().fixMP(wpDataDB, null);// Фиксация Местоположения в таблице ЛогМп
        try {
            if (optionDB.getOptionControlId().equals("159707")) {
                OptionControlAvailabilityControlPhotoRemainingGoods<?> optionControlAvailabilityControlPhotoRemainingGoods = new OptionControlAvailabilityControlPhotoRemainingGoods<>(context, document, optionDB, msgType, nnkMode, unlockCodeResultListener);
                optionControlAvailabilityControlPhotoRemainingGoods.showOptionMassage("");
            } else {
                WPDataObj wpDataObj = workPlan.getKPS(wpDataDB.getId());
                wpDataObj.setPhotoType("4");

                MakePhoto makePhoto = new MakePhoto();
                makePhoto.pressedMakePhotoOldStyle((Activity) context, wpDataObj, wpDataDB, optionDB);
            }
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "OptionButtonPhotoFOT/executeOption/Exception", "Exception e: " + e);
        }
    }
}
