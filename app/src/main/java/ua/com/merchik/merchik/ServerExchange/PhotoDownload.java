package ua.com.merchik.merchik.ServerExchange;


import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.realm.Realm;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import ua.com.merchik.merchik.Activities.CronchikViewModel;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.DownloadPictureService;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Utils.FileUtils;
import ua.com.merchik.merchik.Utils.TrustedTime;
import ua.com.merchik.merchik.ViewHolders.Clicks;
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB;
import ua.com.merchik.merchik.data.RealmModels.SynchronizationTimetableDB;
import ua.com.merchik.merchik.data.RealmModels.TovarDB;
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList;
import ua.com.merchik.merchik.data.RetrofitResponse.models.ModImagesView;
import ua.com.merchik.merchik.data.RetrofitResponse.models.ModImagesViewList;
import ua.com.merchik.merchik.data.RetrofitResponse.models.TovarImgResponse;
import ua.com.merchik.merchik.data.RetrofitResponse.photos.ImagesViewListImageList;
import ua.com.merchik.merchik.data.TestJsonUpload.PhotoFromSite.PhotoTableRequest;
import ua.com.merchik.merchik.data.TestJsonUpload.StandartData;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm;
import ua.com.merchik.merchik.retrofit.ExchangeRequestTiming;
import ua.com.merchik.merchik.retrofit.RetrofitBuilder;

/**
 * 23.02.2021
 * Загрузка фоток.
 * <p>
 * Класс создан с целью получения от сервера фотографий по разным фильтрам. И сохранением их
 * в БД StackPhotoDB.
 */

/**
 * MERCHIK_1
 * Тут іде основна робота із завантаження фізичних фотографій.
 * Якщо в додатку якась фотка фізично попадає в память телефону - то через якусь із функцій описаних нижче
 */
public class PhotoDownload {
//    public final Globals globals = new Globals();

    private final ExecutorService executorService;
    private final CronchikViewModel viewModel;
    private final AtomicInteger activeTasks = new AtomicInteger(0); // Счетчик активных задач

    public PhotoDownload() {
        this.executorService = Executors.newFixedThreadPool(8);
        this.viewModel = null;
    }

    public PhotoDownload(ExecutorService executor) {
        this.executorService = executor;
        this.viewModel = null;
    }

    public PhotoDownload(ExecutorService executor, CronchikViewModel viewModel) {
        this.executorService = executor;
        this.viewModel = viewModel;
    }

    /**
     * 09.09.2022
     * Загрузка фотографий по ID.
     */
    /**
     * MERCHIK_1
     * Походу тут ти її і качаєш
     */
    @SuppressWarnings("rawtypes")
    public void downloadPhotoByIds(String photoDir, String photoTypeDir, List<Integer> dataIds, Clicks.clickStatusMsg result) {

        // Ничего не делаю, если список ID-шников у нас пришел пустым
        if (dataIds == null || dataIds.size() == 0) {
            result.onFailure("Список ID-шников - пуст");
            return;
        }

        PhotoFileDownloads downloads = new PhotoFileDownloads();
        List<Integer> ids = new ArrayList<>(dataIds);
        Single.fromCallable(() -> createPhotoIdList(ids))
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .compose(ExchangeWork.track())
                .subscribe(missing -> {
                    if (downloads.current()) requestSamples(photoDir, photoTypeDir, missing, downloads, result);
                    else result.onFailure("Photo account changed");
                }, error -> result.onFailure(error.toString()));
    }

