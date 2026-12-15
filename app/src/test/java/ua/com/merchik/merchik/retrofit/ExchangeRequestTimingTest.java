package ua.com.merchik.merchik.retrofit;

import com.google.gson.JsonObject;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Single;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Invocation;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.adapter.rxjava3.RxJava3CallAdapterFactory;
import retrofit2.http.GET;

import static org.junit.Assert.*;

public class ExchangeRequestTimingTest {
    interface Api {
        @GET("mobile_app.php?mod=location&act=device_list")
        Single<Response<ResponseBody>> devices();
    }

    private final AtomicLong clock = new AtomicLong(1000L);
    private final List<String> stages = new ArrayList<>();
    private final List<String> details = new ArrayList<>();

    private void log(long uptime, String stage, String detail) {
        stages.add(stage);
        details.add("uptime=" + uptime + " " + detail);
    }

    private Request request() {
        return new Request.Builder().url("https://example.com/mobile_app.php?mod=plan&act=list&token=test-secret").build();
    }

    private static okhttp3.Response reply(Request request) {
        return new okhttp3.Response.Builder().protocol(Protocol.HTTP_1_1).request(request)
                .code(200).message("OK").body(ResponseBody.create(null, "ok")).build();
    }

    @Test public void correlatesTransportAndDatabaseDurations() throws Exception {
        Request request = request();
        ExchangeRequestTiming timing = new ExchangeRequestTiming(request, clock::get, this::log);
        Request tagged = request.newBuilder().tag(ExchangeRequestTiming.class, timing).build();
        try (okhttp3.Response raw = reply(tagged)) {
            Response<String> response = Response.success("ok", raw);
            timing.callStart(null);
            clock.addAndGet(50);
            timing.requestHeadersStart(null);
            timing.requestHeadersEnd(null, tagged);
            clock.addAndGet(75);
            timing.responseHeadersEnd(null, raw);
            clock.addAndGet(10);
            timing.responseBodyEnd(null, 2);
            clock.addAndGet(20);
            ExchangeRequestTiming.handle(response, () -> ExchangeRequestTiming.save(response, "Realm_plan",
                    () -> clock.addAndGet(30)));
        }
        assertEquals(Arrays.asList("QUEUED", "SEND_START", "SENT", "RESPONSE", "BODY_END", "HANDLER_START",
                "DB_START", "DB_SAVED", "HANDLER_END"), stages);
        String id = details.get(0).split(" ")[1];
        assertTrue(details.stream().allMatch(line -> line.contains(id + " resource=plan/list")));
        assertTrue(details.get(2).contains("sinceQueueMs=50 attempt=1"));
        assertTrue(details.get(3).contains("sinceQueueMs=125 attempt=1 http=200"));
        assertTrue(details.get(7).contains("target=Realm_plan dbMs=30"));
        assertFalse(details.toString().contains("test-secret"));
    }

    @Test public void tagsActualRetrofitCallAndCapturesBlockingRxWithoutClaimingASyntheticResponseWasSent() {
        OkHttpClient client = new OkHttpClient.Builder()
                .eventListenerFactory(ExchangeRequestTiming::listener)
                .addInterceptor(ExchangeRequestTiming::dispatch)
                .addInterceptor(chain -> reply(chain.request()))
                .build();
        Api api = new Retrofit.Builder().baseUrl("https://example.com/")
                .callFactory(ExchangeRequestTiming.calls(client, clock::get, this::log))
                .addCallAdapterFactory(RxJava3CallAdapterFactory.create()).build().create(Api.class);
        try (ExchangeRequestTiming.Capture capture = ExchangeRequestTiming.capture()) {
            Response<ResponseBody> response = api.devices().blockingGet();
            assertNotNull(capture.request());
            assertSame(capture.request(), ExchangeRequestTiming.from(response));
            response.body().close();
            ExchangeRequestTiming.skipSave(response, "empty");
        }
        assertEquals(Arrays.asList("QUEUED", "DISPATCHED", "DB_SKIPPED"), stages);
        assertTrue(details.stream().allMatch(line -> line.contains("resource=location/device_list")));
    }

