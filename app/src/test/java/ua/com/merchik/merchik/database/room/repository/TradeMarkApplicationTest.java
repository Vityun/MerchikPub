package ua.com.merchik.merchik.database.room.repository;

import androidx.sqlite.db.SupportSQLiteDatabase;

import com.google.gson.GsonBuilder;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import ua.com.merchik.merchik.data.Database.Room.TradeMarkSDB;
import ua.com.merchik.merchik.data.RealmModels.TradeMarkDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.TradeMarkResponse;
import ua.com.merchik.merchik.database.room.DaoInterfaces.TradeMarkDao;
import ua.com.merchik.merchik.database.room.RoomManager;

import static org.junit.Assert.*;

public class TradeMarkApplicationTest {
    @Test public void migrationOnlyAddsTheNullableColumn() {
        List<String> sql = new ArrayList<>();
        SupportSQLiteDatabase db = (SupportSQLiteDatabase) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{SupportSQLiteDatabase.class}, (proxy, method, args) -> {
                    if (!"execSQL".equals(method.getName())) throw new UnsupportedOperationException(method.getName());
                    sql.add((String) args[0]);
                    return null;
                });
        assertEquals(89, RoomManager.MIGRATION_89_90.startVersion);
        assertEquals(90, RoomManager.MIGRATION_89_90.endVersion);
        RoomManager.MIGRATION_89_90.migrate(db);
        assertEquals(Collections.singletonList("ALTER TABLE trade_mark ADD COLUMN application TEXT"), sql);
    }

    @Test public void fullListAndPartialRefreshUseTheWireNameAndPreserveStringContents() {
        MemoryDao dao = new MemoryDao();
        importList(dao, "{\"ID\":\"1\",\"nm\":\"One\",\"app\":\" 01 \"},{\"ID\":\"2\",\"app\":\"\"}");
        assertEquals(" 01 ", read(dao, "1").getApplication());
        assertEquals("", read(dao, "2").getApplication());
        importList(dao, "{\"ID\":\"1\",\"nm\":\"Updated\"}");
        assertEquals("Updated", read(dao, "1").getNm());
        assertEquals(" 01 ", read(dao, "1").getApplication());
        importList(dao, "{\"ID\":\"1\",\"app\":\"\"}");
        assertEquals("", read(dao, "1").getApplication());
        assertEquals(2, dao.getCount());
    }

    @Test public void legacyRowIsUnknownUntilAStringIsDownloaded() {
        MemoryDao dao = new MemoryDao();
        importList(dao, "{\"ID\":\"1\"}");
        assertNull(read(dao, "1").getApplication());
        importList(dao, "{\"ID\":\"1\",\"app\":\"mobile\"}");
        importList(dao, "{\"ID\":\"1\",\"app\":null}");
        assertEquals("mobile", read(dao, "1").getApplication());
    }

    private static void importList(MemoryDao dao, String rows) {
        TradeMarkResponse response = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create()
                .fromJson("{\"state\":true,\"list\":[" + rows + "]}", TradeMarkResponse.class);
        List<TradeMarkSDB> mapped = new ArrayList<>();
        for (TradeMarkDB item : response.getList()) mapped.add(ReferenceDictionaryRepository.toRoom(item));
        dao.insertAll(mapped);
    }

    private static TradeMarkDB read(MemoryDao dao, String id) {
        return ReferenceDictionaryRepository.toLegacy(dao.getById(id));
    }

    private static final class MemoryDao implements TradeMarkDao {
        private final Map<String, TradeMarkSDB> rows = new LinkedHashMap<>();
        @Override public int getCount() { return rows.size(); }
        @Override public TradeMarkSDB getById(String id) { return rows.get(id); }
        @Override public void insert(TradeMarkSDB row) { rows.put(row.id, row); }
        @Override public List<TradeMarkSDB> getAll() { return new ArrayList<>(rows.values()); }
        @Override public List<TradeMarkSDB> getByIds(String[] ids) { throw new UnsupportedOperationException(); }
    }
}
