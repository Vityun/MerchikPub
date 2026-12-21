package ua.com.merchik.merchik.retrofit;

import android.os.SystemClock;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.CompletableTransformer;
import okhttp3.Call;
import okhttp3.EventListener;
import okhttp3.FormBody;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import retrofit2.Invocation;
import ua.com.merchik.merchik.Utils.AppDiagnostics;

/** Transport timestamps and optional, explicitly confirmed database writes for the same HTTP call. */
public final class ExchangeRequestTiming extends EventListener {
    private static final AtomicLong NEXT_ID = new AtomicLong();
    private static final Pattern TOKEN = Pattern.compile("[a-zA-Z0-9_]{1,72}");
    private static final ThreadLocal<Capture> CAPTURE = new ThreadLocal<>();
    private static final ThreadLocal<ExchangeRequestTiming> HANDLING = new ThreadLocal<>();

    private final long id = NEXT_ID.incrementAndGet();
    private final LongSupplier clock;
    private final Sink sink;
    private final String resource;
    private final QueueStamp appQueue;
    private volatile long queuedAt = -1;
    private volatile int attempt;

    interface Sink {
        void log(long uptime, String stage, String details);
    }

    ExchangeRequestTiming(Request request, LongSupplier clock, Sink sink) {
        this.clock = clock;
        this.sink = sink;
        this.resource = resource(request);
        this.appQueue = request.tag(QueueStamp.class);
    }

    /** Local diagnostics tag only; Retrofit does not send it with the request. */
    public static final class QueueStamp {
        private final long at;
        private final long uptime;

        public QueueStamp() { this(System.currentTimeMillis(), SystemClock.uptimeMillis()); }

        QueueStamp(long at, long uptime) {
            this.at = at;
            this.uptime = uptime;
        }
    }

    static Call.Factory calls(Call.Factory client) {
        return calls(client, SystemClock::uptimeMillis,
                (uptime, stage, details) -> AppDiagnostics.logExchange(System.currentTimeMillis(), uptime, stage, details));
    }

    static Call.Factory calls(Call.Factory client, LongSupplier clock, Sink sink) {
        return request -> {
            ExchangeRequestTiming timing = new ExchangeRequestTiming(request, clock, sink);
            Capture capture = CAPTURE.get();
            if (capture != null) capture.timing = timing;
            return client.newCall(request.newBuilder().tag(ExchangeRequestTiming.class, timing).build());
        };
    }

    static EventListener listener(Call call) {
        ExchangeRequestTiming timing = call.request().tag(ExchangeRequestTiming.class);
        return timing == null ? EventListener.NONE : timing;
    }

    static Response dispatch(Interceptor.Chain chain) throws IOException {
        ExchangeRequestTiming timing = chain.request().tag(ExchangeRequestTiming.class);
        if (timing != null) timing.log("DISPATCHED", "");
        if (timing != null && "log/save".equals(timing.resource)) {
            return LogExchangeProbe.traceSave(chain, timing::log);
        }
        return chain.proceed(chain.request());
    }

    @Override public void callStart(Call call) {
        queuedAt = clock.getAsLong();
        log(queuedAt, "QUEUED", appQueue == null ? "" : " appQueuedAtMs=" + appQueue.at
                + " appQueuedUptimeMs=" + appQueue.uptime + " appQueueMs=" + Math.max(0, queuedAt - appQueue.uptime));
    }

    @Override public void requestHeadersStart(Call call) {
        attempt++;
        log("SEND_START", " attempt=" + attempt);
    }

    @Override public void requestHeadersEnd(Call call, Request request) {
        if (request.body() == null) sent();
    }

    @Override public void requestBodyEnd(Call call, long byteCount) {
        sent();
    }

    private void sent() {
        log("SENT", " attempt=" + attempt);
    }

    @Override public void responseHeadersEnd(Call call, Response response) {
        log("RESPONSE", " attempt=" + attempt + " http=" + response.code());
    }

    @Override public void responseBodyEnd(Call call, long byteCount) {
        log("BODY_END", " attempt=" + attempt + " bytes=" + byteCount);
    }

    @Override public void callFailed(Call call, IOException error) {
        log("HTTP_FAILED", " attempt=" + attempt + " cancelled=" + call.isCanceled() + " error=" + type(error));
    }

    public static void handle(retrofit2.Response<?> response, Runnable callback) {
        ExchangeRequestTiming timing = from(response);
        if (timing == null) {
            callback.run();
            return;
        }
        ExchangeRequestTiming previous = HANDLING.get();
        HANDLING.set(timing);
        timing.log("HANDLER_START", "");
        try {
            callback.run();
        } finally {
            if (previous == null) HANDLING.remove();
            else HANDLING.set(previous);
            timing.log("HANDLER_END", "");
        }
    }

    static void handleFailure(retrofit2.Call<?> call, Throwable error) {
        ExchangeRequestTiming timing;
        try {
            timing = call.request().tag(ExchangeRequestTiming.class);
        } catch (RuntimeException cannotBuildRequest) {
            return;
        }
        if (timing != null) timing.log("HANDLER_FAILED", " error=" + type(error));
    }

