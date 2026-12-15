package ua.com.merchik.merchik.ServerExchange.workmager

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.gson.Gson
import com.google.gson.JsonObject
import io.realm.Realm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ServerExchange.PhotoUrlUtils
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList
import ua.com.merchik.merchik.data.TestJsonUpload.StandartData
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm
import ua.com.merchik.merchik.database.realm.tables.TovarRealm
import ua.com.merchik.merchik.database.room.RoomManager.SQL_DB
import ua.com.merchik.merchik.retrofit.ExchangeRequestTiming
import ua.com.merchik.merchik.retrofit.RetrofitBuilder
import java.io.IOException
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.abs

class DownloadImagesWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {

            // 1. Дозагрузка отсутствующих фотографий
            val thumbnailsToDownload = getMissingThumbnails()
            setProgress(workDataOf("status" to "start"))
            Log.d(
                "DownloadImagesWorker",
                "Starting thumbnail download: ${thumbnailsToDownload.size} items"
            )

            var successfulThumbnails = 0
            thumbnailsToDownload.forEach { stackPhoto ->
                if (downloadAndUpdateThumbnail(stackPhoto)) successfulThumbnails++
            }

            // 2.Получаем список изображений для загрузки
            val photoList = getPhotoListToDownload()
            Log.d("DownloadImagesWorker", "Starting download of ${photoList.size} photos")

            // Загружаем изображения
            var successfulDownloads = 0
            photoList.forEach { photo ->
                if (downloadPhoto(photo)) successfulDownloads++
            }

