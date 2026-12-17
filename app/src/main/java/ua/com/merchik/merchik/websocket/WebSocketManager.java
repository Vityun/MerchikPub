package ua.com.merchik.merchik.websocket;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import io.reactivex.rxjava3.core.Scheduler;
import io.reactivex.rxjava3.disposables.Disposable;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import ua.com.merchik.merchik.Activities.ToolbarActivity.WebSocketStatus;
import ua.com.merchik.merchik.data.WebSocketData.Selector;
import ua.com.merchik.merchik.data.WebSocketData.WebSocketData;
import ua.com.merchik.merchik.data.WebSocketData.WebsocketParam;

import static ua.com.merchik.merchik.Activities.ToolbarActivity.WebSocketStatus.*;

/** One connection per process. Lifecycle, session callbacks and timers run on the main scheduler. */
public final class WebSocketManager extends WebSocketListener {
    private static final int[] RETRY_SECONDS = {5, 10, 20, 30, 60};
    private static final Request REQUEST = new Request.Builder().url("wss://ws.merchik.com.ua").build();
    private static final Gson JSON = new Gson();

    static final class Session {
        final int user;
        final String id;
        final String token;

        Session(int user, String id, String token) {
            this.user = user;
            this.id = id;
            this.token = token;
        }

        boolean matches(Session other) {
            return other != null && user == other.user && id.equals(other.id);
        }

        String authFrame() {
            WebsocketParam request = new WebsocketParam();
            request.mod = request.act = "auth";
            request.userId = user;
            request.token = token;
            request.selector = new Selector();
            request.selector.platformId = 5;
            request.selector.sessionId = id;
            return JSON.toJson(request) + "\u0001";
        }
    }

    interface Host {
        Session currentSession();
        void checkSession(BooleanSupplier current, Consumer<Boolean> completed);
        void syncChats();
        void dismissProgress();
        void deliver(WebSocketData event, String sessionId);
        void log(String event);
    }

    private final Host host;
    private final WebSocket.Factory sockets;
    private final Scheduler main;
    private boolean foreground;
    private boolean online;
    private int failures;
    private long generation;
    private volatile Session owner;
    private WebSocket socket;
    private Disposable timer;
    private WebSocketStatus status = NOT_ACTIVE;
    // OkHttp can revoke foreground push suppression even while the main thread is busy.
    private final AtomicReference<WebSocket> authenticated = new AtomicReference<>();

    WebSocketManager(Host host, WebSocket.Factory sockets, Scheduler main) {
        this.host = host;
        this.sockets = sockets;
        this.main = main;
    }

    public boolean isAuthenticated() {
        Session current = owner;
        return current != null && authenticated.get() != null && current.matches(host.currentSession());
    }

    void setForeground(boolean visible) {
        foreground = visible;
        if (visible) ensureConnected();
        else stop("background");
    }

    void setOnline(boolean available) {
        if (online == available) return;
        online = available;
        if (available) ensureConnected();
        else stop("network lost");
    }

    void onNetworkValidated() {
        // Internet may return without a new default network, e.g. after a Wi-Fi router outage.
        if (status == NOT_ACTIVE && timer != null) {
            cancelTimer();
            ensureConnected();
        }
    }

    public void ensureConnected() {
        if (!foreground || !online) return;
        Session current = host.currentSession();
        if (owner != null && !owner.matches(current)) stop("session changed");
        if (current == null || status != NOT_ACTIVE || timer != null) return;

        owner = current;
        long attempt = ++generation;
        status = CHECKING_SESSION;
        host.log("checking session");
        timeout(90, "session timeout");
        try {
            host.checkSession(
                    () -> generation == attempt && current.matches(host.currentSession()),
                    success -> {
                        if (generation != attempt || status != CHECKING_SESSION) return;
                        // The HTTP check may refresh both session ID and token.
                        Session checked = host.currentSession();
                        if (checked == null || checked.user != current.user) {
                            stop("account changed");
                            ensureConnected();
                        } else if (!success || checked.token == null || checked.token.trim().isEmpty()) {
                            retry("session check failed");
                        } else {
                            connect(checked);
                        }
                    });
        } catch (RuntimeException e) {
            retry("session error: " + e.getClass().getSimpleName());
        }
    }