    public static ExchangeRequestTiming from(retrofit2.Response<?> response) {
        return response == null ? null : response.raw().request().tag(ExchangeRequestTiming.class);
    }

    // Synchronous Retrofit and blocking Rx calls build the HTTP call on this thread.
    public static Capture capture() { return new Capture(); }

    public static final class Capture implements AutoCloseable {
        private final Capture previous = CAPTURE.get();
        private ExchangeRequestTiming timing;

        private Capture() { CAPTURE.set(this); }
        public ExchangeRequestTiming request() { return timing; }

        @Override public void close() {
            if (previous == null) CAPTURE.remove();
            else CAPTURE.set(previous);
        }
    }

    public static DbWrite beginSave(retrofit2.Response<?> response, String target) {
        return beginSave(from(response), target);
    }

    public static DbWrite beginSave(ExchangeRequestTiming timing, String target) {
        return timing == null ? DbWrite.UNTRACKED : new DbWrite(timing, target);
    }

    public static void save(retrofit2.Response<?> response, String target, Runnable write) {
        saveCaptured(from(response), target, write);
    }

    public static <T> T saveResult(retrofit2.Response<?> response, String target, Supplier<T> write) {
        return saveResult(from(response), target, write);
    }

    public static void saveCurrent(String target, Runnable write) {
        saveCaptured(HANDLING.get(), target, write);
    }

    public static void saveCaptured(ExchangeRequestTiming timing, String target, Runnable write) {
        saveResult(timing, target, () -> { write.run(); return null; });
    }

    private static <T> T saveResult(ExchangeRequestTiming timing, String target, Supplier<T> write) {
        DbWrite db = beginSave(timing, target);
        try {
            T value = write.get();
            db.saved();
            return value;
        } catch (RuntimeException | Error error) {
            db.failed(error);
            throw error;
        }
    }

    /** Apply before subscribeOn so the start is recorded on the thread doing the write. */
    public static CompletableTransformer trackSave(String target) {
        ExchangeRequestTiming timing = HANDLING.get();
        return timing == null ? upstream -> upstream : upstream -> Completable.defer(() -> {
            DbWrite db = beginSave(timing, target);
            return upstream.doOnComplete(db::saved).doOnError(db::failed);
        });
    }

    public static void skipSave(retrofit2.Response<?> response, String reason) {
        ExchangeRequestTiming timing = from(response);
        if (timing != null) timing.skipSave(reason);
    }

    public void skipSave(String reason) { log("DB_SKIPPED", " reason=" + token(reason)); }

    public static final class DbWrite {
        private static final DbWrite UNTRACKED = new DbWrite();
        private final ExchangeRequestTiming request;
        private final long started;
        private final String target;

        private DbWrite() { request = null; started = 0; target = ""; }

        private DbWrite(ExchangeRequestTiming request, String target) {
            this.request = request;
            this.target = " target=" + token(target);
            started = request.clock.getAsLong();
            request.log(started, "DB_START", this.target);
        }

        public void saved() { finish("DB_SAVED", ""); }
        public void failed(Throwable error) { finish("DB_FAILED", " error=" + type(error)); }

        private void finish(String stage, String details) {
            if (request == null) return;
            long now = request.clock.getAsLong();
            request.log(now, stage, target + " dbMs=" + Math.max(0, now - started) + details);
        }
    }

    private void log(String stage, String details) { log(clock.getAsLong(), stage, details); }

    private void log(long now, String stage, String details) {
        sink.log(now, stage, "req=" + id + " resource=" + resource
                + " sinceQueueMs=" + (queuedAt < 0 ? "unknown" : Math.max(0, now - queuedAt)) + details);
    }

    static String resource(Request request) {
        Invocation invocation = request.tag(Invocation.class);
        String mod = token(request.url().queryParameter("mod"));
        String act = token(request.url().queryParameter("act"));
        if ((mod.isEmpty() || act.isEmpty()) && request.body() instanceof FormBody) {
            FormBody form = (FormBody) request.body();
            for (int i = 0; i < form.size(); i++) {
                if (mod.isEmpty() && "mod".equals(form.name(i))) mod = token(form.value(i));
                if (act.isEmpty() && "act".equals(form.name(i))) act = token(form.value(i));
            }
        }
        if ((mod.isEmpty() || act.isEmpty()) && invocation != null) {
            for (Object argument : invocation.arguments()) {
                if (!(argument instanceof JsonObject)) continue;
                JsonObject json = (JsonObject) argument;
                if (mod.isEmpty()) mod = jsonToken(json.get("mod"));
                if (act.isEmpty()) act = jsonToken(json.get("act"));
                if (!mod.isEmpty() && !act.isEmpty()) break;
            }
        }
        if (!mod.isEmpty() && !act.isEmpty()) return mod + "/" + act;
        return invocation == null ? "http" : "api/" + token(invocation.method().getName());
    }

    private static String jsonToken(JsonElement value) {
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? token(value.getAsString()) : "";
    }

    private static String token(String value) {
        return value != null && value.length() <= 72 && TOKEN.matcher(value).matches() ? value : "";
    }

    private static String type(Throwable error) { return token(error.getClass().getSimpleName()); }
}