    private void requestSamples(String photoDir, String photoTypeDir, String idStringList,
                                PhotoFileDownloads downloads, Clicks.clickStatusMsg result) {
        // Если список ID меня не устраивает
        if (idStringList == null || idStringList.length() == 0) {
            result.onFailure("По какой-то причине не смогли сформировать список ID-шников");
            return;
        }

        // Формирую запрос
        StandartData data = new StandartData();
        data.mod = "images_view";
        data.act = "list_image";
        data.nolimit = "1";
//        data.image_type = "full";   // small (То шо тут было)
        data.image_type = "small";   // small (То шо тут было)

        /**MERCHIK_1
         * Зверни увагу, якого фіга?
         * */
        data.photo_type = "35";

        data.id_list = idStringList;

        // Формирование тела запроса
        Gson gson = new Gson();
        String json = gson.toJson(data);
        JsonObject convertedObject = new Gson().fromJson(json, JsonObject.class);

//        Globals.writeToMLOG("INFO", "downloadPhotoByIds", "convertedObject: " + convertedObject);
//        retrofit2.Call<JsonObject> callTest = RetrofitBuilder.getRetrofitInterface().TEST_JSON_UPLOAD(RetrofitBuilder.contentType, convertedObject);
//        callTest.enqueue(new Callback<JsonObject>() {
//            @Override
//            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
//                Log.e("!","reef");
//            }
//
//            @Override
//            public void onFailure(Call<JsonObject> call, Throwable t) {
//                Log.e("!","reef");
//
//            }
//        });


        retrofit2.Call<TovarImgResponse> call = RetrofitBuilder.getRetrofitInterface().GET_TOVAR_PHOTO_INFO_JSON(RetrofitBuilder.contentType, convertedObject);
        call.enqueue(new Callback<TovarImgResponse>() {
            @Override
            public void onResponse(Call<TovarImgResponse> call, Response<TovarImgResponse> response) {
//                Globals.writeToMLOG("INFO", "downloadPhotoByIds", "response: " + new Gson().toJson(response.body()));
                if (!downloads.current()) {
                    result.onFailure("Photo account changed");
                    return;
                }
                if (response.isSuccessful()) {
                    if (response.body() != null && response.body().getList() != null) {
                        if (response.body().getState()) {
                            List<TovarImgList> photos = response.body().getList();
                            result.onSuccess("Данные о фото (" + photos.size() + "шт) успешно получены. \nНачинаю загрузку фотографий.. \n\nЭТО МОЖЕТ ЗАНЯТЬ МНОГО ВРЕМЕНИ И ТРАФИКА!");
                            downloads.samples(photoDir, photoTypeDir, photos, result);
                        } else {
                            result.onFailure("Не получилось загрузить фото. Обратитесь к руководителю. Ошибка:\n\n(URL)state = false");
                        }
                    } else {
                        result.onFailure("Не получилось загрузить фото. Обратитесь к руководителю. Ошибка:\n\n(URL)Тело запроса вернулось пустым.");
                    }
                } else {
                    result.onFailure("Не получилось загрузить фото. Обратитесь к руководителю. Ошибка:\n\n(URL)Ошибка запроса: " + response.code());
                }
            }

            @Override
            public void onFailure(Call<TovarImgResponse> call, Throwable t) {
                Globals.writeToMLOG("INFO", "downloadPhotoByIds", "Throwable t: " + t);
                result.onFailure("Возникли проблемы с сетью. Проверьте интернет соединение, повторите попытку позже. Если проблема повторяется - обратитесь к Руководителю.\n\n(URL)Ошибка: " + t);
            }
        });
    }

    private String createPhotoIdList(List<Integer> dataIds) {
        Set<String> missing = new LinkedHashSet<>();
        for (Integer id : dataIds) if (id != null && id > 0) missing.add(id.toString());
        if (missing.isEmpty()) return "";
        try (Realm realm = Realm.getDefaultInstance()) {
            for (StackPhotoDB row : realm.where(StackPhotoDB.class)
                    .in("photoServerId", missing.toArray(new String[0])).findAll()) {
                if (FileUtils.fileExistsAndNotEmpty(row.getPhoto_num())) missing.remove(row.getPhotoServerId());
            }
        }
        return String.join(", ", missing);
    }

