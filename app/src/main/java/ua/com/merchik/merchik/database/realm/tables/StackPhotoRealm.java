package ua.com.merchik.merchik.database.realm.tables;

import static ua.com.merchik.merchik.database.realm.RealmManager.INSTANCE;

import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.realm.Case;
import io.realm.Realm;
import io.realm.RealmQuery;
import io.realm.RealmObject;
import io.realm.RealmResults;
import io.realm.Sort;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy;
import ua.com.merchik.merchik.Utils.ReportPhotos;
import ua.com.merchik.merchik.ServerExchange.PhotoCommentSync;
import ua.com.merchik.merchik.ServerExchange.VisitRecoveryEdits;
import ua.com.merchik.merchik.ServerExchange.StackPhotoSyncPolicy;
import ua.com.merchik.merchik.ServerExchange.TarCommentPhotoLinks;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RetrofitResponse.photos.PhotoInfoResponseList;
import ua.com.merchik.merchik.data.TestJsonUpload.PhotoFromSite.PhotoInformationData;
import ua.com.merchik.merchik.database.realm.RealmManager;

public class StackPhotoRealm {

    public static boolean insertGalleryPhotoIfNew(StackPhotoDB photo) {
        boolean inserted = insertGalleryPhotoIfNew(INSTANCE, photo);
        if (inserted) VisitRecoveryEdits.record(photo.getCode_dad2());
        return inserted;
    }

    static boolean insertGalleryPhotoIfNew(Realm db, StackPhotoDB photo) {
        boolean[] inserted = {false};
        db.executeTransaction(realm -> {
            if (photo.code_dad2 != 0) {
                RealmQuery<StackPhotoDB> sameFile = realm.where(StackPhotoDB.class)
                        .equalTo("code_dad2", photo.code_dad2).beginGroup()
                        .equalTo("photo_hash", photo.getPhoto_hash(), Case.INSENSITIVE);
                if (PhotoEvidencePolicy.isUsableHash(photo.gallerySourceHash)) {
                    sameFile.or().equalTo("gallerySourceHash", photo.gallerySourceHash, Case.INSENSITIVE)
                            .or().equalTo("photo_hash", photo.gallerySourceHash, Case.INSENSITIVE);
                }
                if (!ReportPhotos.ready(sameFile.endGroup().findAll()).isEmpty()) return;
            }

            photo.setId(Math.toIntExact(RealmManager.stackPhotoGetLastId(realm) + 1));
            realm.insert(photo);
            inserted[0] = true;
        });
        return inserted[0];
    }

    private interface PhotoUpdate {
        boolean apply(StackPhotoDB current);
    }

    private static boolean updateExisting(StackPhotoDB snapshot, String operation, PhotoUpdate update) {
        if (snapshot == null || (RealmObject.isManaged(snapshot) && !RealmObject.isValid(snapshot))) {
            Globals.writeToMLOG("ERROR", "StackPhotoSync", operation + ": invalid snapshot");
            return false;
        }
        int localId = snapshot.getId();
        boolean[] applied = {false};
        INSTANCE.executeTransaction(realm -> {
            StackPhotoDB current = realm.where(StackPhotoDB.class).equalTo("id", localId).findFirst();
            if (StackPhotoSyncPolicy.samePhoto(current, snapshot)) applied[0] = update.apply(current);
            Globals.writeToMLOG("INFO", "StackPhotoSync", operation + ": localId=" + localId
                    + ", hash=" + snapshot.getPhoto_hash() + ", applied=" + applied[0]
                    + ", serverId=" + (current == null ? null : current.getPhotoServerId())
                    + ", commentPending=" + (current != null && current.isCommentUpload()));
        });
        return applied[0];
    }

    public static boolean markUploadSucceeded(StackPhotoDB sent) {
        return updateExisting(sent, "uploadSuccess", current ->
                StackPhotoSyncPolicy.uploadSucceeded(current, sent, System.currentTimeMillis()));
    }

    public static boolean markUploadFailed(StackPhotoDB sent, String error) {
        return updateExisting(sent, "uploadFailure", current ->
                StackPhotoSyncPolicy.uploadFailed(current, sent, error, System.currentTimeMillis()));
    }

