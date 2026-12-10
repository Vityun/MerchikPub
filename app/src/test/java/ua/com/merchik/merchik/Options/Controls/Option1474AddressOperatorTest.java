package ua.com.merchik.merchik.Options.Controls;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.Test;

import ua.com.merchik.merchik.data.Database.Room.AddressSDB;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.OptionsServer;
import ua.com.merchik.merchik.data.RetrofitResponse.tables.AddressResponse;
import ua.com.merchik.merchik.database.room.DaoInterfaces.CoordOnMapDao;
import ua.com.merchik.merchik.retrofit.FlexibleLongTypeAdapter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class Option1474AddressOperatorTest {
    private final CoordOnMapDao.AddressOperator address = new CoordOnMapDao.AddressOperator();

    @Test public void addressImportsItsCoordinateIndependentlyOfTheStoreId() {
        AddressResponse response = new GsonBuilder().registerTypeAdapter(Long.class, new FlexibleLongTypeAdapter(null))
                .create().fromJson("{\"state\":true,\"list\":[{\"addr_id\":\"42122\",\"geo_code\":\"105\"},"
                        + "{\"addr_id\":\"21480\",\"geo_code\":\"0\"},{\"addr_id\":25110}]}", AddressResponse.class);
        AddressSDB row = response.list.get(0);
        assertEquals(Integer.valueOf(42122), row.id);
        assertEquals(Long.valueOf(105), row.geoCode);
        assertEquals(Long.valueOf(0), response.list.get(1).geoCode);
        assertNull(response.list.get(2).geoCode);
    }

    @Test public void matchesOnlyTheOperatorOfTheVisitAddress() {
        address.geoCode = 105L;
        address.operatorId = 72L;
        assertTrue(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 73));
    }

    @Test public void unassignedOperatorNeverGrantsException() {
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
        address.geoCode = 105L;
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
        address.operatorId = 0L;
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 0));
        address.geoCode = 0L;
        address.operatorId = 72L;
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
    }

    @Test public void serverIndulgenceGrantsExceptionWithoutAddressData() {
        OptionsDB option = downloaded("\"1\"");
        assertEquals(1, option.getIndulgence());
        assertTrue(OptionControlOverTimelinessOfReporting.hasReplacementException(option, null, 72));
    }

    @Test public void explicitServerZeroNoLongerGrantsIndulgenceButOperatorCanStillQualify() {
        OptionsDB option = downloaded("\"0\"");
        assertEquals(0, option.getIndulgence());
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(option, address, 72));
        address.geoCode = 105L;
        address.operatorId = 72L;
        assertTrue(OptionControlOverTimelinessOfReporting.hasReplacementException(option, address, 72));
    }

    @Test public void onlyOneIsAnIndulgence() {
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(new OptionsDB(), null, 72));
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(downloaded("2"), null, 72));
    }

    private static OptionsDB downloaded(String flag) {
        String body = "{\"state\":true,\"list\":[{\"ID\":\"5\",\"option_id\":\"1474\",\"indulgence\":" + flag + "}]}";
        return new Gson().fromJson(body, OptionsServer.class).getList().get(0);
    }
}
