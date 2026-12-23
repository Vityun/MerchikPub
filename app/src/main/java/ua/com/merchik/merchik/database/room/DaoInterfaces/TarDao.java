package ua.com.merchik.merchik.database.room.DaoInterfaces;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Embedded;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Flowable;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;

// Задачи и рекламации
@Dao
public interface TarDao {
    String PREMIUM_RECLAMATIONS_QUERY = "SELECT * FROM tasks_and_reclamations "
            + "WHERE tp = :tarType AND vinovnik = :usertId AND dt_real_post > 0 "
            + "AND dt_real_post >= :dtFrom AND dt_real_post < :dtToExclusive";

    @Query("SELECT COUNT(*) FROM tasks_and_reclamations")
    long count();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertSync(List<TasksAndReclamationsSDB> data);

    @Query("SELECT * FROM tasks_and_reclamations")
    List<TasksAndReclamationsSDB> getAll();

    // Direct links are independent of the current role. IS preserves null-safe client equality.
    String FOR_VISIT_UPLOAD = "SELECT * FROM tasks_and_reclamations WHERE code_dad2_src_doc = :dad2 OR code_dad2 = :dad2 " +
            "OR (addr = :address AND client IS :clientId AND (vinovnik = :user OR author = :user " +
            "OR vinovnik2 = :user OR zamena_user_id = :user))";

    @Query(FOR_VISIT_UPLOAD)
    List<TasksAndReclamationsSDB> getForVisitUpload(long dad2, int address, String clientId, int user);

    @Query("SELECT * FROM tasks_and_reclamations WHERE tp = :tp")
    List<TasksAndReclamationsSDB> getAllByTp(int tp);

//    @Query("SELECT * FROM tasks_and_reclamations")
    @Query("SELECT tar.*, addr.location_xd AS coord_X , addr.location_yd AS coord_Y FROM tasks_and_reclamations tar LEFT JOIN address addr ON tar.addr = addr.id GROUP BY tar.addr ORDER BY dt ;")
    List<TasksAndReclamationsSDB> getAllJoinAddressSDB();

//    @Query("SELECT * FROM tasks_and_reclamations WHERE tp = :tp")
//    List<TasksAndReclamationsSDB> getAllByTp(int tp);

    @Query("SELECT tar.*, addr.nm AS addr_nm, cl.nm AS client_nm, sot.fio AS sotr_nm FROM tasks_and_reclamations tar \n" +
            "LEFT JOIN address addr ON tar.addr = addr.id\n" +
            "LEFT JOIN client cl ON tar.client = cl.id\n" +
            "LEFT JOIN sotr sot ON tar.vinovnik = sot.id\n" +
            "WHERE tp = :tp AND dt >:dt AND (vinovnik = :userId OR vinovnik2 = :userId OR zamena_user_id = :userId)\n" +
            "ORDER BY dt DESC;")
    List<TasksAndReclamationsSDB> getAllByTp(int userId, int tp, long dt);

    String HOME_QUERY = "SELECT tar.*, addr.nm AS addr_nm, cl.nm AS client_nm, sot.fio AS sotr_nm, theme.nm AS themeName "
            + "FROM tasks_and_reclamations tar "
            + "LEFT JOIN address addr ON tar.addr = addr.id "
            + "LEFT JOIN client cl ON tar.client = cl.id "
            + "LEFT JOIN sotr sot ON tar.vinovnik = sot.id "
            + "LEFT JOIN theme_list theme ON theme.id = CAST(tar.theme_id AS TEXT) "
            + "WHERE (:tarId > 0 AND tar.id = :tarId) OR "
            + "(:tarId = 0 AND tar.tp = :tp AND tar.dt > :dt "
            + "AND (tar.vinovnik = :userId OR tar.vinovnik2 = :userId OR tar.zamena_user_id = :userId)) "
            + "ORDER BY tar.dt DESC";

    @Query(HOME_QUERY)
    Flowable<List<HomeRow>> observeHome(int userId, int tp, long dt, int tarId);

