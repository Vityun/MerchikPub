package ua.com.merchik.merchik.data.RetrofitResponse.models;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;

import java.util.List;
import java.util.Collections;
import java.util.Map;

import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;

public class ReportPrepareServer {

    @SerializedName("state")
    @Expose
    private Boolean state;
    @SerializedName("error")
    @Expose
    private String error;
    @SerializedName("list")
    @Expose
    private List<ReportPrepareDB> list = null;

    private transient Map<Integer, String> rawFaceCandidates = Collections.emptyMap();

    public Map<Integer, String> getRawFaceCandidates() {
        return rawFaceCandidates;
    }

    public void setRawFaceCandidates(Map<Integer, String> candidates) {
        rawFaceCandidates = candidates;
    }

    public Boolean getState() {
        return state;
    }

    public void setState(Boolean state) {
        this.state = state;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public List<ReportPrepareDB> getList() {
        return list;
    }

    public void setList(List<ReportPrepareDB> list) {
        this.list = list;
    }

}
