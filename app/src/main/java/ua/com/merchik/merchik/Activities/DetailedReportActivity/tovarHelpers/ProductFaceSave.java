package ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers;

import android.app.Activity;
import android.content.Context;
import android.widget.Toast;

import java.util.function.Consumer;

import io.realm.RealmObject;
import kotlin.Unit;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.RpFaceAudit;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.database.realm.tables.ReportPrepareRealm;
import ua.com.merchik.merchik.database.realm.tables.TovarRealm;
import ua.com.merchik.merchik.dialogs.features.DialogDismissListener;
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder;

public final class ProductFaceSave {
    private ProductFaceSave() {}

    public enum Result { SAVED, CURRENT_ONLY, FAILED }

    public static void saveThen(Context context, ReportPrepareDB snapshot, String face,
                                RpFaceAudit.Source source, Runnable onSaved) {
        save(context, snapshot, ReportPrepareRealm.getCurrentCopy(snapshot), face, source, result -> {
            if (result != Result.FAILED) onSaved.run();
        });
    }

    public static void save(Context context, ReportPrepareDB snapshot, ReportPrepareDB current, String face,
                            RpFaceAudit.Source source, Consumer<Result> done) {
        if (!ReportPrepareRealm.needsPpaConfirmation(current, face)) {
            commit(context, snapshot, face, source, false, Result.SAVED, done);
            return;
        }

        Activity activity = Globals.unwrap(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            done.accept(Result.FAILED);
            return;
        }
        String product = current.getTovarId();
        // A refresh may replace a managed row while the question is open.
        ReportPrepareDB target = RealmObject.isManaged(snapshot) ? current : snapshot;
        boolean[] add = {false};
        new MessageDialogBuilder(activity)
                .setTitle("Товары")
                .setSubTitle(PriceSaveGuard.productLabel(product, TovarRealm.getById(product)))
                .setMessage("Добавить этот товар во все последующие отчёты?")
                .setCancelable(false)
                .setShowCloseButton(false)
                .setOnCancelAction("Нет", () -> Unit.INSTANCE)
                .setOnConfirmAction("Да", () -> { add[0] = true; return Unit.INSTANCE; })
                .setOnDismissListener((DialogDismissListener) () ->
                        commit(context, target, face, source, add[0],
                                add[0] ? Result.SAVED : Result.CURRENT_ONLY, done))
                .show();
    }

    private static void commit(Context context, ReportPrepareDB snapshot, String face,
                               RpFaceAudit.Source source, boolean add, Result success, Consumer<Result> done) {
        if (ReportPrepareRealm.updateFace(snapshot, source, face, add)) {
            done.accept(success);
        } else {
            Toast.makeText(context, "Запись товара не найдена. Обновите список товаров.", Toast.LENGTH_LONG).show();
            done.accept(Result.FAILED);
        }
    }
}
