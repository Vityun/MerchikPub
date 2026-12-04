package ua.com.merchik.merchik.Options.Controls;

import com.google.gson.Gson;
import org.junit.Test;

import ua.com.merchik.merchik.data.Database.Room.AddressSDB;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RetrofitResponse.models.OptionsServer;
import ua.com.merchik.merchik.database.room.DaoInterfaces.CoordOnMapDao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class Option1474AddressOperatorTest {
    private final CoordOnMapDao.AddressOperator address = new CoordOnMapDao.AddressOperator();

    @Test public void addressImportsItsCoordinateIndependentlyOfTheStoreId() {
        AddressSDB row = new Gson().fromJson("{\"addr_id\":\"42122\",\"coord_id\":\"109\"}", AddressSDB.class);
        assertEquals(Integer.valueOf(42122), row.id);
        assertEquals(Long.valueOf(109), row.coordId);
        assertNull(new Gson().fromJson("{\"addr_id\":42122}", AddressSDB.class).coordId);
    }

    @Test public void matchesOnlyTheOperatorOfTheVisitAddress() {
        address.coordId = 109L;
        address.operatorId = 72L;
        assertTrue(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 73));
    }

    @Test public void unassignedOperatorNeverGrantsException() {
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
        address.coordId = 109L;
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 72));
        address.operatorId = 0L;
        assertFalse(OptionControlOverTimelinessOfReporting.hasReplacementException(null, address, 0));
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
        address.coordId = 109L;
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
