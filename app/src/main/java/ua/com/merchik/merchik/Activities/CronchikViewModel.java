package ua.com.merchik.merchik.Activities;

import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;

import java.util.List;

import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.ServerExchange.Exchange;
import ua.com.merchik.merchik.ServerExchange.workmager.WorkManagerHelper;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.trecker;

public class CronchikViewModel extends ViewModel {

    private final MediatorLiveData<Boolean> loadingState = new MediatorLiveData<>(false);
    private final LiveData<List<WorkInfo>> photoDownloads;
    private Object activeManualRun;

    public CronchikViewModel() {
        badgeCounts.add(null); // Для первой вкладки
        badgeCounts.add(null); // Для второй вкладки

        photoDownloads = WorkManager.getInstance(MyApplication.getAppContext())
                .getWorkInfosForUniqueWorkLiveData("PhotoDownloadWork");
        loadingState.addSource(photoDownloads, ignored -> refreshLoadingState());
    }

    public LiveData<Boolean> getLoadingState() {
        return loadingState;
    }

    private void refreshLoadingState() {
        boolean loading = isExchangeRunning(activeManualRun != null, photoDownloads.getValue());
        if (!Boolean.valueOf(loading).equals(loadingState.getValue())) loadingState.setValue(loading);
    }

    static boolean isExchangeRunning(boolean manual, @Nullable List<WorkInfo> downloads) {
        if (manual) return true;
        if (downloads == null) return false;
        for (WorkInfo work : downloads) {
            // Periodic work can go back to ENQUEUED without sending an "end" progress event.
            if (work.getState() == WorkInfo.State.RUNNING
                    && "start".equals(work.getProgress().getString("status"))) return true;
        }
        return false;
    }

    @MainThread
    public boolean startManualExchange(Exchange exchange, Runnable onComplete) {
        Object run = new Object();
        Handler main = new Handler(Looper.getMainLooper());
        // Always post: completion can be synchronous, or arrive after a newer run has started.
        boolean started = exchange.startManualExchange(() -> main.post(() -> {
            if (activeManualRun == run) {
                activeManualRun = null;
                refreshLoadingState();
            }
            onComplete.run();
        }));
        if (!started) return false;
        activeManualRun = run;
        refreshLoadingState();
        return true;
    }

    public void scheduleDownload() {
        WorkManagerHelper.INSTANCE.schedulePhotoDownloadTask(MyApplication.getAppContext());
    }

    private final SnapshotStateList<Integer> badgeCounts = new SnapshotStateList<>();

    public SnapshotStateList<Integer> getBadgeCounts() {
        return badgeCounts;
    }

    public void updateBadge(int index, @Nullable Integer count) {
        if (index >= 0 && index < badgeCounts.size()) {
            badgeCounts.set(index, count);
            Log.e("############", "badgeCounts: " + badgeCounts);
        }
    }

//    public void updateBadgeAdditionalIncome() {
//        badgeCounts.set(1, RealmManager.getAllWorkPlanForRNO().size());
//    }

    public void updateBadgeAdditionalIncome(float maxDistanceMeters) {
        try {
            Location location = null;

            if (ua.com.merchik.merchik.trecker.imHereGPS != null) {
                location = trecker.imHereGPS;
            } else if (trecker.imHereNET != null) {
                location = trecker.imHereNET;
            }

            int count = RealmManager.getAllWorkPlanForRNOCountByDistance(location, maxDistanceMeters);
            badgeCounts.set(1, count);

        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "updateBadgeAdditionalIncome", "Exception: " + e);
            badgeCounts.set(1, 0);
        }
    }

    public void clearBadge(int index) {
        updateBadge(index, null);
    }

}
