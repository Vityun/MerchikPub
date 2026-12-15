package ua.com.merchik.merchik.ServerExchange;

import java.util.List;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.retrofit.ExchangeRequestTiming;

/** Bounded response metadata, without copying/logging HTTP bodies or row contents. */
public final class SyncExchangeTrace {
    private final String resource;
    private final long from;
    private final long started = System.nanoTime();
    private Boolean state;
    private String error;
    private int rows = -1;
    private ExchangeRequestTiming request;
    private ExchangeRequestTiming.DbWrite write;
    private boolean committed;

    public SyncExchangeTrace(String resource, long from) {
        this.resource = resource;
        this.from = from;
    }

    @FunctionalInterface
    public interface RequestOperation<T, E extends Exception> { T run() throws E; }

    public <T, E extends Exception> T request(RequestOperation<T, E> operation) throws E {
        try (ExchangeRequestTiming.Capture capture = ExchangeRequestTiming.capture()) {
            try { return operation.run(); }
            finally { request = capture.request(); }
        }
    }

    public void saving(String target) { write = ExchangeRequestTiming.beginSave(request, target); }

    public void committed() {
        if (write != null) write.saved();
        write = null;
        committed = true;
    }

    public void response(Boolean state, String error, List<?> rows) {
        this.state = state;
        this.error = error;
        this.rows = rows == null ? -1 : rows.size();
    }

    public void saved(long vpi) { finish(vpi, null); }
    public void unchanged() {
        if (!committed && request != null) request.skipSave("empty_or_unchanged");
        finish(null, null);
    }
    public void failed(Throwable failure) {
        if (write != null) write.failed(failure);
        else if (!committed && request != null) request.skipSave("request_or_response_failed");
        finish(null, failure);
    }

    private void finish(Long savedVpi, Throwable failure) {
        Globals.writeToMLOG(failure == null ? "INFO" : "ERROR", "SyncExchange/result",
                format(resource, from, savedVpi, state, error, rows,
                        (System.nanoTime() - started) / 1_000_000L, failure));
    }

    public static String format(String resource, long from, Long savedVpi, Boolean state,
                                String error, int rows, long elapsedMs, Throwable failure) {
        return "resource=" + resource + ", from=" + from + ", state=" + state
                + ", error=" + SyncResponsePolicy.shortError(error) + ", rows=" + rows
                + ", elapsedMs=" + Math.max(0, elapsedMs) + ", savedVpi="
                + (savedVpi == null ? "unchanged" : savedVpi)
                + (failure == null ? "" : ", failure=" + SyncResponsePolicy.shortError(failure.toString()));
    }
}