    public static void getPhotoURLFromServer(List<TovarDB> tovars, Clicks.clickStatusMsg result,
                                             Clicks.clickStatusMsgMode result2, Context context) {
        PhotoFileDownloads downloads = new PhotoFileDownloads();
        List<Integer> missing = StackPhotoRealm.findTovarIds(getTovarIds(tovars));
        Globals.writeToMLOG("INFO", "getPhotoURLFromServer", "products=" + tovars.size() + ", missing=" + missing.size());
        if (missing.isEmpty()) {
            result.onSuccess("Все фото товаров уже загружены.");
            return;
        }

        StandartData<Integer> data = new StandartData<>();
        data.mod = "images_view";
        data.act = "list_image";
        data.nolimit = "1";
        data.image_type = "small";
        data.photo_tovar_id = missing;
        JsonObject request = new Gson().toJsonTree(data).getAsJsonObject();
        long start = System.currentTimeMillis() / 1000;
        RetrofitBuilder.getRetrofitInterface().GET_TOVAR_PHOTO_INFO_JSON(RetrofitBuilder.contentType, request)
                .enqueue(new Callback<TovarImgResponse>() {
                    @Override
                    public void onResponse(Call<TovarImgResponse> call, Response<TovarImgResponse> response) {
                        if (!downloads.current()) return;
                        TovarImgResponse body = response.body();
                        if (!response.isSuccessful() || body == null) {
                            result.onFailure("Не получилось загрузить фото Товаров. Ошибка: " + response.code());
                            return;
                        }
                        if (!Boolean.TRUE.equals(body.getState())) {
                            result.onFailure("Не получилось загрузить фото Товаров. Обратитесь к руководителю. Ошибка:\n\n(URL)state = false");
                            return;
                        }
                        List<TovarImgList> rows = body.getList();
                        if (rows == null || rows.isEmpty()) {
                            result.onSuccess("Нет доступных фото товаров.");
                            return;
                        }
                        long elapsed = System.currentTimeMillis() / 1000 - start;
                        result.onSuccess("Данные о фото товаров(" + rows.size() + "шт) успешно получены. Это заняло "
                                + elapsed + " секунд! \\nНачинаю загрузку фотографий.. \\nЭТО МОЖЕТ ЗАНЯТЬ МНОГО ВРЕМЕНИ И ТРАФИКА!");
                        try {
                            DownloadPictureService.start(context, downloads, rows);
                        } catch (RuntimeException e) {
                            Globals.writeToMLOG("ERROR", "DownloadPictureService", "Exception e: " + e);
                            downloads.downloadProducts(rows, false, (saved, failed) -> {
                                if (result2 != null) {
                                    result2.onSuccess("Закінчив завантаження, завантажено: " + saved
                                            + " фото. Помилок: " + failed, Clicks.MassageMode.CLOSE);
                                }
                            }, result2);
                        }
                    }

                    @Override
                    public void onFailure(Call<TovarImgResponse> call, Throwable t) {
                        result.onFailure("Возникли проблемы с сетью. Проверьте интернет соединение, повторите попытку позже. Если проблема повторяется - обратитесь к Руководителю.\\n\\n(URL)Ошибка: " + t);
                    }
                });
    }

    private static List<Integer> getTovarIds(List<TovarDB> tovars) {
        ArrayList<Integer> result = new ArrayList<>();
        for (TovarDB tovar : tovars) {
            result.add(Integer.valueOf(tovar.getiD()));
        }
        return result;
    }

    /**
     * 23.02.2021
     * Получение списка фотографий(таблички) для дальнейшего скачивания.
     */
    public void getPhotoFromServer(PhotoTableRequest data) {
        PhotoMetadataExchange.download(data, true, null);
    }

//    private final Semaphore semaphore = new Semaphore(10); // Одновременно выполняются только 10 задач


