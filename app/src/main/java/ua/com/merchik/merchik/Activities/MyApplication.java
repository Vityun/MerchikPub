package ua.com.merchik.merchik.Activities;

import android.app.Activity;
import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import java.io.File;
import java.lang.ref.WeakReference;

import com.google.android.gms.maps.MapsInitializer;
import dagger.hilt.android.HiltAndroidApp;
import kotlin.Unit;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineStart;
import kotlinx.coroutines.Dispatchers;
import kotlinx.coroutines.GlobalScope;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.Activities.DetailedReportActivity.VisitReassignmentUi;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.LogWriter;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.ServerExchange.workmager.WorkManagerHelper;
import ua.com.merchik.merchik.ServerExchange.workmager.PhotoUploadWorker;
import ua.com.merchik.merchik.Utils.AppDiagnostics;
import ua.com.merchik.merchik.Utils.LogCleaner;
import ua.com.merchik.merchik.branding.SeasonalBranding;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.room.RoomManager;
import ua.com.merchik.merchik.features.main.chat.ChatNotifications;
import ua.com.merchik.merchik.features.main.tar.TarCommentNotices;
import ua.com.merchik.merchik.websocket.WebSocketLifecycle;
import ua.com.merchik.merchik.websocket.WebSocketManager;



@HiltAndroidApp
public class MyApplication extends Application {

    private static Context context;
    private static WeakReference<Activity> currentActivity = new WeakReference<>(null);
    private WebSocketLifecycle sockets;

    @Override
    public void onCreate() {
        super.onCreate();
        AppDiagnostics diagnostics = AppDiagnostics.install(this);
        Thread.UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                diagnostics.recordCrash(thread, throwable);
                if (throwable instanceof OutOfMemoryError) {
                    Log.e("GlobalOOM", "OutOfMemoryError in thread: " + thread.getName(), throwable);
                }
            } finally {
                if (defaultHandler != null) defaultHandler.uncaughtException(thread, throwable);
            }
        });
//        FirebaseApp.initializeApp(this);
        RealmManager.init(this);
        RoomManager.init(this);
        Clock.initTime();

        MyApplication.context = getApplicationContext();
        SeasonalBranding.install(this);
        Globals.restoreCurrentUserIdFromPrefs(this);
        Globals.restoreCurrentSessionFromPrefs(this);
        Globals.restoreCurrentTokenFromPrefs(this);
        sockets = new WebSocketLifecycle(this);
        ua.com.merchik.merchik.database.realm.tables.WpWorkTimes.repairExisting(this);
        registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
                diagnostics.onActivityStarted(activity);
            }

            @Override
            public void onActivityResumed(Activity activity) {
                currentActivity = new WeakReference<>(activity);
                diagnostics.onActivityResumed(activity);
                SeasonalBranding.refresh();
                VisitReassignmentUi.onActivityResumed(activity);
                ChatNotifications.onResume(activity);
                TarCommentNotices.onResume(activity);
                sockets.onResume(activity);
            }

            @Override
            public void onActivityPaused(Activity activity) {
                TarCommentNotices.onPause(activity);
                ChatNotifications.onPause(activity);
                sockets.onPause(activity);
            }

            @Override
            public void onActivityStopped(Activity activity) {
                sockets.onStop(activity);
                diagnostics.onActivityStopped();
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
                Activity current = currentActivity.get();
                if (current == activity) {
                    currentActivity = new WeakReference<>(null);
                }
            }
        });

//        throw new RuntimeException("Test Crash"); // Force a crash
        File cacheDir = getCacheDir();

        BuildersKt.launch(GlobalScope.INSTANCE, Dispatchers.getIO(), CoroutineStart.DEFAULT,
                (coroutineScope, continuation) -> LogCleaner.INSTANCE.cleanOldLogs(cacheDir, continuation))
                .invokeOnCompletion(error -> {
                    diagnostics.afterLogCleanup();
                    LogWriter.afterLogCleanup(cacheDir);
                    return Unit.INSTANCE;
                });

        WorkManagerHelper.INSTANCE.schedulePhotoDownloadTask(this);
        WorkManagerHelper.INSTANCE.schedulePhotoDownloadTaskSecond(this);
        PhotoUploadWorker.schedule(this);

