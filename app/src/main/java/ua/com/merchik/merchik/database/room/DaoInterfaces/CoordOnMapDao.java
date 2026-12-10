package ua.com.merchik.merchik.database.room.DaoInterfaces;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

import ua.com.merchik.merchik.data.Database.Room.CoordOnMapSDB;

@Dao
public interface CoordOnMapDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveAll(List<CoordOnMapSDB> rows);

    @Query("SELECT COUNT(*) FROM coord_on_map")
    long count();

    @Query("SELECT * FROM coord_on_map WHERE ID = :id")
    CoordOnMapSDB getById(long id);

    class AddressOperator {
        public Long geoCode;
        public Long operatorId;
    }

    String SELECT_ADDRESS_OPERATOR = "SELECT a.geo_code AS geoCode, c.operator_id AS operatorId FROM address a "
            + "LEFT JOIN coord_on_map c ON c.ID = a.geo_code AND a.geo_code > 0 WHERE a.id = :addrId";

    @Query(SELECT_ADDRESS_OPERATOR)
    AddressOperator getAddressOperator(int addrId);
}
