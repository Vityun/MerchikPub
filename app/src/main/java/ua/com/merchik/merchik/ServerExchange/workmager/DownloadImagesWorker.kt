package ua.com.merchik.merchik.ServerExchange.workmager

import android.content.Context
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
import kotlinx.coroutines.withContext
import ua.com.merchik.merchik.ServerExchange.PhotoFileDownloads
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList
import ua.com.merchik.merchik.data.TestJsonUpload.StandartData
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm
import ua.com.merchik.merchik.database.realm.tables.TovarRealm
import ua.com.merchik.merchik.database.room.RoomManager.SQL_DB
import ua.com.merchik.merchik.retrofit.RetrofitBuilder
import java.io.IOException

class DownloadImagesWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {

            // 1. Дозагрузка отсутствующих фотографий
            val downloads = PhotoFileDownloads()
            val thumbnailsToDownload = getMissingThumbnails()
            setProgress(workDataOf("status" to "start"))
            Log.d(
                "DownloadImagesWorker",
                "Starting thumbnail download: ${thumbnailsToDownload.size} items"
            )

            var successfulThumbnails = 0
            thumbnailsToDownload.forEach { stackPhoto ->
                if (!downloads.current()) return Result.failure()
                try {
                    downloads.report(stackPhoto)
                    successfulThumbnails++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("DownloadImagesWorker", "Photo ${stackPhoto.photoServerId} unavailable", e)
                }
            }

            // 2.Получаем список изображений для загрузки
            if (!downloads.current()) return Result.failure()
            val photoList = getPhotoListToDownload()
            Log.d("DownloadImagesWorker", "Starting download of ${photoList.size} photos")

            val products = downloads.products(photoList)
            if (!downloads.current()) return Result.failure()

            setProgress(workDataOf("status" to "end"))
            delay(1000)
            if (products.failed == 0 && successfulThumbnails == thumbnailsToDownload.size) {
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
            val sevenDaysAgo = System.currentTimeMillis() / 1000 - 7 * 24 * 60 * 60
            val hashes = SQL_DB.achievementsDao().getAll()
                .flatMap { listOfNotNull(it.img_before_hash, it.img_after_hash) }
                .toSet()
            Realm.getDefaultInstance().use { realm ->
                val recent = realm.where(StackPhotoDB::class.java)
                    .isNotNull("photoServerURL")
                    .isNull("photo_num")
                    .greaterThanOrEqualTo("dt", sevenDaysAgo)
                    .findAll()
                val achievements = if (hashes.isEmpty()) emptyList() else
                    realm.where(StackPhotoDB::class.java)
                        .`in`("photo_hash", hashes.toTypedArray())
                        .findAll()
                (recent + achievements)
                    .filter { (it.photoServerId?.toLongOrNull() ?: 0) > 0 && !it.photoServerURL.isNullOrBlank() }
                    .distinctBy { it.photoServerId }
                    .map { realm.copyFromRealm(it) }
                    .sortedByDescending { it.dt }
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

}
