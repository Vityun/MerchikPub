package ua.com.merchik.merchik.database.room.DaoInterfaces;


import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

import ua.com.merchik.merchik.data.ComplaintReportPeriod;
import ua.com.merchik.merchik.data.QuestionAnswerDB;

@Dao
public abstract class QuestionAnswerDao {

    @Query("SELECT COUNT(*) FROM question_answers")
    public abstract long count();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void insertAll(List<QuestionAnswerDB> list);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    public abstract void insert(QuestionAnswerDB item);

    @Query("SELECT * FROM question_answers ORDER BY dt DESC")
    public abstract List<QuestionAnswerDB> getAll();

    @Query("SELECT * FROM question_answers WHERE ID = :id LIMIT 1")
    public abstract QuestionAnswerDB getById(long id);

    @Query("SELECT * FROM question_answers WHERE user_id = :userId ORDER BY dt DESC")
    public abstract List<QuestionAnswerDB> getByUserId(long userId);

    @Query("SELECT * FROM question_answers WHERE id_quest = :questId ORDER BY dt DESC")
    public abstract List<QuestionAnswerDB> getByQuestId(int questId);

    @Query("DELETE FROM question_answers")
    public abstract void clear();

    @Query(
            "SELECT * FROM question_answers " +
                    "WHERE user_id = :userId " +
                    "AND dt >= :dateFrom " +
                    "AND dt < :endExclusive " +
                    "AND (" +
                    "   id_quest IN (:themeIds) " +
                    "   OR id_quest_com IN (:themeIds)" +
                    ") " +
                    "ORDER BY dt DESC"
    )
    public abstract List<QuestionAnswerDB> getComplaintsByUserAndPeriod(
            long userId,
            long dateFrom,
            long endExclusive,
            List<Integer> themeIds
    );

    public List<QuestionAnswerDB> getComplaintsForReport(long userId, long documentSec, List<Integer> themeIds) {
        ComplaintReportPeriod period = new ComplaintReportPeriod(documentSec);
        return getComplaintsByUserAndPeriod(userId, period.startSec(), period.endExclusiveSec(), themeIds);
    }

    @Transaction
    public void replaceAll(List<QuestionAnswerDB> list) {
        clear();

        if (list != null && !list.isEmpty()) {
            insertAll(list);
        }
    }

    @Query("SELECT * FROM question_answers WHERE ID > :minId ORDER BY ID ASC")
    public abstract List<QuestionAnswerDB> getAllForUploadTest(long minId);

    @Query("SELECT * FROM question_answers WHERE ID > :minId AND user_id = :userId ORDER BY ID ASC")
    public abstract List<QuestionAnswerDB> getPendingForUpload(long minId, long userId);

    @Query("SELECT * FROM question_answers WHERE ID > :minId AND user_id = :userId ORDER BY ID ASC LIMIT 1")
    public abstract QuestionAnswerDB getNextForUpload(long minId, long userId);

    static final String HAS_DOWNLOADED_ANSWER = "SELECT EXISTS(SELECT 1 FROM question_answers WHERE ID > 0 AND ID < :localIdMin " +
            "AND user_id = :userId AND element_id = :elementId AND ifnull(object_id, '') = ifnull(:objectId, ''))";

    @Query(HAS_DOWNLOADED_ANSWER)
    public abstract boolean hasDownloadedAnswer(long localIdMin, long userId, String elementId, String objectId);


    @Query(
            "SELECT dt " +
                    "FROM question_answers " +
                    "WHERE (id_quest = :themeId OR id_quest_com = :themeId) " +
                    "AND kli_id = :clientId " +
                    "AND adr_id = :addressId " +
                    "AND dt >= :fromSeconds " +
                    "ORDER BY dt DESC " +
                    "LIMIT 1"
    )
    public abstract Long findLastComplaintDate(
            int themeId,
            String clientId,
            String addressId,
            long fromSeconds
    );


    @Query(
            "SELECT * " +
                    "FROM question_answers " +
                    "WHERE kli_id = :clientId " +
                    "AND adr_id = :addressId " +
                    "AND dt >= :fromSeconds " +
                    "ORDER BY dt DESC"
    )
    public abstract List<QuestionAnswerDB> getByAddressClientAndDateRange(
            String clientId,
            String addressId,
            long fromSeconds
    );
}
