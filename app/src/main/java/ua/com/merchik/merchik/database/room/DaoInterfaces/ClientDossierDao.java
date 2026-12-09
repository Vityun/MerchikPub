package ua.com.merchik.merchik.database.room.DaoInterfaces;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import ua.com.merchik.merchik.data.Database.Room.ClientDossierSDB;

@Dao
public interface ClientDossierDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveAll(List<ClientDossierSDB> rows);

    @Query("SELECT COUNT(*) FROM client_dosie")
    long count();

    String PHOTO_SIDE_AMOUNT = "SELECT amount FROM client_dosie WHERE client_id = :clientId AND theme_id = '1298' "
            + "AND CAST(amount AS REAL) >= 0.5 ORDER BY CAST(ID AS INTEGER), ID LIMIT 1";

    @Query(PHOTO_SIDE_AMOUNT)
    String photoSideAmount(String clientId);

    @Query("SELECT * FROM client_dosie WHERE client_id = :clientId AND theme_id = :themeId")
    List<ClientDossierSDB> getByClientAndTheme(String clientId, String themeId);
}