    public static boolean updateServerDetails(StackPhotoDB sent, String serverId, String url, long uploadedAt) {
        TarCommentPhotoLinks links = new TarCommentPhotoLinks();
        boolean[] commentPending = {false};
        boolean saved = updateExisting(sent, "serverDetails responseId=" + serverId, current -> {
            boolean applied = StackPhotoSyncPolicy.receivedServerDetails(current, sent, serverId, url, uploadedAt);
            if (applied) links.photoResolved(INSTANCE, current);
            commentPending[0] = applied && current.isCommentUpload();
            return applied;
        });
        links.dispatch();
        if (commentPending[0]) PhotoCommentSync.changed();
        return saved;
    }

    private static boolean editPhoto(StackPhotoDB snapshot, String operation, PhotoUpdate edit) {
        long[] editedVisit = {0};
        boolean saved = updateExisting(snapshot, operation, current -> {
            String comment = current.getComment();
            String mark = current.getMark();
            Integer dvi = current.isDvi();
            if (!edit.apply(current)) return false;
            if (!java.util.Objects.equals(comment, current.getComment())
                    || !java.util.Objects.equals(mark, current.getMark())
                    || !java.util.Objects.equals(dvi, current.isDvi())) {
                editedVisit[0] = current.getCode_dad2();
            }
            return true;
        });
        if (saved && editedVisit[0] > 0) VisitRecoveryEdits.record(editedVisit[0]);
        return saved;
    }

    public static boolean saveComment(StackPhotoDB snapshot, String text) {
        long now = System.currentTimeMillis() / 1000;
        boolean saved = editPhoto(snapshot, "editComment", current -> {
            StackPhotoSyncPolicy.editComment(current, text, now);
            return true;
        });
        if (saved && !RealmObject.isManaged(snapshot)) {
            StackPhotoSyncPolicy.editComment(snapshot, text, now);
        }
        if (saved) PhotoCommentSync.changed();
        return saved;
    }

    public static boolean saveRating(StackPhotoDB snapshot, String mark, String comment) {
        long now = System.currentTimeMillis() / 1000;
        boolean saved = editPhoto(snapshot, "editRating", current -> {
            current.setMark(mark);
            current.setMarkUpload(true);
            if (comment != null) StackPhotoSyncPolicy.editComment(current, comment, now);
            return true;
        });
        if (saved && !RealmObject.isManaged(snapshot)) {
            snapshot.setMark(mark);
            snapshot.setMarkUpload(true);
            if (comment != null) StackPhotoSyncPolicy.editComment(snapshot, comment, now);
        }
        if (saved && comment != null) PhotoCommentSync.changed();
        return saved;
    }

    public static boolean saveDvi(StackPhotoDB snapshot, int dvi) {
        long now = System.currentTimeMillis() / 1000;
        boolean saved = editPhoto(snapshot, "editDvi", current -> {
            StackPhotoSyncPolicy.editDvi(current, dvi, now);
            return true;
        });
        if (saved && !RealmObject.isManaged(snapshot)) {
            StackPhotoSyncPolicy.editDvi(snapshot, dvi, now);
        }
        return saved;
    }

    public static void acknowledgeComments(List<PhotoInformationData> sent) {
        INSTANCE.executeTransaction(realm -> {
            for (PhotoInformationData item : sent) {
                int localId = Integer.parseInt(item.element_id);
                StackPhotoDB current = realm.where(StackPhotoDB.class).equalTo("id", localId).findFirst();
                boolean cleared = StackPhotoSyncPolicy.acknowledgeComment(current, item);
                Globals.writeToMLOG("INFO", "StackPhotoSync", "commentAck: localId=" + localId
                        + ", serverId=" + item.id + ", cleared=" + cleared
                        + (cleared ? "" : ", reason=changed_or_missing"));
            }
        });
    }

    public static void acknowledgeDvi(List<PhotoInformationData> sent, List<PhotoInfoResponseList> response) {
        INSTANCE.executeTransaction(realm -> {
            for (PhotoInformationData item : sent) {
                if (!StackPhotoSyncPolicy.photoInfoAccepted(item, response)) continue;
                StackPhotoDB current = realm.where(StackPhotoDB.class)
                        .equalTo("id", Integer.parseInt(item.element_id)).findFirst();
                StackPhotoSyncPolicy.acknowledgeDvi(current, item);
            }
        });
    }

    public static void setAll(List<StackPhotoDB> data) {
        INSTANCE.beginTransaction();
        INSTANCE.insertOrUpdate(data);
        INSTANCE.commitTransaction();
    }

