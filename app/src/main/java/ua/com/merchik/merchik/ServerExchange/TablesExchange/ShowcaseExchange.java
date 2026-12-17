package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import static ua.com.merchik.merchik.database.realm.RealmManager.getAllWorkPlan;
import static ua.com.merchik.merchik.database.realm.RealmManager.getAllWorkPlanWithOutRNO_LIST;
import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import io.realm.RealmResults;
import ua.com.merchik.merchik.ServerExchange.ExchangeInterface;
import ua.com.merchik.merchik.ServerExchange.PhotoFileDownloads;
import ua.com.merchik.merchik.Utils.FileUtils;
import ua.com.merchik.merchik.ViewHolders.Clicks;
import ua.com.merchik.merchik.data.Database.Room.ShowcaseSDB;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm;

public class ShowcaseExchange {

    public void downloadShowcaseTable(ExchangeInterface.ExchangeResponseInterface exchange) {
        CatalogDataExchange.showcases(getAllWorkPlanWithOutRNO_LIST(), new Clicks.clickObjectAndStatus() {
            @Override public void onSuccess(Object data) {
                if (exchange != null) exchange.onSuccess((List<ShowcaseSDB>) data);
            }
            @Override public void onFailure(String error) {
                if (exchange != null) exchange.onFailure(error);
            }
        });
    }

    public void downloadShowcasePhoto(List<ShowcaseSDB> data) {
        List<ShowcaseSDB> photos = new ArrayList<>();
        for (ShowcaseSDB row : data) {
            if (hasPhotoSource(row)) photos.add(row);
        }
        new PhotoFileDownloads().showcases(photos);
    }

    public List<ShowcaseSDB> getSamplePhotosToDownload() {
        List<ShowcaseSDB> showcases = SQL_DB.showcaseDao().getAll();
        Set<Integer> photoIds = new HashSet<>();
        for (ShowcaseSDB row : showcases) if (hasPhotoSource(row)) photoIds.add(row.photoId);
        if (photoIds.isEmpty()) return new ArrayList<>();
        return selectPhotosToDownload(showcases, StackPhotoRealm.getByServerIds(new ArrayList<>(photoIds)));
    }

    static List<ShowcaseSDB> selectPhotosToDownload(List<ShowcaseSDB> showcases, List<StackPhotoDB> cached) {
        Set<Integer> downloaded = new HashSet<>();
        for (StackPhotoDB photo : cached) {
            if (photo == null || photo.getPhotoServerId() == null) continue;
            try {
                int id = Integer.parseInt(photo.getPhotoServerId().trim());
                // Metadata alone must not suppress downloading a missing file.
                if (id > 0 && FileUtils.fileExistsAndNotEmpty(photo.getPhoto_num())) downloaded.add(id);
            } catch (NumberFormatException ignored) { }
        }
        List<ShowcaseSDB> result = new ArrayList<>();
        Set<Integer> queued = new HashSet<>();
        for (ShowcaseSDB row : showcases) {
            if (hasPhotoSource(row) && !downloaded.contains(row.photoId) && queued.add(row.photoId)) result.add(row);
        }
        return result;
    }

    private static boolean hasPhotoSource(ShowcaseSDB row) {
        return row != null && row.photoId != null && row.photoId > 0
                && row.photoBig != null && !row.photoBig.trim().isEmpty()
                && !"0".equals(row.photoBig.trim()) && !"null".equalsIgnoreCase(row.photoBig.trim());
    }

    private List<WpDataDB> getWorkPlanList() {
        RealmResults<WpDataDB> realmResults = getAllWorkPlan(); // Получаем RealmResults
        return realmResults != null ? new ArrayList<>(realmResults) : new ArrayList<>(); // Преобразуем в List
    }

}
