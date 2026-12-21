package ua.com.merchik.merchik.data.RetrofitResponse.models;

import com.google.gson.JsonElement;
import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;

import java.util.List;

import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

public class TARCommentsResponse {
    @SerializedName("error")
    public JsonElement error;

    @SerializedName("state")
    @Expose
    private Boolean state;
    @SerializedName("list")
    @Expose
    private List<TARCommentsDB> list = null;

    public Boolean getState() {
        return state;
    }

    public void setState(Boolean state) {
        this.state = state;
    }

    public List<TARCommentsDB> getList() {
        return list;
    }

    public void setList(List<TARCommentsDB> list) {
        this.list = list;
    }

}
