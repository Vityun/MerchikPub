package ua.com.merchik.merchik.database.room.DaoInterfaces;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import ua.com.merchik.merchik.data.Database.Room.UsersSDB;

@Dao
public interface UsersDao {
    @Query("SELECT * FROM sotr")
    Flowable<List<UsersSDB>> getAll();

    @Query("SELECT COUNT(*) FROM sotr")
    int getCount();

    @Query("SELECT * FROM sotr WHERE id = :id ORDER BY fio")
    Flowable<List<UsersSDB>> getAllSortedFIO(int id);

    @Query("SELECT * FROM sotr")
    List<UsersSDB> getAll2();

    @Query("SELECT s.fio FROM sotr s WHERE id = :id")
    String getUserName(int id);

    @Query("SELECT * FROM sotr WHERE work_addr_id = :addrId")
    List<UsersSDB> getPTT(int addrId);

    @Query("SELECT * FROM sotr WHERE id = :id")
    UsersSDB getUserById(int id);

    @Query("SELECT * FROM sotr limit 50")
    Flowable<List<UsersSDB>> getAllLim50();

    @Query("SELECT * FROM sotr WHERE id = :id")
    UsersSDB getById(int id);

    @Query("UPDATE sotr SET img_personal_photo_path = :stackId " +
            "WHERE id = :userId AND img_personal_photo_thumb = :url")
    int linkPersonalPhoto(int userId, String url, int stackId);

    @Query("SELECT * FROM sotr WHERE id = :id")
    Flowable<UsersSDB> getByIdF(int id);

    String EKL_PTT_FILTER = " FROM sotr WHERE work_addr_id = :addrId AND fired = 0 " +
            "AND (:requiredPttId IS NULL OR id = :requiredPttId)";
    String EKL_PTT = "SELECT *" + EKL_PTT_FILTER;
    String EKL_PTT_BY_ID = EKL_PTT + " AND id = :pttId";
    String EKL_PTT_MISSING_STATUS = "SELECT EXISTS(SELECT 1 FROM sotr " +
            "WHERE work_addr_id = :addrId AND fired IS NULL)";

    @Query(EKL_PTT_MISSING_STATUS)
    boolean hasEklPttMissingStatus(int addrId);

    @Query("SELECT COUNT(*)" + EKL_PTT_FILTER)
    int countEklPtt(int addrId, Integer requiredPttId);

    @Query(EKL_PTT + " ORDER BY fio")
    List<UsersSDB> getEklPtt(int addrId, Integer requiredPttId);

    @Query(EKL_PTT_BY_ID)
    UsersSDB getEklPttById(int addrId, Integer requiredPttId, int pttId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<UsersSDB> data);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public Completable insertData(List<UsersSDB> data);
}