    private void savePhotoToDB(List<ModImagesViewList> list) {
        try {
            Globals.writeToMLOG("INFO", getClass().getName() + "savePhotoToDB", "List<ModImagesViewList> list: " + list.size());

//            List<StackPhotoDB> stackList = new ArrayList<>();
//            if (viewModel != null) {
//                viewModel.loadingStart(); // Начало загрузки
//            }

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
            long thresholdTime = 0L;
            try {
                thresholdTime = Objects.requireNonNull(sdf.parse(Clock.today_7)).getTime() / 1000;
            } catch (ParseException e) {
                Globals.writeToMLOG("ERR", getClass().getName() + "/parseDate", "Exception: " + e);
                return;
            }


            List<StackPhotoDB> stackPhotoDBList = new ArrayList<>();

            for (ModImagesViewList item : list) {
                StackPhotoDB stackPhotoDB = new StackPhotoDB();

                try {
                    stackPhotoDB.setId(RealmManager.stackPhotoGetLastId() + 1);
                    stackPhotoDB.setObject_id(1);   // Добавлено что б эти фотки не пытались выгружаться обычным обменом

                    stackPhotoDB.code_dad2 = Long.parseLong(item.codeDad2);

                    stackPhotoDB.dt = item.getDt();
                    stackPhotoDB.setTime_event(Clock.getHumanTime3(item.getDt()));
                    stackPhotoDB.setCreate_time(item.getDt() * 1000);// реквизиты что б фотки не выгружались обратно на сервер
                    stackPhotoDB.setUpload_to_server(System.currentTimeMillis());// реквизиты что б фотки не выгружались обратно на сервер
                    stackPhotoDB.setGet_on_server(System.currentTimeMillis());// реквизиты что б фотки не выгружались обратно на сервер

                    stackPhotoDB.setPhotoServerId(item.getID());
                    stackPhotoDB.setPhotoServerURL(item.getPhotoUrl());

                    stackPhotoDB.setUser_id(Integer.valueOf(item.getMerchikId()));
                    stackPhotoDB.setAddr_id(Integer.valueOf(item.getAddrId()));
                    stackPhotoDB.setClient_id(item.getClientId());
                    stackPhotoDB.setPhoto_type(Integer.valueOf(item.getPhotoTp()));
                    stackPhotoDB.photo_hash = item.imgHash;
                    stackPhotoDB.tovar_id = item.getTovarId();

                    stackPhotoDB.showcase_id = item.showcase_id;
                    stackPhotoDB.setCode_iza(item.codeIZA);
                    stackPhotoDB.setDvi(Integer.valueOf(Objects.requireNonNullElse(item.getDvi(), "0")));
                    stackPhotoDB.setVpi(System.currentTimeMillis() / 1000);

                } catch (Exception e) {
                    Log.e("Exception", ">>> e: " + e.getMessage());
                }
                stackPhotoDBList.add(stackPhotoDB);

                if (StackPhotoRealm.stackPhotoDBGetPhotoByHASH(item.imgHash) == null) {
                    try {
                        activeTasks.incrementAndGet();
                        final long finalThresholdTime = thresholdTime;
                        executorService.submit(() -> {
                            if (item.getDt() > finalThresholdTime) {
                                downloadPhoto(item.getPhotoUrl(), new ExchangeInterface.ExchangePhoto() {
                                    @Override
                                    public void onSuccess(Bitmap bitmap) {
                                        try {
                                            StackPhotoDB stackPhotoDB = new StackPhotoDB();
                                            stackPhotoDB.setId(RealmManager.stackPhotoGetLastId() + 1);
                                            stackPhotoDB.setObject_id(1);   // Добавлено что б эти фотки не пытались выгружаться обычным обменом

                                            stackPhotoDB.code_dad2 = Long.parseLong(item.codeDad2);

                                            stackPhotoDB.dt = item.getDt();
                                            stackPhotoDB.setTime_event(Clock.getHumanTime3(item.getDt()));
                                            stackPhotoDB.setCreate_time(item.getDt() * 1000);// реквизиты что б фотки не выгружались обратно на сервер
                                            stackPhotoDB.setUpload_to_server(System.currentTimeMillis());// реквизиты что б фотки не выгружались обратно на сервер
                                            stackPhotoDB.setGet_on_server(System.currentTimeMillis());// реквизиты что б фотки не выгружались обратно на сервер

                                            stackPhotoDB.setPhotoServerId(item.getID());
                                            stackPhotoDB.setPhotoServerURL(item.getPhotoUrl());

                                            stackPhotoDB.setUser_id(Integer.valueOf(item.getMerchikId()));
                                            stackPhotoDB.setAddr_id(Integer.valueOf(item.getAddrId()));
                                            stackPhotoDB.setClient_id(item.getClientId());
                                            stackPhotoDB.setPhoto_type(Integer.valueOf(item.getPhotoTp()));
                                            stackPhotoDB.photo_hash = item.imgHash;
                                            stackPhotoDB.tovar_id = item.getTovarId();

                                            stackPhotoDB.showcase_id = item.showcase_id;
                                            stackPhotoDB.setCode_iza(item.codeIZA);
                                            stackPhotoDB.setDvi(Integer.valueOf(item.getDvi()));
                                            stackPhotoDB.setVpi(System.currentTimeMillis() / 1000);

                                            String photoPath = Globals.savePhotoToPhoneMemory("/Manager", item.getID(), bitmap);

                                            if (photoPath != null) {
                                                stackPhotoDB.setPhoto_num(photoPath);
                                                RealmManager.stackPhotoSavePhoto(stackPhotoDB);
                                            } else {
                                                Log.e("SAVE", "Ошибка при сохранении фото");
                                            }
                                        } catch (Exception e) {
                                            Globals.writeToMLOG("ERR", getClass().getName() + "/onSuccess", "Exception: " + e);
                                            checkFinish(); // Проверяем, закончились ли все задачи
                                        } finally {
                                            if (bitmap != null) {
                                                bitmap.recycle(); // Освобождаем память
                                            }
                                            checkFinish(); // Проверяем, закончились ли все задачи
                                        }
                                    }

                                    @Override
                                    public void onFailure(String error) {
                                        Globals.writeToMLOG("ERR", getClass().getName() + "savePhotoToDB/onFailure", "String error: " + error);
                                        checkFinish(); // Проверяем, закончились ли все задачи
                                    }
                                });
                            }
//                            else {
//                                // Сохраняем в БД без фото
//                                try (Realm realm = Realm.getDefaultInstance()) { // Открываем Realm в потоке
////                                    semaphore.acquire();
//                                    long lastId = RealmManager.stackPhotoGetLastId(realm);
//                                    realm.executeTransaction(r -> {
//                                        StackPhotoDB stackPhotoDB = r.createObject(StackPhotoDB.class, lastId + 1);
//                                        stackPhotoDB.setObject_id(1);
//                                        stackPhotoDB.code_dad2 = Long.parseLong(item.codeDad2);
//                                        stackPhotoDB.dt = item.getDt();
//                                        stackPhotoDB.setTime_event(Clock.getHumanTime3(item.getDt()));
//                                        stackPhotoDB.setCreate_time(item.getDt() * 1000);
//                                        stackPhotoDB.setUpload_to_server(System.currentTimeMillis());
//                                        stackPhotoDB.setGet_on_server(System.currentTimeMillis());
//                                        stackPhotoDB.setPhotoServerId(item.getID());
//                                        stackPhotoDB.setPhotoServerURL(item.getPhotoUrl());
//                                        stackPhotoDB.setUser_id(Integer.parseInt(item.getMerchikId()));
//                                        stackPhotoDB.setAddr_id(Integer.parseInt(item.getAddrId()));
//                                        stackPhotoDB.setClient_id(item.getClientId());
//                                        stackPhotoDB.setPhoto_type(Integer.parseInt(item.getPhotoTp()));
//                                        stackPhotoDB.photo_hash = item.imgHash;
//                                        stackPhotoDB.tovar_id = item.getTovarId();
//                                        stackPhotoDB.showcase_id = item.showcase_id;
//                                        stackPhotoDB.setCode_iza(item.codeIZA);
//                                        stackPhotoDB.setDvi(Integer.parseInt(item.getDvi()));
//                                    });
//
////                                    saveToRealm(stackPhotoDB);
////                                    RealmManager.stackPhotoSavePhoto(stackPhotoDB);
//                                } catch (Exception e) {
//                                    Globals.writeToMLOG("ERR", getClass().getName() + "/saveWithoutPhoto", "Exception: " + e);
//                                } finally {
////                                    semaphore.release(); // Освобождаем место
//                                    checkFinish();
//                                }
//                            }
                        });


                    } catch (Exception e) {
                        Globals.writeToMLOG("ERR", getClass().getName() + "savePhotoToDB", "Create new data Exception e: " + e);
                        checkFinish(); // Проверяем, закончились ли все задачи
                    }
                }
            }
            RealmManager.stackPhotoSavePhoto(stackPhotoDBList);


            // Сохранение Впемени последнего изменения таблички
            SynchronizationTimetableDB sync = RealmManager.getSynchronizationTimetableRowByTable("stack_photo");

            if (sync != null && !stackPhotoDBList.isEmpty()) {
                sync.setVpi_app(TrustedTime.syncWatermarkSec(sync.getVpi_app(), 120));
                RealmManager.setToSynchronizationTimetableDB(sync);
            }
        } catch (Exception e) {
            Globals.writeToMLOG("ERR", getClass().getName() + "savePhotoToDB", "Exception e: " + e);
            checkFinish(); // Проверяем, закончились ли все задачи
        }
        checkFinish(); // Проверяем, закончились ли все задачи
    }

