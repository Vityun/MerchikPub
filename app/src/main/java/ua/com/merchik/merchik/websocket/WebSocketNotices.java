package ua.com.merchik.merchik.websocket;

import android.app.Activity;

import java.util.Locale;

import ua.com.merchik.merchik.Utils.toast.Toasty;
import ua.com.merchik.merchik.data.WebSocketData.WebSocketData;
import ua.com.merchik.merchik.dialogs.features.LoadingDialogWithPercent;
import ua.com.merchik.merchik.dialogs.features.dialogLoading.ProgressViewModel;

/** Main-thread UI for global notices. A progress dialog belongs only to its visible screen. */
final class WebSocketNotices {
    private LoadingDialogWithPercent dialog;
    private ProgressViewModel progress;

    void show(Activity activity, WebSocketData event) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String text = event.data == null ? null : event.data.text;
        if (text == null || text.trim().isEmpty()) text = event.text == null ? "" : event.text;
        switch (event.action) {
            case "global_notice":
                if (text.trim().isEmpty()) return;
                String type = event.data == null ? null : event.data.type;
                if (type == null || type.trim().isEmpty()) type = event.type;
                switch (type == null ? "info" : type.trim().toLowerCase(Locale.US)) {
                    case "success": Toasty.success(activity, text, Toasty.LENGTH_LONG).show(); break;
                    case "warning": Toasty.warning(activity, text, Toasty.LENGTH_LONG).show(); break;
                    case "error": Toasty.error(activity, text, Toasty.LENGTH_LONG).show(); break;
                    default: Toasty.info(activity, text, Toasty.LENGTH_LONG).show();
                }
                break;
            case "global_progress_show":
                ensureDialog(activity);
                progress.reset(text);
                dialog.show();
                break;
            case "global_progress_data":
                ensureDialog(activity);
                if (!dialog.isShowing()) dialog.show();
                Object value = event.data != null && event.data.progress != null
                        ? event.data.progress : event.progress;
                Object hide = event.data != null && event.data.hideProgress != null
                        ? event.data.hideProgress : event.hideProgress;
                float percent = percent(value);
                progress.setProgressPercent(percent, text, 300L);
                if (percent >= 100f || shouldHide(hide)) progress.completeAndHide(300L, 500L);
                break;
            case "global_progress_hide":
                if (progress != null) progress.completeAndHide(250L, 500L);
                break;
        }
    }

    private void ensureDialog(Activity activity) {
        if (dialog != null && dialog.getContext() == activity) return;
        if (dialog != null) dialog.dismiss();
        progress = new ProgressViewModel(1);
        LoadingDialogWithPercent created = new LoadingDialogWithPercent(activity, progress);
        dialog = created;
        created.setOnDismissListener(() -> {
            if (dialog == created) {
                dialog = null;
                progress = null;
            }
        });
    }

    void release(Activity activity) {
        if (dialog != null && dialog.getContext() == activity) dismiss();
    }

    void dismiss() {
        if (dialog == null) return;
        dialog.dismiss();
        dialog = null;
        progress = null;
    }

    private static float percent(Object value) {
        if (value == null) return 0;
        try {
            return Math.max(0f, Math.min(100f, Float.parseFloat(value.toString())));
        } catch (NumberFormatException ignored) {
            return 0f;
        }
    }

    private static boolean shouldHide(Object value) {
        if (value instanceof Number) return ((Number) value).doubleValue() != 0;
        String flag = String.valueOf(value).trim();
        return "1".equals(flag) || "true".equalsIgnoreCase(flag) || "yes".equalsIgnoreCase(flag);
    }
}