    private void connect(Session checked) {
        owner = checked;
        status = CONNECTING;
        timeout(30, "connect timeout");
        try {
            socket = sockets.newWebSocket(REQUEST, this);
            host.log("connecting");
        } catch (RuntimeException e) {
            retry("connect error: " + e.getClass().getSimpleName());
        }
    }

    private boolean current(WebSocket source) {
        if (source != socket) return false;
        if (owner.matches(host.currentSession())) return true;
        ensureConnected();
        return false;
    }

    @Override
    public void onOpen(WebSocket source, Response response) {
        main.scheduleDirect(() -> {
            if (!current(source) || status != CONNECTING) return;
            status = AUTHORIZING;
            if (!source.send(owner.authFrame())) {
                retry("auth send failed");
                return;
            }
            host.log("auth sent");
            timeout(10, "auth timeout");
        });
    }

    @Override
    public void onMessage(WebSocket source, String text) {
        // Parse on the OkHttp reader. An invalid frame must not terminate the socket.
        try {
            JsonObject frame = JSON.fromJson(text, JsonObject.class);
            if (frame == null) return;
            if (frame.has("mod") && frame.get("mod").isJsonPrimitive()
                    && "auth".equals(frame.get("mod").getAsString())) {
                boolean accepted = frame.has("state") && frame.get("state").isJsonPrimitive()
                        && frame.getAsJsonPrimitive("state").isBoolean() && frame.get("state").getAsBoolean();
                main.scheduleDirect(() -> onAuth(source, accepted));
            } else {
                WebSocketData event = JSON.fromJson(frame, WebSocketData.class);
                if (event.action != null) main.scheduleDirect(() -> {
                    if (current(source) && status == ACTIVE) host.deliver(event, owner.id);
                });
            }
        } catch (RuntimeException e) {
            host.log("invalid frame: " + e.getClass().getSimpleName());
        }
    }

    private void onAuth(WebSocket source, boolean accepted) {
        if (!current(source)) return;
        if (!accepted) {
            retry("auth rejected");
            return;
        }
        if (status != AUTHORIZING) return;
        cancelTimer();
        failures = 0;
        status = ACTIVE;
        authenticated.set(source);
        host.log("auth confirmed");
        host.syncChats();
    }

    @Override
    public void onClosing(WebSocket source, int code, String reason) {
        source.close(1000, null);
        disconnected(source, "closing: " + code);
    }

    @Override
    public void onClosed(WebSocket source, int code, String reason) {
        disconnected(source, "closed: " + code);
    }

    @Override
    public void onFailure(WebSocket source, Throwable error, Response response) {
        disconnected(source, "failure: " + error.getClass().getSimpleName());
    }

    private void disconnected(WebSocket source, String reason) {
        authenticated.compareAndSet(source, null);
        main.scheduleDirect(() -> {
            if (current(source)) retry(reason);
        });
    }

    private void timeout(int seconds, String reason) {
        cancelTimer();
        timer = main.scheduleDirect(() -> retry(reason), seconds, TimeUnit.SECONDS);
    }

    private void retry(String reason) {
        reset();
        int delay = RETRY_SECONDS[failures];
        failures = Math.min(failures + 1, RETRY_SECONDS.length - 1);
        host.log(reason + "; retry in " + delay + "s");
        timer = main.scheduleDirect(() -> {
            timer = null;
            ensureConnected();
        }, delay, TimeUnit.SECONDS);
    }

    private void stop(String reason) {
        if (owner == null) return;
        reset();
        owner = null;
        failures = 0;
        host.log(reason);
    }

    private void reset() {
        authenticated.set(null);
        generation++;
        cancelTimer();
        boolean wasActive = status == ACTIVE;
        status = NOT_ACTIVE;
        WebSocket old = socket;
        socket = null;
        if (old != null) old.cancel();
        if (wasActive) host.dismissProgress();
    }

    private void cancelTimer() {
        if (timer != null) timer.dispose();
        timer = null;
    }
}