    public static StackPhotoDB stackPhotoDBGetPhotoBySiteId(String id) {
        if (id == null || id.equals("")) {
            return null;
        }

        StackPhotoDB stackPhotoDB = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photoServerId", id)
                .findFirst();
        if (stackPhotoDB != null) stackPhotoDB = INSTANCE.copyFromRealm(stackPhotoDB);
        return stackPhotoDB;
    }

    public static StackPhotoDB stackPhotoDBGetPhotoByHASH(String hash) {
        if (hash == null || hash.equals("")) {
            return null;
        }

        StackPhotoDB stackPhotoDB = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photo_hash", hash)
                .findFirst();
        if (stackPhotoDB != null) stackPhotoDB = INSTANCE.copyFromRealm(stackPhotoDB);
        return stackPhotoDB;
    }

    public static StackPhotoDB stackPhotoDBGetPhotoBySiteId2(String id) {
        if (id == null || id.equals("")) {
            return null;
        }
        StackPhotoDB res = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photoServerId", id)
                .findFirst();

        if (res != null) {
            res = INSTANCE.copyFromRealm(res);
        } else {
            return null;
        }
        return res;
    }

    public static List<StackPhotoDB> getAll() {
        return INSTANCE.where(StackPhotoDB.class)
                .findAll();
    }

    public static RealmResults<StackPhotoDB> getAllRealm() {
        return INSTANCE.where(StackPhotoDB.class)
                .findAll();
    }


    public static StackPhotoDB getById(int id) {
        StackPhotoDB stackPhotoDB = INSTANCE.where(StackPhotoDB.class)
                .equalTo("id", id)
                .findFirst();
        if (stackPhotoDB != null) stackPhotoDB = INSTANCE.copyFromRealm(stackPhotoDB);
        return stackPhotoDB;
    }

    public static RealmResults<StackPhotoDB> getById(Integer[] id) {
        return INSTANCE.where(StackPhotoDB.class)
                .in("id", id)
                .findAll();
    }

    public static RealmResults<StackPhotoDB> getByIds(Integer[] id) {
        return INSTANCE.where(StackPhotoDB.class)
                .in("photoServerId", id)
                .findAll();
    }

    public static RealmResults<StackPhotoDB> getByIds2(String[] id) {
        return INSTANCE.where(StackPhotoDB.class)
                .in("photoServerId", id)
                .findAll();
    }

    public static RealmResults<StackPhotoDB> getByServerIds(List<Integer> ids) {
        String[] id = new String[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            id[i] = String.valueOf(ids.get(i));
        }

        return INSTANCE.where(StackPhotoDB.class)
                .in("photoServerId", id)
                .findAll();
    }

    public static StackPhotoDB getByServerId(String id) {
        StackPhotoDB stackPhotoDB = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photoServerId", id)
                .findFirst();
        if (stackPhotoDB != null) stackPhotoDB = INSTANCE.copyFromRealm(stackPhotoDB);
        return stackPhotoDB;
    }

    public static StackPhotoDB getByHash(String hash) {
        StackPhotoDB stackPhotoDB = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photo_hash", hash)
                .findFirst();
        if (stackPhotoDB != null) stackPhotoDB = INSTANCE.copyFromRealm(stackPhotoDB);
        return stackPhotoDB;
    }

    public static StackPhotoDB getByPhotoNum(String photoNum) {
        return INSTANCE.where(StackPhotoDB.class)
                .equalTo("photo_num", photoNum)
                .findFirst();
    }

    public static void deleteByPhotoNum(String photoNum) {
        Globals.writeToMLOG("INFO", "StackPhotoRealm.deleteByPhotoNum", "deleteByPhotoNum: " + photoNum);
        StackPhotoDB data = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photo_num", photoNum)
                .findFirst();

        if (data != null) {
            if (!INSTANCE.isInTransaction()) {
                INSTANCE.beginTransaction();
            }
            data.deleteFromRealm();
            INSTANCE.commitTransaction();
            Globals.writeToMLOG("INFO", "StackPhotoRealm.deleteByPhotoNum status +", "deleteByPhotoNum: " + photoNum);
        }

    }