    private void checkFinish() {
//        if (activeTasks.decrementAndGet() == 0) {
//            if (viewModel != null)
//                viewModel.loadingFinish(); // Вызываем, когда все фото загружены
//        }
    }

    public interface downloadPhotoInterface {
        void onSuccess(StackPhotoDB data);

        void onFailure(String s);
    }

    public void downloadPhoto(boolean size, StackPhotoDB data, downloadPhotoInterface callback) {
        new PhotoFileDownloads().download(size, data, null, callback);
    }

    // TODO )
    //... посмотрел я на код который писал ранее.. это конечно жесть. Сейчас попробую написать
    // более гибкий, но не менее жёсткий код )). Этот раздел в любом случае надо будет
    // пересматривать и редактировать

    /**
     * 17.03.2021
     * Получение списка фотографий с сайта.
     * <p>
     * Вернувший в этот раздел в очередной раз я понял что он требует больших изменений и
     * нормального описания что тут происходит + нужно настраивать как и куда я хочу
     * сохранять фотографии.
     * <p>
     * Данная функция будет заниматься тем что в зависимости от переданных в неё данных - она будет
     * загружать с сайта информацию о фотках(и сохранять их в БД) для дальнейшей работы с ними.
     *
     * @param data - JSON запрос на сайт для получения списка фоток.
     */
    public void getPhotoInfoAndSaveItToDB(PhotoTableRequest data,
                                         Clicks.clickObjectAndStatus<StackPhotoDB> callback) {
        PhotoMetadataExchange.download(data, false, new Clicks.clickObjectAndStatus<PhotoMetadataExchange.Result>() {
            @Override public void onSuccess(PhotoMetadataExchange.Result result) {
                if (result.photos.isEmpty()) callback.onFailure("Дані фотографії відсутні.");
                else callback.onSuccess(result.photos.get(0));
            }
            @Override public void onFailure(String error) { callback.onFailure(error); }
        });
    }

