package ua.com.merchik.merchik;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import ua.com.merchik.merchik.ServerExchange.PhotoFileDownloads;
import ua.com.merchik.merchik.branding.SeasonalBranding;
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList;

public class DownloadPictureService extends Service {
    // Keep the large metadata lists out of the Intent, without overwriting another pending start.
    private static final ConcurrentHashMap<String, Batch> pending = new ConcurrentHashMap<>();
    private int active;
    private int lastStartId;

    private interface Batch {
        void start(PhotoFileDownloads.ProductCallback callback);
    }

    public static void start(Context context, PhotoFileDownloads downloads, List<TovarImgList> rows) {
        String key = UUID.randomUUID().toString();
        pending.put(key, callback -> downloads.downloadProducts(rows, false, callback));
        try {
            Intent intent = new Intent(context, DownloadPictureService.class).putExtra("batch", key);
            ContextCompat.startForegroundService(context, intent);
        } catch (RuntimeException e) {
            pending.remove(key);
            throw e;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        final NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, "1000")
                .setSmallIcon(SeasonalBranding.notificationIcon())
                .setContentTitle("Завантаження")
                .setContentText("Завантажую фото Товарів")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationChannel nc = new NotificationChannel(
                    "1000",
                    "1000",
                    NotificationManager.IMPORTANCE_HIGH
            );
            nm.createNotificationChannel(nc);
        }

        nm.notify(1000, builder.build());
        startForeground(1000, builder.build());
    }


    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        lastStartId = startId;
        String key = intent == null ? null : intent.getStringExtra("batch");
        Batch batch = key == null ? null : pending.remove(key);
        if (batch != null) {
            active++;
            batch.start((saved, failed) -> {
                Globals.writeToMLOG("INFO", "DownloadPictureService", "saved=" + saved + ", failed=" + failed);
                if (--active == 0) stopSelfResult(lastStartId);
            });
        } else if (active == 0) {
            stopSelfResult(startId);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTimeout(int startId) {
        // A large batch can outlive the shortService. Its transfers belong to the shared IO scope.
        stopSelf();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
