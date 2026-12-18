package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import org.junit.Test;

import java.util.Collections;

import ua.com.merchik.merchik.ServerExchange.SyncResponsePolicy;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RetrofitResponse.tables.LogListResponse;

import static org.junit.Assert.*;

public class LogExchangeTest {
    @Test public void confirmedHistoryIsScopedToThePerformer() {
        assertFalse(LogExchange.hasConfirmedHistory(101, key -> false));
        assertTrue(LogExchange.hasConfirmedHistory(101, "101"::equals));
        assertFalse(LogExchange.hasConfirmedHistory(102, "101"::equals));
        assertFalse(LogExchange.hasConfirmedHistory(0, key -> true));
    }

    @Test public void emptySuccessIsValidWithoutCreatingOrAdvancingAVpi() {
        LogListResponse response = new LogListResponse();
        response.state = true;
        response.list = Collections.emptyList();
        int size = LogExchange.requireRows(response).size();
        assertEquals(0, size);
        assertEquals(0L, SyncResponsePolicy.downloadWatermark(0L, 200L, size));
        assertEquals(100L, SyncResponsePolicy.downloadWatermark(100L, 200L, size));
    }

    @Test public void noDataResponseConfirmsHistoryWithoutAdvancingVpi() {
        LogListResponse response = new LogListResponse();
        response.state = false;
        response.error = "За заданими умовами дані відсутні";
        int size = LogExchange.requireRows(response).size();
        assertEquals(0, size);
        assertEquals(0L, SyncResponsePolicy.downloadWatermark(0L, 200L, size));
        assertEquals(100L, SyncResponsePolicy.downloadWatermark(100L, 200L, size));

        response.list = Collections.emptyList();
        assertTrue(LogExchange.requireRows(response).isEmpty());
    }

    @Test public void noDataExceptionRequiresExactErrorFalseStateAndNoRows() {
        LogListResponse response = new LogListResponse();
        response.error = "За заданими умовами дані відсутні";
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
        response.state = false;
        response.list = Collections.singletonList(new LogDB());
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
        response.list = null;
        response.error = "За заданими умовами дані відсутні: server error";
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
    }

    @Test public void nonemptySuccessReturnsTheRowsForSaving() {
        LogListResponse response = new LogListResponse();
        response.state = true;
        response.list = Collections.singletonList(new LogDB());
        assertSame(response.list, LogExchange.requireRows(response));
    }

    @Test public void falseStateMissingListAndErrorsDoNotConfirmHistory() {
        LogListResponse response = new LogListResponse();
        response.state = false;
        response.list = Collections.emptyList();
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
        response.list = Collections.singletonList(new LogDB());
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
        response.state = true;
        response.error = "server error";
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
        response.error = null;
        response.list = null;
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(response));
        assertThrows(IllegalStateException.class, () -> LogExchange.requireRows(null));
    }
}