    public void getPhotoInfoAndSaveItToDB(PhotoTableRequest data) {
        PhotoMetadataExchange.download(data, true, null);
    }

    public void savePhotoInfoToDB(List<ModImagesViewList> rows,
                                  Clicks.clickObjectAndStatus<StackPhotoDB> callback) {
        try {
            List<StackPhotoDB> saved = PhotoMetadataExchange.save(RealmManager.INSTANCE, rows,
                    System.currentTimeMillis() / 1000, () -> { });
            if (saved.isEmpty()) callback.onFailure("Дані фотографії відсутні.");
            else callback.onSuccess(saved.get(0));
        } catch (Exception error) {
            callback.onFailure(error.toString());
        }
    }

    public void savePhotoInfoToDB(List<ModImagesViewList> rows) {
        PhotoMetadataExchange.save(RealmManager.INSTANCE, rows, System.currentTimeMillis() / 1000, () -> { });
    }




    /**
     * 17.03.2021
     * Физическая загрузка конкретной фотографии.
     * <p>
     * Загрузка со стороны сайта в приложение полноценной фотографии по данным из `StackPhotoDB`.
     * Из стэка фото берём URL путь хранения фотки на сайте(для её получения)
     *
     * @param photoSize              - Размер загружаемой фотографии. True(большая фотка) False(маленькая).
     * @param dbRow                  - Строка с таблици `StackPhotoDB`. Информация о фотке которую будем загружать.
     * @param folderName             - Папка в которую будем осуществлять загрузку фотки. (/FolderName).
     * @param downloadPhotoInterface - Обработка успешной/провальной загрузки фотографии.
     */
    public void downloadPhoto(boolean photoSize, StackPhotoDB dbRow, String folderName,
                              downloadPhotoInterface downloadPhotoInterface) {
        new PhotoFileDownloads().download(photoSize, dbRow, folderName, downloadPhotoInterface);
    }

