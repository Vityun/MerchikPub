package ua.com.merchik.merchik.data.Database.Room;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.google.gson.annotations.SerializedName;

@Entity(tableName = "client_dosie", indices = @Index({"client_id", "theme_id"}))
public class ClientDossierSDB {
    @PrimaryKey @NonNull @ColumnInfo(name = "ID") @SerializedName("ID")
    public String id = "";
    @ColumnInfo(name = "ID_1c") @SerializedName("ID_1c")
    public String id1c;
    @SerializedName("nm")
    public String nm;
    @ColumnInfo(name = "client_id") @SerializedName("client_id")
    public String clientId;
    @ColumnInfo(name = "client_id2") @SerializedName("client_id2")
    public String clientId2;
    @ColumnInfo(name = "addr_id") @SerializedName("addr_id")
    public String addrId;
    @ColumnInfo(name = "opinion_id") @SerializedName("opinion_id")
    public String opinionId;
    @SerializedName("dt")
    public String dt;
    @ColumnInfo(name = "doc_num") @SerializedName("doc_num")
    public String docNum;
    @SerializedName("notes")
    public String notes;
    @ColumnInfo(name = "controller_id") @SerializedName("controller_id")
    public String controllerId;
    @ColumnInfo(name = "theme_id") @SerializedName("theme_id")
    public String themeId;
    @SerializedName("amount")
    public String amount;
    @SerializedName("duration")
    public String duration;
    @SerializedName("total")
    public String total;
    @ColumnInfo(name = "author_id") @SerializedName("author_id")
    public String authorId;
    @ColumnInfo(name = "dt_change") @SerializedName("dt_change")
    public String dtChange;
}
