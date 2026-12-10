package ua.com.merchik.merchik.dialogs

import kotlinx.coroutines.*
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ServerExchange.PhotoDownload
import ua.com.merchik.merchik.ViewHolders.Clicks
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammSDB
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.TestJsonUpload.PhotoFromSite.PhotoTableRequest
import ua.com.merchik.merchik.database.realm.RealmManager
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal enum class CatalogPhotoSource(private val photoType: String?) {
    DEFAULT(null),
    SAMPLE("35");

    fun metadataRequest(id: String) = PhotoTableRequest().apply {
        mod = "images_view"
        act = "list_image"
        nolimit = "1"
        id_list = id
        photo_type = photoType
    }
}

internal object CatalogPhotoLoader {
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private val transfers = PhotoTransferGate()
    private data class Key(val user: Int, val id: String, val source: CatalogPhotoSource)
    private val pending = mutableMapOf<Key, Deferred<StackPhotoDB>>()

    fun id(row: Any?, reportPhotos: Boolean = false): String? = when (row) {
        is SamplePhotoSDB -> row.photoId?.takeIf { it > 0 }?.toString()
        is PlanogrammSDB -> row.photoId?.takeIf { it > 0 }?.toString()
        is StackPhotoDB -> row.photoServerId?.trim()?.takeIf {
            (reportPhotos || (row.id < 0 && row.showcaseId > 0)) && (it.toLongOrNull() ?: 0L) > 0
        }
        else -> null
    }

    fun usable(path: String?): Boolean = !path.isNullOrEmpty() &&
        File(path).let { it.isFile && it.length() > 0 }

    fun canDisplay(photo: StackPhotoDB?, full: Boolean): Boolean = photo != null &&
        usable(photo.photo_num) && (!full || photo.photo_size.equals("Full", ignoreCase = true) ||
            (photo.photo_size == null && photo.photoServerURL.isNullOrBlank()))

    suspend fun metadata(
        id: String,
        source: CatalogPhotoSource = CatalogPhotoSource.DEFAULT
    ): StackPhotoDB = withContext(Dispatchers.Main.immediate) {
        require((id.toLongOrNull() ?: 0) > 0)
        val user = Globals.getCurrentUserId()
        RealmManager.getPhotoById(null, id)?.takeIf { it.id > 0 && !it.photoServerURL.isNullOrBlank() }
            ?: shared(Key(user, id, source)) {
                val request = source.metadataRequest(id)
                awaitPhoto { callback -> PhotoDownload().getPhotoInfoAndSaveItToDB(request, callback) }
            }.also { check(user == Globals.getCurrentUserId() && it.id > 0 && it.photoServerId == id) }
    }

    @JvmOverloads
    fun original(
        id: String,
        source: CatalogPhotoSource = CatalogPhotoSource.DEFAULT,
        callback: Clicks.clickObjectAndStatus<StackPhotoDB>
    ): Job = scope.launch {
        try {
            callback.onSuccess(load(id, true, source))
        } catch (e: Exception) {
            if (isActive) callback.onFailure(e.message ?: "Photo unavailable")
        }
    }

    suspend fun load(
        id: String,
        full: Boolean,
        source: CatalogPhotoSource
    ): StackPhotoDB = withContext(Dispatchers.Main.immediate) {
        require((id.toLongOrNull() ?: 0) > 0)
        val user = Globals.getCurrentUserId()
        val demand = currentCoroutineContext()
        RealmManager.getPhotoById(null, id)?.takeIf { canDisplay(it, full) }?.let { return@withContext it }
        transfers.run(full) {
            check(user == Globals.getCurrentUserId())
            val cached = RealmManager.getPhotoById(null, id)
            if (cached != null && canDisplay(cached, full)) return@run cached
            val row = metadata(id, source)
            demand.ensureActive()
            check(user == Globals.getCurrentUserId() && row.id > 0 && row.photoServerId == id)
            awaitPhoto { callback ->
                PhotoDownload().downloadPhoto(full, row, "/CatalogPhoto", Dispatchers.IO.asExecutor(), object : PhotoDownload.downloadPhotoInterface {
                    override fun onSuccess(data: StackPhotoDB) = callback.onSuccess(data)
                    override fun onFailure(error: String) = callback.onFailure(error)
                })
            }.also { check(user == Globals.getCurrentUserId() && usable(it.photo_num)) }
        }
    }

    // A recycled card stops waiting, but other cards or a newly opened dialog can join the request.
    private suspend fun shared(key: Key, block: suspend () -> StackPhotoDB): StackPhotoDB {
        val job = pending[key] ?: scope.async(start = CoroutineStart.LAZY) {
            try { withTimeout(45_000) { block() } } finally { pending.remove(key) }
        }.also { pending[key] = it; it.start() }
        return job.await()
    }

    private suspend fun awaitPhoto(start: (Clicks.clickObjectAndStatus<StackPhotoDB>) -> Unit): StackPhotoDB =
        suspendCancellableCoroutine { continuation ->
            start(object : Clicks.clickObjectAndStatus<StackPhotoDB> {
                override fun onSuccess(data: StackPhotoDB) {
                    if (continuation.isActive) continuation.resume(data)
                }
                override fun onFailure(error: String) {
                    if (continuation.isActive) continuation.resumeWithException(IllegalStateException(error))
                }
            })
        }
}