    /**
     * 27.07.2021
     * Скачивание фото по ссылке.
     * <p>
     * Отправляю на сервер ссылку, в ответ фотографию, возвращаю дальше в приложение фото
     * 30.01.2025
     * Добавил executorService который ограничивает кол-во одновременных запросов до 8 штук
     */

    public void downloadPhoto(String photoUrl, ExchangeInterface.ExchangePhoto exchange) {
//        executorService.submit(new Runnable() {
//            @Override
//            public void run() {
        try {
            String url = PhotoUrlUtils.prepareDownloadUrl(
                    photoUrl,
                    true,
                    "PhotoDownload/downloadPhoto/url",
                    null
            );
            if (url == null) {
                exchange.onFailure("Ссылка на фото отсутствует");
                return;
            }
            retrofit2.Call<ResponseBody> call = RetrofitBuilder.getRetrofitInterfaceForImage().DOWNLOAD_PHOTO_BY_URL(url);
            call.enqueue(new Callback<ResponseBody>() {
                @Override
                public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                    try {
                        if (response.isSuccessful()) {
                            if (response.body() != null) {
                                Globals.writeToMLOG("INFO", "downloadPhoto.onResponse", "response.body() not null ");
                                InputStream data = response.body().byteStream(); // <--- TODO BUG    java.lang.NullPointerException: Attempt to invoke virtual method 'java.io.InputStream okhttp3.ResponseBody.byteStream()' on a null object reference at ua.com.merchik.merchik.ServerExchange.PhotoDownload$8.onResponse(PhotoDownload.java:574)

                                if (data.toString().length() > 0) {
                                    Bitmap bmp = BitmapFactory.decodeStream(data);
                                    if (bmp != null) {
                                        ExchangeRequestTiming.handle(response, () -> exchange.onSuccess(bmp));
                                    } else {
                                        exchange.onFailure("Фото нет");
                                    }
                                } else {
                                    exchange.onFailure("Фото нет");
                                }
                                data.close();
                            } else {
                                exchange.onFailure("response.body() == 0");
                            }
                        } else {
                            exchange.onFailure("Код: " + response.code());
                        }
                    } catch (Exception e) {
                        Globals.writeToMLOG("ERROR", "downloadPhoto.onResponse", "Exception e: " + e);
                    }
                }

                @Override
                public void onFailure(Call<ResponseBody> call, Throwable t) {
                    exchange.onFailure("Ошибка: " + t);
                }
            });
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "downloadPhoto", "Exception e: " + e);
        }
//            }
//        });
    }

    public void savePhotoToDB2(List<ImagesViewListImageList> data) {
        // Metadata is already committed by PhotoMetadataExchange, independently of file download.
        new PhotoFileDownloads().planograms(data);
    }
}