    String COMMENT_DOCUMENT = "SELECT tar.id, tar.tp, tar.dt, tar.id_1c AS id1c, tar.comment, tar.client, tar.addr, " +
            "COALESCE(NULLIF(TRIM(cl.nm), ''), tar.client_nm) AS customer, " +
            "COALESCE(NULLIF(TRIM(addr.nm), ''), tar.addr_nm) AS address " +
            "FROM tasks_and_reclamations tar " +
            "LEFT JOIN address addr ON tar.addr = addr.id " +
            "LEFT JOIN client cl ON tar.client = cl.id ";

    @Query(COMMENT_DOCUMENT + "WHERE tar.id = :id")
    CommentDocument commentDocument(int id);

    @Query(COMMENT_DOCUMENT + "WHERE tar.tp = 1 AND tar.id > 0 AND TRIM(tar.comment) != '' " +
            "AND (tar.vinovnik = :userId OR tar.vinovnik2 = :userId OR tar.zamena_user_id = :userId) " +
            "ORDER BY (tar.state = 0) DESC, tar.dt DESC, tar.id DESC LIMIT 1")
    CommentDocument previewTask(int userId);

    class CommentDocument {
        public int id;
        public Integer tp;
        public Long dt;
        public String id1c;
        public String comment;
        public String client;
        public Integer addr;
        public String customer;
        public String address;
    }

    String ACTIVE_COUNT_QUERY = "SELECT COUNT(*) FROM tasks_and_reclamations "
            + "WHERE tp = :tp AND state = 0 AND dt > :dt "
            + "AND (vinovnik = :userId OR vinovnik2 = :userId OR zamena_user_id = :userId)";

    @Query(ACTIVE_COUNT_QUERY)
    LiveData<Long> observeActiveCount(int userId, int tp, long dt);

    // Pika
    @Query("SELECT tar.*, addr.nm AS addr_nm, cl.nm AS client_nm, sot.fio AS sotr_nm FROM tasks_and_reclamations tar \n" +
            "LEFT JOIN address addr ON tar.addr = addr.id\n" +
            "LEFT JOIN client cl ON tar.client = cl.id\n" +
            "LEFT JOIN sotr sot ON tar.vinovnik = sot.id\n" +
            "WHERE tp = :tp AND dt >:dt AND state=0 AND (vinovnik = :userId OR vinovnik2 = :userId OR zamena_user_id = :userId)\n" +
            "ORDER BY dt DESC;")
    List<TasksAndReclamationsSDB> getAllActiveByTp(int userId, int tp, long dt);


    @Query("SELECT tar.*, addr.nm AS addr_nm, cl.nm AS client_nm, sot.fio AS sotr_nm FROM tasks_and_reclamations tar \n" +
            "LEFT JOIN address addr ON tar.addr = addr.id\n" +
            "LEFT JOIN client cl ON tar.client = cl.id\n" +
            "LEFT JOIN sotr sot ON tar.vinovnik = sot.id\n" +
            "WHERE tp = :tp AND dt BETWEEN :dtFrom AND :dtTo AND (:theme IS NULL OR theme_id = :theme) AND (:status IS NULL OR state = :status)\n" +
            "ORDER BY dt DESC;")
    List<TasksAndReclamationsSDB> getTaRBy(int tp, Long dtFrom, Long dtTo, Integer theme, Integer status);
//    AND (:theme IS NULL OR theme_id = :theme) AND (:status IS NULL OR state = :status)

    @Query("SELECT tar.*, addr.nm AS addr_nm, cl.nm AS client_nm, sot.fio AS sotr_nm FROM tasks_and_reclamations tar \n" +
            "LEFT JOIN address addr ON tar.addr = addr.id\n" +
            "LEFT JOIN client cl ON tar.client = cl.id\n" +
            "LEFT JOIN sotr sot ON tar.vinovnik = sot.id\n" +
            "WHERE tp = :tp AND addr = :address AND client = :client AND dt >= :dt\n" +
            "ORDER BY dt DESC;")
    List<TasksAndReclamationsSDB> getAllByInfo(int tp, String client, int address, long dt);

