package ua.com.merchik.merchik.ServerExchange

import io.realm.Realm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.Utils.FileUtils
import ua.com.merchik.merchik.ViewHolders.Clicks
import ua.com.merchik.merchik.data.Database.Room.ShowcaseSDB
import ua.com.merchik.merchik.data.Database.Room.UsersSDB
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList
import ua.com.merchik.merchik.data.RetrofitResponse.photos.ImagesViewListImageList
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.PhotoTransferGate
import ua.com.merchik.merchik.retrofit.ExchangeRequestTiming
import ua.com.merchik.merchik.retrofit.RetrofitBuilder

/** One account snapshot per batch, one transfer slot across exchange, workers and visible cards. */
internal class PhotoFileDownloads {
    companion object {
        private val gate = PhotoTransferGate()
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    private val user = Globals.getCurrentUserId()
    private val session = Globals.getCurrentSessionId()
    private val database = RoomManager.SQL_DB

    fun current() = user > 0 && user == Globals.getCurrentUserId() &&
        session == Globals.getCurrentSessionId() && database === RoomManager.SQL_DB

    private fun requireCurrent() = check(current()) { "Photo account changed" }

    private enum class Source(val target: String) {
        PLANOGRAM("Realm_planogram_file"),
        SHOWCASE("Realm_showcase_file"),
        SAMPLE("Realm_downloaded_photo"),
        REPORT("Realm_thumbnail"),
        PRODUCT("Realm_product_photo"),
        EMPLOYEE("Realm_employee_photo"),
        VISIBLE("Realm_visible_photo")
    }

    private class Request(
        val id: String,
        val url: String?,
        val folder: String,
        val name: String,
        val source: Source,
        val full: Boolean = true,
        val localId: Int? = null,
        val hash: String? = null,
        val product: ProductPhoto? = null,
        val authenticated: Boolean = source == Source.VISIBLE,
        val initialize: ((StackPhotoDB) -> Unit)? = null
    )

    fun planograms(rows: List<ImagesViewListImageList>) {
        batch(rows) { item ->
            val id = item.id?.takeIf { it > 0 }?.toString() ?: return@batch null
            Request(id, item.photoUrl, "/Planogram", id, Source.PLANOGRAM)
        }
    }

    fun showcases(rows: List<ShowcaseSDB>) {
        batch(rows) { item ->
            val id = item.photoId?.takeIf { it > 0 }?.toString() ?: return@batch null
            Request(id, item.photoBig, "/Showcase", id, Source.SHOWCASE) { photo ->
                val now = System.currentTimeMillis() / 1000
                photo.dt = now
                photo.client_id = item.clientId
                photo.addr_id = item.addrId?.toIntOrNull()
                photo.photo_type = 0
                photo.create_time = now * 1000
                photo.upload_to_server = now
                photo.get_on_server = now
                photo.img_src_id = id
                photo.showcase_id = item.id.toString()
                photo.planogram_id = item.planogramId?.toString().orEmpty()
                photo.planogram_img_id = item.photoPlanogramId.toString()
                photo.vpi = now
            }
        }
    }

    fun samples(folder: String, prefix: String, rows: List<TovarImgList>, callback: Clicks.clickStatusMsg) {
        batch(rows, callback) { item ->
            val id = item.getID() ?: return@batch null
            Request(id, item.photoUrl, folder, prefix + id, Source.SAMPLE) { photo ->
                val now = System.currentTimeMillis()
                photo.vpi = now / 1000
                photo.create_time = item.dt.toLong() * 1000
                photo.upload_to_server = now
                photo.get_on_server = now
                photo.photo_type = item.photoTp.toInt()
                photo.code_iza = item.codeIZA
            }
        }
    }

    private fun <T> batch(
        rows: List<T>, callback: Clicks.clickStatusMsg? = null, request: (T) -> Request?
    ) {
        val queued = ExchangeRequestTiming.QueueStamp()
        scope.launch {
            val seen = HashSet<String>()
            for (row in rows) {
                if (!current()) break
                if (row == null) continue
                val item = request(row) ?: continue
                if (!seen.add(item.id)) continue
                try {
                    val saved = gate.runBackground { transfer(item, queued) }
                    if (callback != null) withContext(Dispatchers.Main) {
                        if (current()) callback.onSuccess("photo id = ${saved.id}, PhotoServerId: ${item.id}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Globals.writeToMLOG("ERROR", "PhotoFileDownloads", "${item.source} id=${item.id}: $e")
                    if (callback != null) withContext(Dispatchers.Main) {
                        if (current()) callback.onFailure("Photo ${item.id}: $e")
                    }
                }
            }
        }
    }

    suspend fun report(row: StackPhotoDB) = withContext(Dispatchers.IO) {
        val id = row.photoServerId.orEmpty()
        val request = Request(id, row.photoServerURL, "/Manager", id, Source.REPORT,
            localId = row.id, hash = row.photo_hash)
        val queued = ExchangeRequestTiming.QueueStamp()
        gate.runBackground { transfer(request, queued) }
    }

    class ProductResult(val saved: Int, val failed: Int)

    fun interface ProductCallback {
        fun finished(saved: Int, failed: Int)
    }

    @JvmOverloads
    fun downloadProducts(
        rows: List<TovarImgList>?, full: Boolean, callback: ProductCallback,
        progress: Clicks.clickStatusMsgMode? = null
    ) {
        scope.launch {
            val result = products(rows.orEmpty(), full, authenticated = true, progress = progress)
            withContext(Dispatchers.Main) {
                if (current()) callback.finished(result.saved, result.failed)
                else callback.finished(0, rows.orEmpty().size)
            }
        }
    }

    suspend fun products(
        rows: List<TovarImgList?>, full: Boolean = false, authenticated: Boolean = false,
        progress: Clicks.clickStatusMsgMode? = null
    ): ProductResult = withContext(Dispatchers.IO) {
        val queued = ExchangeRequestTiming.QueueStamp()
        val seen = HashSet<String>()
        var saved = 0
        var failed = 0
        for (row in rows) {
            currentCoroutineContext().ensureActive()
            if (!current()) break
            if (row == null) continue
            try {
                if (!ProductPhoto.isProduct(row)) continue
                val product = ProductPhoto(row, full)
                if (!seen.add(product.name)) continue
                val item = Request(product.id, row.photoUrl, "/Tovar", product.name, Source.PRODUCT,
                    full, product = product, authenticated = authenticated, initialize = product::initialize)
                if (full) gate.run(true) { transfer(item, queued) }
                else gate.runBackground { transfer(item, queued) }
                saved++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
                Globals.writeToMLOG("ERROR", "PhotoFileDownloads", "PRODUCT id=${row.getID()}: $e")
            }
            if (progress != null) withContext(Dispatchers.Main) {
                if (current()) progress.onSuccess("Завантажено $saved фото з ${rows.size}", Clicks.MassageMode.SHOW)
            }
        }
        ProductResult(saved, failed)
    }

    fun employee(row: UsersSDB, callback: PhotoDownload.downloadPhotoInterface): Job {
        val employee = EmployeePhoto(row.id, row.img_personal_photo_thumb, row.fio)
        val linkedId = row.img_personal_photo_stackId
        val queued = ExchangeRequestTiming.QueueStamp()
        return asyncPhoto(callback) {
            requireCurrent()
            require(employee.userId > 0)
            // A linked local file can be shown even offline, without waiting for the network slot.
            if (linkedId != null && linkedId != 0) {
                Realm.getDefaultInstance().use { realm ->
                    val cached = realm.where(StackPhotoDB::class.java).equalTo("id", linkedId).findFirst()
                    if (cached != null && employee.matches(cached) && FileUtils.fileExistsAndNotEmpty(cached.photo_num)) {
                        return@asyncPhoto realm.copyFromRealm(cached)
                    }
                }
            }
            val url = employee.url
            require(!url.isNullOrBlank()) { "Missing employee thumbnail" }
            val request = Request(employee.userId.toString(), url, "/Sotr", employee.name,
                Source.EMPLOYEE, full = false, initialize = employee::initialize)
            gate.run(false) {
                val saved = transfer(request, queued)
                requireCurrent()
                val dao = database.usersDao()
                val currentRow = dao.getById(employee.userId)
                check(currentRow?.img_personal_photo_thumb == url) { "Employee photo changed" }
                if (currentRow.img_personal_photo_stackId != saved.id) {
                    check(dao.linkPersonalPhoto(employee.userId, url, saved.id) == 1) { "Employee photo changed" }
                }
                saved
            }
        }
    }

    private fun visibleRequest(row: StackPhotoDB, full: Boolean, folder: String?): Request {
        val size = if (full) "Full" else "Small"
        val id = row.photoServerId.orEmpty()
        val name = if (folder == null) "UserPhoto$size-$id" else "${id}_$size"
        return Request(id, row.photoServerURL, folder.orEmpty(), name, Source.VISIBLE,
            full, row.id, row.photo_hash)
    }

    suspend fun visible(full: Boolean, resolve: suspend () -> StackPhotoDB): StackPhotoDB {
        val queued = ExchangeRequestTiming.QueueStamp()
        return gate.run(full) {
            requireCurrent()
            val request = visibleRequest(resolve(), full, "/CatalogPhoto")
            withContext(Dispatchers.IO) { transfer(request, queued) }
        }
    }

    fun download(full: Boolean, row: StackPhotoDB, folder: String?, callback: PhotoDownload.downloadPhotoInterface) {
        // Read managed fields on the caller's thread. Only scalar values cross to IO.
        val request = visibleRequest(row, full, folder)
        val queued = ExchangeRequestTiming.QueueStamp()
        asyncPhoto(callback) { gate.run(full) { transfer(request, queued) } }
    }

    private fun asyncPhoto(callback: PhotoDownload.downloadPhotoInterface, load: suspend () -> StackPhotoDB): Job =
        scope.launch {
            val result = try {
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { callback.onFailure(e.toString()) }
                return@launch
            }
            withContext(Dispatchers.Main) {
                if (current()) callback.onSuccess(result) else callback.onFailure("Photo account changed")
            }
        }

    private fun find(realm: Realm, item: Request): StackPhotoDB? {
        if (item.source == Source.EMPLOYEE) {
            return realm.where(StackPhotoDB::class.java)
                .equalTo("photo_type", EmployeePhoto.TYPE)
                .equalTo("user_id", item.id.toInt())
                .equalTo("photoServerURL", item.url)
                .findFirst()
        }
        val query = realm.where(StackPhotoDB::class.java).equalTo("photoServerId", item.id)
        item.product?.let {
            query.equalTo("photo_type", ProductPhoto.TYPE)
                .equalTo("object_id", it.productId)
                .equalTo("comment", it.size)
        }
        item.localId?.let { query.equalTo("id", it) }
        return query.findFirst()
    }

    private fun cached(photo: StackPhotoDB, item: Request): Boolean =
        FileUtils.fileExistsAndNotEmpty(photo.photo_num) &&
            (item.source != Source.VISIBLE || !item.full || photo.photo_size.equals("Full", true) ||
                (photo.photo_size == null && photo.photoServerURL.isNullOrBlank()))

    // Synchronous by design: the gate stays occupied through body close and the short Realm commit.
    private fun transfer(item: Request, queued: ExchangeRequestTiming.QueueStamp): StackPhotoDB {
        requireCurrent()
        require((item.id.toLongOrNull() ?: 0) > 0) { "Invalid photo ID" }
        val before = Realm.getDefaultInstance().use { realm ->
            find(realm, item)?.let { realm.copyFromRealm(it) }
        }
        check(before != null || item.initialize != null) { "Photo no longer exists" }
        check(item.hash.isNullOrBlank() || before?.photo_hash == item.hash) { "Photo changed" }
        if (before != null && cached(before, item)) return before
        val url = PhotoUrlUtils.prepareDownloadUrl(item.url, item.full, "PhotoFileDownloads", item.id)
            ?: error("Invalid photo URL")
        val api = if (item.authenticated) RetrofitBuilder.getRetrofitInterface()
            else RetrofitBuilder.getRetrofitInterfaceForImage()
        val response = api.DOWNLOAD_PHOTO_STREAM(url, queued).execute()
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            error("Photo HTTP ${response.code()}")
        }
        val path = (response.body() ?: error("Empty photo response")).use { body ->
            requireCurrent()
            Globals.savePhotoToPhoneMemoryStream(item.folder, item.name, body.byteStream(), body.contentLength())
        }
        requireCurrent()
        return Realm.getDefaultInstance().use { realm ->
            lateinit var saved: StackPhotoDB
            ExchangeRequestTiming.save(response, item.source.target) {
                realm.executeTransaction { db ->
                    requireCurrent()
                    val existing = find(db, item)
                    if (before != null) {
                        val same = if (item.source == Source.EMPLOYEE) existing?.id == before.id
                            else StackPhotoSyncPolicy.samePhoto(existing, before)
                        check(same) { "Photo changed" }
                    }
                    saved = existing ?: db.createObject(StackPhotoDB::class.java,
                        Math.toIntExact(RealmManager.stackPhotoGetLastId(db) + 1)).also {
                        if (item.source != Source.EMPLOYEE) it.photoServerId = item.id
                        it.photoServerURL = item.url
                        checkNotNull(item.initialize)(it)
                    }
                    // Do not overwrite a local replacement made while the HTTP call was in flight.
                    if (existing == null || saved.photo_num == before?.photo_num || saved.photo_num.isNullOrBlank()) {
                        saved.photo_num = path
                        saved.photo_size = when {
                            item.source == Source.EMPLOYEE -> "small"
                            item.full -> "Full"
                            else -> "Small"
                        }
                    }
                    requireCurrent()
                }
            }
            realm.copyFromRealm(saved)
        }
    }
}
