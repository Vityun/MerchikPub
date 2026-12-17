package ua.com.merchik.merchik.websocket;

import android.app.Activity;
import android.app.Application;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.PreferenceManager;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import okhttp3.OkHttpClient;
import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.ServerExchange.workmager.ChatSyncWorker;
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatSDB;
import ua.com.merchik.merchik.data.WebSocketData.WebSocketData;
import ua.com.merchik.merchik.data.synchronization.TableName;
import ua.com.merchik.merchik.features.main.chat.ChatNotifications;
import ua.com.merchik.merchik.menu_login;
import ua.com.merchik.merchik.server;

/** Android bindings for the application-owned connection. Never retain the initiating screen. */
public final class WebSocketLifecycle implements WebSocketManager.Host,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private final Application app;
    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final WebSocketManager manager = new WebSocketManager(this,
            new OkHttpClient.Builder().pingInterval(10, TimeUnit.SECONDS).build(),
            AndroidSchedulers.mainThread());
    private final Runnable background = () -> manager.setForeground(false);
    private final Runnable accountChanged = manager::ensureConnected;
    private final WebSocketNotices notices = new WebSocketNotices();
    private boolean resumed;

    public WebSocketLifecycle(Application app) {
        this.app = app;
        prefs = PreferenceManager.getDefaultSharedPreferences(app);
        prefs.registerOnSharedPreferenceChangeListener(this);
        try {
            ConnectivityManager connectivity = app.getSystemService(ConnectivityManager.class);
            connectivity.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                private Network network;
                private boolean validated;

                @Override public void onAvailable(Network next) {
                    if (next.equals(network)) return;
                    manager.setOnline(false);
                    validated = false;
                    network = next;
                }

                @Override public void onCapabilitiesChanged(Network changed, NetworkCapabilities caps) {
                    if (!changed.equals(network)) return;
                    // Some store networks block Android's validation probe but can reach Merchik.
                    manager.setOnline(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET));
                    boolean nowValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                    if (nowValidated && !validated) manager.onNetworkValidated();
                    validated = nowValidated;
                }

                @Override public void onLost(Network lost) {
                    if (!lost.equals(network)) return;
                    network = null;
                    manager.setOnline(false);
                }
            }, main);
        } catch (RuntimeException e) {
            log("network callback unavailable: " + e.getClass().getSimpleName());
            manager.setOnline(true); // Still retry via the normal backoff.
        }
    }

    public WebSocketManager manager() {
        return manager;
    }

    public void onResume(Activity activity) {
        main.removeCallbacks(background);
        resumed = !(activity instanceof menu_login);
        manager.setForeground(resumed);
    }

    public void onPause(Activity activity) {
        if (activity != MyApplication.getCurrentActivity()) return;
        resumed = false;
        // A normal Activity transition must not interrupt an existing socket.
        main.postDelayed(background, 700);
    }

    public void onStop(Activity activity) {
        notices.release(activity);
        if (!resumed && activity == MyApplication.getCurrentActivity() && !activity.isChangingConfigurations()) {
            main.removeCallbacks(background);
            manager.setForeground(false);
        }
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null || Globals.PREF_KEY_USER_ID.equals(key) || Globals.PREF_KEY_SESSION_ID.equals(key)
                || Globals.PREF_KEY_TOKEN.equals(key)) {
            // Login writes user, session and token separately. Read the final snapshot.
            main.removeCallbacks(accountChanged);
            main.post(accountChanged);
        }
    }

    @Override public WebSocketManager.Session currentSession() {
        synchronized (Globals.class) {
            String session = Globals.getCurrentSessionId();
            if (session == null || session.trim().isEmpty()) return null;
            int user = Globals.getCurrentUserId();
            return user <= 0 ? null : new WebSocketManager.Session(user, session, Globals.getCurrentToken());
        }
    }

    @Override public void checkSession(BooleanSupplier current, Consumer<Boolean> completed) {
        server.sessionCheckAndLogin(app, prefs.getString("login", ""), prefs.getString("password", ""),
                new server.SessionCheckCallback() {
                    @Override public boolean isCurrent() {
                        return current.getAsBoolean();
                    }

                    @Override public void onComplete(boolean success) {
                        completed.accept(success);
                    }
                });
    }

    @Override public void syncChats() {
        try {
            // A running request can predate the gap. Queue a follow-up for both tables.
            ChatSyncWorker.enqueue(app, TableName.CHAT, true);
            ChatSyncWorker.enqueue(app, TableName.CHAT_GROUP, true);
        } catch (RuntimeException e) {
            log("chat sync error: " + e.getClass().getSimpleName());
        }
    }

    @Override public void dismissProgress() {
        notices.dismiss();
    }

    @Override public void deliver(WebSocketData event, String sessionId) {
        try {
            if ("chat_message".equals(event.action)) {
                if (event.chat == null) return;
                new ChatSDB().saveChatFromWebSocket(event.chat);
                if (resumed) ChatNotifications.onMessage(event.chat, sessionId);
                ChatSyncWorker.onWebSocketChat(app);
            } else if (resumed) {
                notices.show(MyApplication.getCurrentActivity(), event);
            }
        } catch (RuntimeException e) {
            log("event error: " + e.getClass().getSimpleName());
        }
    }

    @Override public void log(String event) {
        Globals.writeToMLOG("INFO", "WebSocket", event);
    }
}