    public static RealmResults<StackPhotoDB> getTARFilterPhoto(int addr, String customer) {

        Log.d("test", "" + addr + customer);

        if (addr != 0 && !customer.equals("")) {
            return INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .equalTo("addr_id", addr)
                    .equalTo("client_id", customer)
                    .notEqualTo("photo_type", 18)
                    .notEqualTo("photo_type", 29)
                    .notEqualTo("photo_type", 35)
//                    .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                    .findAll();
        } else if (addr != 0 && customer.equals("")) {
            return INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .equalTo("addr_id", addr)
                    .notEqualTo("photo_type", 18)
                    .notEqualTo("photo_type", 29)
                    .notEqualTo("photo_type", 35)
//                    .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                    .findAll();
        } else if (addr == 0 && !customer.equals("")) {
            return INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .equalTo("client_id", customer)
                    .notEqualTo("photo_type", 18)
                    .notEqualTo("photo_type", 29)
                    .notEqualTo("photo_type", 35)
//                    .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                    .findAll();
        } else {
            return INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .notEqualTo("photo_type", 18)
                    .notEqualTo("photo_type", 29)
                    .notEqualTo("photo_type", 35)
//                    .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                    .findAll();
        }
    }

    public static RealmResults<StackPhotoDB> getPhotoByAddrCustomer(int addr, String customer, int type) {
        if (addr != 0 && !customer.equals("")) {
            RealmResults<StackPhotoDB> query = INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .equalTo("addr_id", addr)
                    .equalTo("client_id", customer)
                    .equalTo("photo_type", type)
                    .sort("dt", Sort.DESCENDING)
                    .limit(10)
                    .findAll();
            if (query != null && query.size() > 0) {
                return query;
            }
        }
        return null;
    }

    public static RealmResults<StackPhotoDB> getPlanogramPhoto(int addr, String customer) {
        if (addr != 0 && !customer.equals("")) {
            RealmResults<StackPhotoDB> query = INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .equalTo("addr_id", addr)
                    .equalTo("client_id", customer)
                    .equalTo("photo_type", 5)
                    .sort("dt", Sort.DESCENDING)
//                    .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                    .limit(25)
                    .findAll();
            if (query != null && query.size() > 0) {
                return query;
            }
        }

        if (!customer.equals("")) {
            RealmResults<StackPhotoDB> query = INSTANCE.where(StackPhotoDB.class)
                    .isNotNull("photoServerId")
                    .equalTo("client_id", customer)
                    .equalTo("photo_type", 5)
//                    .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                    .findAll();
            if (query != null && query.size() > 0) {
                return query;
            }
        }

//        return INSTANCE.where(StackPhotoDB.class)
//                .isNotNull("photoServerId")
//                .equalTo("photo_type", 5)
//                .findAll();

        return null;
    }


    /*Проверка есть планограмма или нет*/
    public static boolean checkByType5() {
        StackPhotoDB res = INSTANCE.where(StackPhotoDB.class)
                .equalTo("photo_type", 5)
                .findFirst();

        if (res != null) {
            return true;
        } else {
            return false;
        }
    }


    /**
     * 12.02.2022
     *
     * @return
     */
//    public static List<Integer> findTovarIds(List<Integer> ids) {
//        ArrayList<Integer> result = new ArrayList<>(); // id-шники которых нет в БД
//
//        Log.e("MY_TIME", "START TIME");
//
//        for (Integer tovarId : ids) {
//            StackPhotoDB stackPhotoDB = INSTANCE.where(StackPhotoDB.class)
//                    .equalTo("object_id", tovarId)
//                    .findFirst();
//
//            if (stackPhotoDB == null || stackPhotoDB.getPhoto_num() == null || stackPhotoDB.getPhoto_num().equals("")) {
//                result.add(tovarId);
//            }
//        }
//
//        Log.e("MY_TIME", "END TIME. После проверки всех Товаров");
//
//        return result;
//    }

    /**
     * 12.02.2025
     *
     * Прикольно получилось)) ровно через 3 года переписал метод,
     * немного оптимизировав вместо цикла запросов все получим в одном
     */
    public static List<Integer> findTovarIds(List<Integer> ids) {
        List<Integer> result = new ArrayList<>(); // id-шники которых нет в БД

        // Получаем все StackPhotoDB с object_id из списка ids
        Realm realm = Realm.getDefaultInstance();
        try {
            RealmResults<StackPhotoDB> realmResults = realm.where(StackPhotoDB.class)
                    .in("object_id", ids.toArray(new Integer[0]))
                    .findAll();

            if (realmResults == null || realmResults.isEmpty()) return ids;

            List<StackPhotoDB> stackPhotos = realm.copyFromRealm(realmResults);
            // Создаем множество object_id, которые уже есть в базе
            Set<Integer> existingIds = new HashSet<>();
            for (StackPhotoDB stackPhoto : stackPhotos) {
                if (stackPhoto.getPhoto_num() != null && !stackPhoto.getPhoto_num().isEmpty()) {
                    existingIds.add(stackPhoto.getObject_id());
                }
            }

            // Добавляем в результат только те ID, которых нет в existingIds
            for (Integer tovarId : ids) {
                if (!existingIds.contains(tovarId)) {
                    result.add(tovarId);
                }
            }
        } catch (Exception e) {
            Log.e("!", "e: " + e.getMessage());
        } finally {
            realm.close();
        }

        return result;
    }