    @Query("SELECT tar.*, addr.nm AS addr_nm, cl.nm AS client_nm, sot.fio AS sotr_nm FROM tasks_and_reclamations tar \n" +
            "LEFT JOIN address addr ON tar.addr = addr.id\n" +
            "LEFT JOIN client cl ON tar.client = cl.id\n" +
            "LEFT JOIN sotr sot ON tar.vinovnik = sot.id\n" +
            "WHERE tp = :tp AND state = :state AND addr = :address AND client = :client AND dt >= :dt\n" +
            "ORDER BY dt DESC;")
    List<TasksAndReclamationsSDB> getAllByInfo(int tp, String client, int address, long dt, int state);


    @Query("SELECT tar.*, addr.nm AS addr_nm FROM tasks_and_reclamations tar LEFT JOIN address addr ON tar.addr = addr.id WHERE state = :state AND addr = :address ORDER BY client")
    List<TasksAndReclamationsSDB> getAllByInfo(int state, int address);


    /**
     * 0 - выгружен
     * 1 - надо выгрузить
     * NULL - получено с сервера
     * */
    @Query("SELECT * FROM tasks_and_reclamations WHERE uploadStatus = :uploadStatus")
    List<TasksAndReclamationsSDB> getByUploadStatus(Integer uploadStatus);

    @Query("SELECT * FROM tasks_and_reclamations WHERE uploadStatus = 1 AND vote_score > 0 AND vinovnik_score > 0")
    TasksAndReclamationsSDB getByUploadStatusVotes();

    @Query("SELECT * FROM tasks_and_reclamations WHERE tp = :tp")
    Flowable<List<TasksAndReclamationsSDB>> getAllByTpRx(int tp);

    @Query("SELECT * FROM tasks_and_reclamations WHERE id = :id")
    TasksAndReclamationsSDB getById(int id);

    @Query("UPDATE tasks_and_reclamations SET last_answer = :replacement " +
            "WHERE id = :id AND last_answer_user_id = :user AND last_answer = :original")
    int correctLastAnswer(int id, int user, String original, String replacement);

    @Query("SELECT last_answer FROM tasks_and_reclamations WHERE id = :id")
    LiveData<String> observeLastAnswer(int id);

    // A rating can be saved from a tab opened before the last reply was corrected.
    @Query("UPDATE tasks_and_reclamations SET vote_score = :score WHERE id = :id")
    Completable saveTaskRating(int id, int score);

    @Query("UPDATE tasks_and_reclamations SET vinovnik_score = :score, vinovnik_score_dt = :time, " +
            "vinovnik_score_user_id = :user, vinovnik_score_comment = :comment, voteDtUpload = 0 WHERE id = :id")
    Completable saveObjectivityRating(int id, int score, long time, int user, String comment);

    @Query("DELETE FROM tasks_and_reclamations WHERE id = :id")
    void deleteByIdSync(int id);

    @Query("SELECT * FROM tasks_and_reclamations WHERE id_1c = :number AND tp = :tp LIMIT 1")
    TasksAndReclamationsSDB getByDocumentNumber(String number, int tp);

    @Query("SELECT EXISTS (SELECT 1 FROM tasks_and_reclamations AS tar " +
            "INNER JOIN theme_list AS theme ON theme.id = CAST(tar.theme_id AS TEXT) " +
            "WHERE :codeDad2 > 0 AND tar.code_dad2_src_doc = :codeDad2 " +
            "AND (theme.need_report = 1 OR theme.tp = '2'))")
    boolean hasReportCorrectionRequestBySourceDad2(long codeDad2);

