package ua.com.merchik.merchik.data.RetrofitResponse.models;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;
import java.util.List;
import ua.com.merchik.merchik.data.Database.Room.CoordOnMapSDB;

public class CoordOnMapResponse {
    @SerializedName("state") private JsonElement state;
    @SerializedName("need_auth") private JsonElement needAuth;
    @SerializedName("error") public String error;
    @SerializedName("list") public List<CoordOnMapSDB> list;

    public boolean successful() {
        return matchesFlag(state, true) && (needAuth == null || needAuth.isJsonNull() || matchesFlag(needAuth, false));
    }

    private static boolean matchesFlag(JsonElement flag, boolean expected) {
        if (flag == null || !flag.isJsonPrimitive()) return false;
        String value = flag.getAsString();
        return Boolean.toString(expected).equalsIgnoreCase(value) || (expected ? "1" : "0").equals(value);
    }
}