    public static RealmResults<StackPhotoDB> getPhoto(long dtFrom, long dtTo, long dad2, int photoType) {
        return INSTANCE.where(StackPhotoDB.class)
                .between("create_time", dtFrom, dtTo)
                .equalTo("code_dad2", dad2)
                .equalTo("photo_type", photoType)
//                .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                .findAll();
    }

    public static RealmResults<StackPhotoDB> getPhotosByRangeDt(long dtFrom, long dtTo, String[] codeIZA, int address_id, int photoType) {
        return INSTANCE.where(StackPhotoDB.class)
                .in("code_iza", codeIZA)
                .equalTo("addr_id", address_id)
                .between("dt", dtFrom, dtTo)
                .equalTo("photo_type", photoType)
                .findAll();
    }

    public static List<StackPhotoDB> getPhotosByDAD2(long dad2, int photoType) {
        return ReportPhotos.ready(INSTANCE.where(StackPhotoDB.class)
                .equalTo("code_dad2", dad2)
                .equalTo("photo_type", photoType)
//                .isNull("showcase_id")  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"
                .findAll());
    }

    public static RealmResults<StackPhotoDB> getPhotosByDAD2AllTypes(long dad2) {
        return INSTANCE.where(StackPhotoDB.class)
                .equalTo("code_dad2", dad2)
                .findAll();
    }

    public static List<StackPhotoDB> getReadyProductPhotos(long dad2, int photoType, String productId) {
        RealmResults<StackPhotoDB> rows = INSTANCE.where(StackPhotoDB.class)
                .equalTo("code_dad2", dad2)
                .equalTo("photo_type", photoType)
                .equalTo("tovar_id", productId)
                .findAll();
        List<StackPhotoDB> photos = new ArrayList<>();
        for (StackPhotoDB row : rows) {
            if (PhotoEvidencePolicy.isReadyPhoto(row.getPhotoServerId(), row.getPhoto_num()))
                photos.add(INSTANCE.copyFromRealm(row));
        }
        return photos;
    }

    public static Map<String, Integer> getReadyProductPhotoCounts(long dad2, int photoType) {
        return countReadyProductPhotos(getPhotosByDAD2(dad2, photoType));
    }

    static Map<String, Integer> countReadyProductPhotos(Iterable<StackPhotoDB> rows) {
        Map<String, Integer> counts = new HashMap<>();
        for (StackPhotoDB row : rows) {
            String productId = row.getTovar_id();
            if (productId == null || productId.trim().isEmpty() || "0".equals(productId)) continue;
            if (PhotoEvidencePolicy.isReadyPhoto(row.getPhotoServerId(), row.getPhoto_num())) {
                Integer count = counts.get(productId);
                counts.put(productId, count == null ? 1 : count + 1);
            }
        }
        return counts;
    }

    public static RealmResults<StackPhotoDB> getPhotosByAddrClientAndTypes(
            long addrId,
            String clientId,
            Integer[] photoTypes
    ) {
        return INSTANCE.where(StackPhotoDB.class)
                .equalTo("addr_id", addrId)
                .equalTo("client_id", clientId)
                .in("photo_type", photoTypes)
                .findAll();
    }


    /**
     * 28.05.2025.
     * Новый запрос к бд когда не надо делать фото если тип 31 и example 78
     */
    public static RealmResults<StackPhotoDB> getPhotosForTypeAndExample(long dad2, int photoType, String example) {
        return INSTANCE.where(StackPhotoDB.class)
                .equalTo("code_dad2", dad2)
                .equalTo("photo_type", photoType)
                .equalTo("example_id", example)
                .findAll();
    }