            setProgress(workDataOf("status" to "end"))
            delay(1000)
            if (successfulDownloads == photoList.size && successfulThumbnails == thumbnailsToDownload.size) {
                Result.success()
            } else if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("DownloadImagesWorker", "Error in doWork", e)
            Result.failure() // Ошибка
        } finally {
            delay(1000)
            setProgress(workDataOf("status" to "end"))
//            setProgress(workDataOf("status" to WorkInfo.State.SUCCEEDED))
        }
    }


    private suspend fun getPhotoListToDownload(): List<TovarImgList> {
        // 1. Получаем ID товаров пачками
        val tovarIdsList = TovarRealm.getTovarIdsInBatches()

        // 2. Находим ID товаров, которых нет в StackPhotoDB
        val tovarsPhotoToDownload = StackPhotoRealm.findTovarIds(tovarIdsList)

        if (tovarsPhotoToDownload.isEmpty())
            return emptyList()
        // 3. Формируем запрос и получаем список фотографий
        return getTovarPhotoInfoFromServer(tovarsPhotoToDownload)
    }

    // Новый метод для получения списка всех отсутствующих фотографий за 7 дней
    private suspend fun getMissingThumbnails(): List<StackPhotoDB> {
        return withContext(Dispatchers.IO) {
            val realm = Realm.getDefaultInstance()
            val sevenDaysAgo = System.currentTimeMillis() / 1000 - 7 * 24 * 60 * 60
            try {

                // 1. Получаем данные Realm
                val realmPhotos = realm.copyFromRealm(
                    realm.where(StackPhotoDB::class.java)
                        .isNotNull("photoServerURL")
                        .isNull("photo_num")
                        .greaterThanOrEqualTo("dt", sevenDaysAgo)
                        .findAll()
                )

                // 2. Получаем хеши из Room в отдельной транзакции
                val hashes = withContext(Dispatchers.IO) {
                    SQL_DB.achievementsDao().getAll()
                        .flatMap { listOfNotNull(it.img_before_hash, it.img_after_hash) }
                        .toSet()
                }

                // 3. Получаем Realm-фото по хешам в основном потоке Realm
                val achievementPhotos = realm.use { r ->
                    r.where(StackPhotoDB::class.java)
                        .`in`("photo_hash", hashes.toTypedArray())
                        .findAll()
                        .let { r.copyFromRealm(it) }
                }

                // 4. Объединяем и удаляем дубликаты
                (realmPhotos + achievementPhotos)
                    .distinctBy { it.getPhotoServerId() } // или другой уникальный идентификатор
                    .sortedByDescending { it.dt }

            } catch (e: Exception) {
                Log.e("DownloadImagesWorker", "Error getting thumbnails", e)
                emptyList()
            } finally {
                realm.close()
            }
        }
    }


    private val maxParallel = if (Runtime.getRuntime().availableProcessors() < 4) 1 else 2
    private val downloadSemaphore = Semaphore(maxParallel)

    private suspend fun downloadPhoto(photo: TovarImgList): Boolean {
        return withContext(Dispatchers.IO) {
            downloadSemaphore.acquire() // Ограничиваем количество одновременных запросов
            try {
                val url = PhotoUrlUtils.prepareDownloadUrl(
                    photo.photoUrl,
                    false,
                    "DownloadImagesWorker/downloadPhoto",
                    photo.id
                ) ?: return@withContext false

                // Загружаем изображение по URL
                val response: Response<ResponseBody> = RetrofitBuilder.getRetrofitInterfaceForImage()
                    .DOWNLOAD_PHOTO_BY_URL_WORKER(url)
                    .execute()

                if (response.isSuccessful && response.body() != null) {
                    // Сохраняем фото и информацию в базу данных
                    savePhotoToDatabase(photo, response)
                } else {
                    // Логируем ошибку, но продолжаем загрузку следующих изображений
                    Log.e("DownloadImagesWorker", "Failed to download photo: ${photo.photoUrl}")
                    false
                }
            } catch (e: IOException) {
                // Логируем ошибку сети, но продолжаем загрузку следующих изображений
                Log.e(
                    "DownloadImagesWorker",
                    "Network error while downloading photo: ${photo.photoUrl}",
                    e
                )
                false
            } finally {
                downloadSemaphore.release() // Освобождаем семафор
            }
        }
    }

    private suspend fun savePhotoToDatabase(photo: TovarImgList, response: Response<ResponseBody>): Boolean {
        return withContext(Dispatchers.IO) {
            val realm = Realm.getDefaultInstance()
            try {
                // Декодируем Bitmap из ResponseBody
                val bitmap = response.body()!!.use { BitmapFactory.decodeStream(it.byteStream()) }
                    ?: return@withContext false

                try {
                    val path = Globals.saveImage1(bitmap, "TOVAR_${photo.tovarId}_SID${photo.id}")
                    require(!path.isNullOrBlank() && java.io.File(path).length() > 0) {
                        "Image file was not saved"
                    }

                    persistDownloadedPhoto(response, "Realm_product_photo", realm) { bgRealm ->
                        val newId = generateLocalIntId()
                        val stackPhotoDB = StackPhotoDB().apply {
                            id = newId
                            photoServerId = photo.id
                            object_id = photo.tovarId.trim().toBigDecimal().intValueExact()
                            addr_id = photo.addrId.trim().toBigDecimal().intValueExact()
                            approve = photo.approve.trim().toBigDecimal().intValueExact()
                            dvi = photo.dvi?.trim()?.toBigDecimal()?.intValueExact() ?: 0
                            code_iza = photo.codeIZA
                            vpi = 0
                            create_time = Math.multiplyExact(photo.dt.trim().toBigDecimal().longValueExact(), 1000L)
                            upload_to_server = 0
                            get_on_server = 0
                            photo_num = path
                            photo_hash = photo.hash
                            photo_type = photo.photoTp.trim().toBigDecimal().intValueExact()
                            comment = "small"
                            upload_time = 0
                            upload_status = 0
                            status = false
                        }

                        bgRealm.copyToRealmOrUpdate(stackPhotoDB)
                        Log.d("DownloadImagesWorker", "Photo saved: ID=$newId, Path=$path")
                    }
                    true
                } finally {
                    bitmap.recycle()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DownloadImagesWorker", "Error decoding or saving photo", e)
                false
            } finally {
                realm.close() // Закрываем Realm
            }

        }
    }

    private suspend fun getTovarPhotoInfoFromServer(tovarIds: List<Int>): List<TovarImgList> {
        return withContext(Dispatchers.IO) {
            try {
                // Формируем запрос
                val data = StandartData<Any?>().apply {
                    mod = "images_view"
                    act = "list_image"
                    nolimit = "1"
                    image_type = "small"
                    photo_tovar_id = tovarIds
                }

                // Формирование тела запроса
                val gson = Gson()
                val json = gson.toJson(data)
                val convertedObject = Gson().fromJson(json, JsonObject::class.java)

                // Выполняем запрос
                val response = RetrofitBuilder.getRetrofitInterface()
                    .GET_TOVAR_PHOTO_INFO_JSON(RetrofitBuilder.contentType, convertedObject)
                    .execute()

                if (response.isSuccessful && response.body() != null) {
                    // Возвращаем список фотографий
                    response.body()!!.list ?: emptyList()
                } else {
                    // Логируем ошибку и возвращаем пустой список
                    Log.e("API_ERROR", "Response not successful: ${response.message()}")
                    emptyList()
                }
            } catch (e: IOException) {
                // Логируем ошибку сети и возвращаем пустой список
                Log.e("API_ERROR", "Network error: ${e.message}")
                emptyList()
            }
        }
    }

    // Метод для загрузки и обновления thumbnail'ов
    private suspend fun downloadAndUpdateThumbnail(stackPhoto: StackPhotoDB): Boolean {
        return withContext(Dispatchers.IO) {
            downloadSemaphore.acquire()
            try {
                val originalUrl = PhotoUrlUtils.prepareDownloadUrl(
                    stackPhoto.photoServerURL,
                    true,
                    "DownloadImagesWorker/downloadAndUpdateThumbnail",
                    stackPhoto.photoServerId
                ) ?: return@withContext false

                val response = RetrofitBuilder.getRetrofitInterfaceForImage()
                    .DOWNLOAD_PHOTO_BY_URL(originalUrl)
                    .execute()

                if (response.isSuccessful && response.body() != null) {
                    saveThumbnailToDatabase(stackPhoto, response)
                } else {
                    false
                }
            } catch (e: IOException) {
                Log.e("DownloadImagesWorker", "Network error for thumbnail", e)
                false
            } finally {
                downloadSemaphore.release()
            }
        }
    }

    // Сохранение thumbnail'а
    private suspend fun saveThumbnailToDatabase(
        stackPhoto: StackPhotoDB,
        response: Response<ResponseBody>
    ): Boolean {
        return withContext(Dispatchers.IO) {
            val realm = Realm.getDefaultInstance()
            try {
                val path = response.body()!!.use {
                    Globals.savePhotoToPhoneMemoryStream(
                        "/Manager",
                        stackPhoto.photoServerId.toString(),
                        it.byteStream()
                    )
                }
                require(!path.isNullOrBlank() && java.io.File(path).length() > 0) {
                    "Thumbnail file was not saved"
                }

                persistDownloadedPhoto(response, "Realm_thumbnail", realm) { r ->
                    val current = r.where(StackPhotoDB::class.java)
                        .equalTo("id", stackPhoto.id)
                        .findFirst() ?: error("Thumbnail row no longer exists: ${stackPhoto.id}")
                    current.photo_num = path
                }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DownloadImagesWorker", "Error saving thumbnail", e)
                false
            } finally {
                realm.close()
            }
        }
    }


    private fun persistDownloadedPhoto(
        response: Response<ResponseBody>, target: String, realm: Realm, transaction: Realm.Transaction
    ) {
        ExchangeRequestTiming.save(response, target) { realm.executeTransaction(transaction) }
    }

    private fun generateLocalIntId(): Int {
        val sec = (System.currentTimeMillis() / 1000L).toInt()      // ~ 1_700_000_000
        val rnd = ThreadLocalRandom.current().nextInt(0, 1000)      // 0..999
        val mixed = sec * 1000 + rnd                                // ~ 1_700_000_000_000 не влезет в Int!
        // Поэтому НЕ умножаем sec на 1000 в Int. Делаем иначе:
        val mixed2 = sec xor (rnd shl 20) xor ThreadLocalRandom.current().nextInt()
        // отрицательный диапазон, чтобы не пересекаться с обычными позитивными id
        return -abs(mixed2)
    }
}
