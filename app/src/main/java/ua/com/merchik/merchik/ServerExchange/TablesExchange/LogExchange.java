package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import ua.com.merchik.merchik.ServerExchange.ExchangeWork;

import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.realm.Realm;
import retrofit2.Response;
import ua.com.merchik.merchik.Activities.MyApplication;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.TrustedTime;
import ua.com.merchik.merchik.ServerExchange.SyncResponsePolicy;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RetrofitResponse.tables.LogListResponse;
import ua.com.merchik.merchik.data.SynchronizationTimeTable;
import ua.com.merchik.merchik.data.synchronization.DownloadStatus;
import ua.com.merchik.merchik.data.synchronization.SynchronizationTimetableRepository;
import ua.com.merchik.merchik.data.synchronization.TableName;
import ua.com.merchik.merchik.retrofit.ExchangeRequestTiming;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;

public class LogExchange {

    private static final String TAG = "LogExchange";
    private static final long SYNC_PERIOD_SECONDS = 600L;
    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);

    private static SharedPreferences historyReceipts() {
        return MyApplication.getAppContext().getSharedPreferences("log_list_confirmed", Context.MODE_PRIVATE);
    }

    public static boolean hasConfirmedHistory(int userId) {
        return hasConfirmedHistory(userId, key -> historyReceipts().getBoolean(key, false));
    }

    static boolean hasConfirmedHistory(int userId, Predicate<String> hasReceipt) {
        return userId > 0 && hasReceipt.test(String.valueOf(userId));
    }

    private void confirmHistory(int userId, String session) {
        // An empty list confirms history for this account but must not advance the download watermark.
        if (userId <= 0 || userId != Globals.getCurrentUserId()
                || !Objects.equals(session, Globals.getCurrentSessionId())) return;
        if (!hasConfirmedHistory(userId)
                && !historyReceipts().edit().putBoolean(String.valueOf(userId), true).commit()) {
            writeLog("ERROR", "could not persist log/list confirmation, userId=" + userId);
        }
    }

    public void syncInCron() {
        if (SQL_DB == null) {
            writeLog("ERROR", "skip: Room database is not initialized");
            return;
        }
        if (!RUNNING.compareAndSet(false, true)) return;

        Single.fromCallable(this::downloadSync)
                .subscribeOn(Schedulers.io())
                .doFinally(() -> RUNNING.set(false))
                .compose(ExchangeWork.track())
                .subscribe(
                        summary -> writeLog("INFO", summary),
                        throwable -> writeLog("ERROR", "failed; VPI unchanged: " + throwable)
                );
    }

    private String downloadSync() throws Exception {
        SynchronizationTimetableRepository.ensureDefaults();
        SynchronizationTimeTable syncInfo = SQL_DB.synchronizationTimetableDao()
                .getByTableName(TableName.LOG);
        if (syncInfo == null) {
            throw new IllegalStateException("log synchronization timetable is missing");
        }

        long previousVpi = Math.max(0L, syncInfo.getLastDownloadTime());
        if (previousVpi > 0 && !TrustedTime.isSyncDue(previousVpi, SYNC_PERIOD_SECONDS)) {
            return "skip: next download in "
                    + TrustedTime.secondsUntilSync(previousVpi, SYNC_PERIOD_SECONDS) + " sec";
        }

        int requestUserId = Globals.getCurrentUserId();
        String requestSession = Globals.getCurrentSessionId();
        // Advance only after the response is saved, using the time before the request.
        long requestStartedSec = TrustedTime.nowServerSecOrLocalSec();
        String summary;
        try {
            JsonObject request = new JsonObject();
            request.addProperty("mod", "log");
            request.addProperty("act", "list");
            request.addProperty("dt_change_from", String.valueOf(previousVpi));
            writeLog("INFO", "request=" + request);

            Response<LogListResponse> response = RetrofitBuilder.getRetrofitInterface()
                    .GET_LOG_LIST(RetrofitBuilder.contentType, request)
                    .execute();
            if (!response.isSuccessful()) {
                if (response.errorBody() != null) response.errorBody().close();
                throw new IllegalStateException("HTTP " + response.code() + " " + response.message());
            }

            LogListResponse body = response.body();
            List<LogDB> rows = requireRows(body);
            if (rows.isEmpty()) {
                ExchangeRequestTiming.skipSave(response, "empty_log_list");
            } else {
                ExchangeRequestTiming.save(response, "Realm_log", () -> saveRows(rows));
            }
            int savedRows = rows.size();
            writeLog("INFO", "response: state=" + body.state + ", savedRows=" + savedRows);

            long nextVpi = SyncResponsePolicy.downloadWatermark(previousVpi, requestStartedSec, savedRows);
            ExchangeRequestTiming.save(response, "Room_log_sync_info",
                    () -> saveSyncInfo(syncInfo, nextVpi, savedRows, DownloadStatus.SUCCESS));
            summary = "saved=" + savedRows + ", VPI=" + previousVpi + " -> " + nextVpi;
        } catch (Exception e) {
            saveSyncInfo(syncInfo, previousVpi, syncInfo.getDownloadedItems(), DownloadStatus.ERROR);
            throw e;
        }
        confirmHistory(requestUserId, requestSession);
        return summary;
    }

    static List<LogDB> requireRows(LogListResponse body) {
        if (body == null) throw new IllegalStateException("empty response");
        // log/list also reports an empty delta as this specific error.
        if (Boolean.FALSE.equals(body.state) && "За заданими умовами дані відсутні".equals(body.error)
                && (body.list == null || body.list.isEmpty())) return Collections.emptyList();
        return SyncResponsePolicy.requireList(body.state, body.error, body.list);
    }

    private void saveRows(List<LogDB> rows) {
        if (rows.isEmpty()) return;

        long receivedAtSec = TrustedTime.nowServerSecOrLocalSec();
        try (Realm realm = Realm.getDefaultInstance()) {
            realm.executeTransaction(transaction -> {
                for (LogDB row : rows) {
                    if (row == null || row.getId() == null || row.getId() <= 0) {
                        throw new IllegalStateException("log row has no valid id/ID");
                    }
                    LogDB local = transaction.where(LogDB.class).equalTo("id", row.getId()).findFirst();
                    if (local != null && local.getDt() == null) {
                        // Keep both the pending local record and the old VPI for a later retry.
                        throw new IllegalStateException("pending local log ID conflict: " + row.getId());
                    }
                    // A null dt puts a log in the upload queue. Downloaded logs are already on the server.
                    if (row.getDt() == null) row.setDt(receivedAtSec);
                    transaction.copyToRealmOrUpdate(row);
                }
            });
        }
    }

    private void saveSyncInfo(SynchronizationTimeTable current, long vpi,
                              int downloadedItems, DownloadStatus status) {
        SQL_DB.synchronizationTimetableDao().insert(new SynchronizationTimeTable(
                current.getId(),
                current.getTableName(),
                SYNC_PERIOD_SECONDS,
                vpi,
                current.getLastUploadTime(),
                downloadedItems,
                current.getUploadedItems(),
                current.getDescription(),
                current.isUserGenerated(),
                status,
                current.getLastUploadStatus()
        ));
    }

    private void writeLog(String level, String message) {
        Log.d(TAG, "log.list: " + message);
        Globals.writeToMLOG(level, TAG + "/log.list", message);
    }
}