    public static RealmResults<StackPhotoDB> getPhotosForTypeAndExamples(
            long dad2,
            int photoType,
            String... examples
    ) {
        return INSTANCE.where(StackPhotoDB.class)
                .equalTo("code_dad2", dad2)
                .equalTo("photo_type", photoType)
                .in("example_id", examples)
                .findAll();
    }
    /**
     * 09.01.2023.
     * Универсальная функция для получения Жернала фото
     */
    public static List<StackPhotoDB> getPhoto(Long dtFrom, Long dtTo, Integer userId, Integer addrId, String clientId, Long dad2, Integer photoType, String[] tovIds) {
        RealmResults<StackPhotoDB> res = INSTANCE.where(StackPhotoDB.class).findAll();

//        res = res.where().isNull("showcase_id").findAll();  // Показываем мерчу в ЖФ фото НЕ "ВИТРИН"

        if (res != null) {
            Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.res", "res: " + res.size());
        }

        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.Long dtFrom", "Long dtFrom: " + dtFrom);
        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.Long dtTo", "Long dtTo: " + dtTo);
        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.Integer userId", "Integer userId: " + userId);
        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.Integer addrId", "Integer addrId: " + addrId);
        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.String clientId", "String clientId: " + clientId);
        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.Long dad2", "Long dad2: " + dad2);
        Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.Integer photoType", "Integer photoType: " + photoType);


        if (dtFrom != null && dtTo != null) {
            res = res.where().between("create_time", dtFrom, dtTo).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.dtFromdtTo", "res: " + res.size());
            }
        }

        if (userId != null) {
            res = res.where().equalTo("user_id", userId).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.userId", "res: " + res.size());
            }
        }

        if (addrId != null) {
            res = res.where().equalTo("addr_id", addrId).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.addrId", "res: " + res.size());
            }
        }

        if (clientId != null) {
            res = res.where().equalTo("client_id", clientId).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.clientId", "res: " + res.size());
            }
        }

        if (dad2 != null) {
            res = res.where().equalTo("code_dad2", dad2).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.dad2", "res: " + res.size());
            }
        }

        if (photoType != null) {
            res = res.where().equalTo("photo_type", photoType).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.photoType", "res: " + res.size());
            }
        }

        if (tovIds != null) {
            res = res.where().in("tovar_id", tovIds).findAll();
            if (res != null) {
                Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.tovar_id", "res: " + res.size());
            }
        }

        if (res != null) {
            Globals.writeToMLOG("INFO", "StackPhotoRealm.getPhoto.all", "res: " + res.size());
        }

        List<StackPhotoDB> result = new ArrayList<>();
        if (res != null) result = INSTANCE.copyFromRealm(ReportPhotos.ready(res));

        return result;
    }


    /**
     * 18.10.23.
     * Получаем список фото по отчёту которые выгрузились уже на сайт
     */
    public static List<StackPhotoDB> getUploadedStackPhotoByDAD2(Long codeDad2) {
        RealmResults<StackPhotoDB> res = INSTANCE.where(StackPhotoDB.class).findAll();

        if (codeDad2 != null) {
            res = res.where().equalTo("code_dad2", codeDad2).findAll();
        }

        res = res.where().greaterThan("get_on_server", 1).findAll();

        return INSTANCE.copyFromRealm(ReportPhotos.ready(res));
    }

    /**
     * 10.04.24
     * */
    public static List<StackPhotoDB> getPhotoByTypeAndTovar(Integer photoType, String tovarId) {
        RealmResults<StackPhotoDB> res = INSTANCE.where(StackPhotoDB.class)
                .equalTo("tovar_id", tovarId)
                .equalTo("photo_type", photoType)
                .findAll();

        if (res != null) {
            return INSTANCE.copyFromRealm(ReportPhotos.ready(res));
        } else {
            return null;
        }

    }

    public static List<StackPhotoDB> getShowcase(int showcase, long codeDad2, Integer photoType) {
        RealmResults<StackPhotoDB> res = INSTANCE.where(StackPhotoDB.class)
                .equalTo("showcase_id", String.valueOf(showcase))
                .equalTo("code_dad2", codeDad2)
                .equalTo("photo_type", photoType)
                .findAll();

        return INSTANCE.copyFromRealm(ReportPhotos.ready(res));
    }

    public static List<StackPhotoDB> getPlanogramm(int planogramm, long codeDad2, Integer photoType) {
        RealmResults<StackPhotoDB> res = INSTANCE.where(StackPhotoDB.class)
                .equalTo("planogram_id", String.valueOf(planogramm))
                .equalTo("code_dad2", codeDad2)
                .equalTo("photo_type", photoType)
                .findAll();

        return INSTANCE.copyFromRealm(ReportPhotos.ready(res));
    }
}