    @Query("SELECT tar.id, tar.id_1c AS id1c, tar.code_dad2 AS codeDad2, " +
            "tar.code_dad2_src_doc AS codeDad2SrcDoc, tar.theme_id AS themeId, tar.state, tar.tp, " +
            "theme.id AS matchedThemeId, theme.tp AS themeTp, theme.need_report AS needReport " +
            "FROM tasks_and_reclamations AS tar " +
            "LEFT JOIN theme_list AS theme ON theme.id = CAST(tar.theme_id AS TEXT) " +
            "WHERE :codeDad2 > 0 AND (tar.code_dad2_src_doc = :codeDad2 OR tar.code_dad2 = :codeDad2) " +
            "ORDER BY (tar.code_dad2_src_doc = :codeDad2) DESC, tar.id DESC LIMIT :limit")
    List<ReportCorrectionDiagnostic> getReportCorrectionDiagnostics(long codeDad2, int limit);

    @Query("DELETE FROM tasks_and_reclamations WHERE code_dad2 = :codeDad2 OR code_dad2_src_doc = :codeDad2")
    void deleteByCodeDad2Sync(long codeDad2);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    Completable insertData(List<TasksAndReclamationsSDB> data);

    /**
     * Для опции контроля Задач 135329(
     * */
    @Query("SELECT * FROM tasks_and_reclamations WHERE tp = :tarType AND addr = :addressId AND (vinovnik = :userId OR vinovnik2 = :userId OR zamena_user_id = :userId) AND state = :state AND dt BETWEEN :dtFrom AND :dtTo")
    List<TasksAndReclamationsSDB> getTARForOptionControl(Integer tarType, int addressId, int userId, int state, Long dtFrom, Long dtTo);

    @Query("SELECT * FROM tasks_and_reclamations WHERE (vinovnik = :userId OR vinovnik2 = :userId OR zamena_user_id = :userId) AND tp = :tarType AND addr = :addressId AND client = :clientId  AND state = :state AND dt BETWEEN :dtFrom AND :dtTo")
//    @Query("SELECT * FROM tasks_and_reclamations WHERE tp = :tarType AND addr = :addressId AND client = :clientId AND (vinovnik = :userId OR vinovnik2 = :userId OR zamena_user_id = :userId) AND state = :state AND dt BETWEEN :dtFrom AND :dtTo")
    List<TasksAndReclamationsSDB> getTARForOptionControl150822(Integer tarType, int addressId, String clientId, int userId, int state, Long dtFrom, Long dtTo);

    @Query(PREMIUM_RECLAMATIONS_QUERY)
    List<TasksAndReclamationsSDB> getTARForOptionControl135061(Integer tarType, Long dtFrom, Long dtToExclusive, Integer usertId);

    @Query("SELECT * FROM tasks_and_reclamations WHERE client = :clientId")
    List<TasksAndReclamationsSDB> getByClientIdFilter(String clientId);

    @Query("SELECT * FROM tasks_and_reclamations WHERE addr = :addressId")
    List<TasksAndReclamationsSDB> getByAddressIdFilter(int addressId);

    @Query("SELECT * FROM tasks_and_reclamations WHERE state = :tarType")
    List<TasksAndReclamationsSDB> getByTarTypeFilter(Integer tarType);

    @Query("SELECT * FROM tasks_and_reclamations WHERE dt BETWEEN :fromDate AND :toDate")
    List<TasksAndReclamationsSDB> getByDateRangeFilter(Long fromDate, Long toDate);

    @Query("SELECT * FROM tasks_and_reclamations WHERE voteDtUpload = 0")
    List<TasksAndReclamationsSDB> getTARVotesToUpload();

    class HomeRow {
        @Embedded
        public TasksAndReclamationsSDB record;
        public String themeName;
    }

    class ReportCorrectionDiagnostic {
        public Integer id;
        public String id1c;
        public Long codeDad2;
        public Long codeDad2SrcDoc;
        public Integer themeId;
        public Integer state;
        public Integer tp;
        public String matchedThemeId;
        public String themeTp;
        public Integer needReport;
    }
}

/*SELECT tar.*, addr.nm FROM tasks_and_reclamations tar
LEFT JOIN address addr ON tar.addr = addr.id
LEFT JOIN client cl ON tar.client = cl.nm
LEFT JOIN sotr sot ON tar.vinovnik = sot.id
WHERE tp = :tp
ORDER BY dt;*/