//        WorkManagerHelper.INSTANCE.scheduleWpDataSync(this);

//        WorkManagerHelper.INSTANCE.startSyncWorker(this);


        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            createNotificationChannels();
        }

        MapsInitializer.initialize(
                getApplicationContext(),
                MapsInitializer.Renderer.LATEST,
                renderer -> {
                    // optional callback, можно оставить пустым
                }
        );
    }

    public static Context getAppContext() {
        return MyApplication.context;
    }

    public static Activity getCurrentActivity() {
        return currentActivity.get();
    }

    public WebSocketManager getWebSocketManager() {
        return sockets.manager();
    }


    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager notificationManager =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

            // Канал по умолчанию
            NotificationChannel channel = new NotificationChannel(
                    getString(R.string.default_channel),
                    "Повідомлення",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Уведомления по умолчанию");
            channel.setShowBadge(true);

            // Канал для чатов
            NotificationChannel chatChannel = new NotificationChannel(
                    getString(R.string.channel_chat),
                    "Повідомлення чату",
                    NotificationManager.IMPORTANCE_HIGH
            );
            chatChannel.setDescription("Уведомления о новых сообщениях в чатах");
            chatChannel.setShowBadge(true);

            // Канал для подтверждения работы
            NotificationChannel workConfirmChannel = new NotificationChannel(
                    getString(R.string.channel_work_confirm),
                    "Роботу підтвердили",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            workConfirmChannel.setDescription("Уведомления о подтверждении работы");
            workConfirmChannel.setShowBadge(true);

            // Канал для изменений в работе
            NotificationChannel workUpdateChanel = new NotificationChannel(
                    getString(R.string.channel_work_update),
                    "Изменения в работе",
                    NotificationManager.IMPORTANCE_LOW
            );
            workUpdateChanel.setDescription("Уведомления о изменениях в данной работе");
            workUpdateChanel.setShowBadge(true);

            // Канал для задач
            NotificationChannel taskChannel = new NotificationChannel(
                    getString(R.string.channel_task),
                    "Нові завдання",
                    NotificationManager.IMPORTANCE_HIGH
            );
            taskChannel.setDescription("Уведомления о новых заданиях");

            // Канал для рекламаций
            NotificationChannel reclamationChannel = new NotificationChannel(
                    getString(R.string.channel_reclamation),
                    "Обновление в рекламациях",
                    NotificationManager.IMPORTANCE_HIGH
            );
            reclamationChannel.setDescription("Изменениния в рекламациях");

            // Канал для системных уведомлений
            NotificationChannel systemChannel = new NotificationChannel(
                    getString(R.string.channel_system),
                    "Системные",
                    NotificationManager.IMPORTANCE_HIGH
            );
            systemChannel.setDescription("Важные системные уведомления");

            // Канал для прочих обновлений
            NotificationChannel updateChannel = new NotificationChannel(
                    getString(R.string.channel_update),
                    "Получены новые изменения",
                    NotificationManager.IMPORTANCE_HIGH
            );
            updateChannel.setDescription("Прочие уведомления об обновлениях");


            // Создаем все каналы
            notificationManager.createNotificationChannel(chatChannel);
            notificationManager.createNotificationChannel(taskChannel);
            notificationManager.createNotificationChannel(reclamationChannel);
            notificationManager.createNotificationChannel(systemChannel);
            notificationManager.createNotificationChannel(updateChannel);
            notificationManager.createNotificationChannel(channel);
            notificationManager.createNotificationChannel(workConfirmChannel);
            notificationManager.createNotificationChannel(workUpdateChanel);
        }
    }
}