    @Test public void databaseFailuresDoNotReportASave() {
        Request request = request();
        ExchangeRequestTiming timing = new ExchangeRequestTiming(request, clock::get, this::log);
        try (okhttp3.Response raw = reply(request.newBuilder().tag(ExchangeRequestTiming.class, timing).build())) {
            IllegalStateException failure = new IllegalStateException("confidential error message");
            try {
                ExchangeRequestTiming.save(Response.success("ok", raw), "Room_plan", () -> { throw failure; });
                fail("expected the original write error");
            } catch (IllegalStateException error) {
                assertSame(failure, error);
            }
        }
        assertEquals(Arrays.asList("DB_START", "DB_FAILED"), stages);
        assertTrue(details.get(1).contains("error=IllegalStateException"));
        assertFalse(details.toString().contains("confidential"));
    }

    @Test public void deferredRoomWriteKeepsItsResponseAndDoesNotLogBeforeSubscription() {
        Request request = request();
        ExchangeRequestTiming timing = new ExchangeRequestTiming(request, clock::get, this::log);
        try (okhttp3.Response raw = reply(request.newBuilder().tag(ExchangeRequestTiming.class, timing).build())) {
            Completable[] write = new Completable[1];
            ExchangeRequestTiming.handle(Response.success("ok", raw), () -> write[0] =
                    Completable.fromAction(() -> clock.addAndGet(42)).compose(ExchangeRequestTiming.trackSave("Room_catalog")));
            assertEquals(Arrays.asList("HANDLER_START", "HANDLER_END"), stages);
            write[0].blockingAwait();
        }
        assertEquals(Arrays.asList("HANDLER_START", "HANDLER_END", "DB_START", "DB_SAVED"), stages);
        assertTrue(details.get(3).contains("dbMs=42"));
        assertEquals(details.get(0).split(" ")[1], details.get(3).split(" ")[1]);
    }

    @Test public void ignoresRawBodyAndSensitiveArgumentsWhenNamingResource() throws Exception {
        FormBody body = new FormBody.Builder().add("mod", "log").add("act", "save")
                .add("password", "test-secret").build();
        Request form = new Request.Builder().url("https://example.com/").post(body).build();
        assertEquals("log/save", ExchangeRequestTiming.resource(form));

        JsonObject json = new JsonObject();
        json.addProperty("mod", "report_prepare");
        json.addProperty("act", "set_report_data");
        json.addProperty("session", "test-secret");
        Invocation invocation = Invocation.of(Api.class.getDeclaredMethod("devices"), Arrays.asList(json, "test-secret"));
        Request tagged = new Request.Builder().url("https://example.com/").tag(Invocation.class, invocation).build();
        assertEquals("report_prepare/set_report_data", ExchangeRequestTiming.resource(tagged));
        json.addProperty("act", "bad value\nforged log");
        assertEquals("api/devices", ExchangeRequestTiming.resource(tagged));
    }

    @Test public void retriesLogSeparateAttemptsAndHttpFailureDoesNotImplyDatabaseWrite() {
        Request request = request();
        ExchangeRequestTiming timing = new ExchangeRequestTiming(request, clock::get, this::log);
        okhttp3.Call call = new OkHttpClient().newCall(request);
        timing.callStart(call);
        timing.requestHeadersStart(call);
        timing.requestHeadersEnd(call, request);
        timing.requestHeadersStart(call);
        timing.requestHeadersEnd(call, request);
        timing.callFailed(call, new IOException("https://example.com?auth=test-secret"));
        assertEquals(Arrays.asList("QUEUED", "SEND_START", "SENT", "SEND_START", "SENT", "HTTP_FAILED"), stages);
        assertTrue(details.get(2).endsWith("attempt=1"));
        assertTrue(details.get(4).endsWith("attempt=2"));
        assertFalse(details.toString().contains("test-secret"));
    }

    @Test public void keepsApplicationQueueWaitSeparateFromHttpQueueWait() {
        Request request = request().newBuilder().tag(ExchangeRequestTiming.QueueStamp.class,
                new ExchangeRequestTiming.QueueStamp(123456L, 900L)).build();
        new ExchangeRequestTiming(request, clock::get, this::log).callStart(null);
        assertEquals(Arrays.asList("QUEUED"), stages);
        assertTrue(details.get(0).contains("sinceQueueMs=0 appQueuedAtMs=123456 appQueuedUptimeMs=900 appQueueMs=100"));
    }
}
