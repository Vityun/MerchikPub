package ua.com.merchik.merchik.features.main.componentsUI

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ua.com.merchik.merchik.Activities.DetailedReportActivity.RecycleViewDRAdapterTovar.ViewHolder.getArticle
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ServerExchange.Exchange
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.realm.tables.TradeMarkRealm

internal class TovarPhotoPreview {
    private val current = MutableStateFlow<TovarPhotoDialogUiState?>(null)
    val state = current.asStateFlow()

    fun open(tovar: TovarDB, scope: CoroutineScope): Boolean {
        val id = tovar.getiD()?.toIntOrNull() ?: return false
        val photoId = tovar.photoId
        fun path(full: Boolean): String? =
            RealmManager.getTovarPhotoByIdAndType(id, photoId, 18, full)
                ?.takeIf { it.getObject_id() == id }
                ?.getPhoto_num()?.trim()?.takeIf { it.isNotEmpty() }

        val full = path(true)
        val local = full ?: path(false)
        val initial = TovarPhotoDialogUiState(
            tovarId = tovar.getiD(),
            photoId = photoId,
            imagePath = local,
            imageQuality = when {
                full != null -> TovarPhotoQuality.FULL
                local != null -> TovarPhotoQuality.PREVIEW
                else -> TovarPhotoQuality.NONE
            },
            barcode = tovar.barcode.orEmpty(),
            article = getArticle(tovar, 0).orEmpty(),
            tradeMark = TradeMarkRealm.getTradeMarkRowById(tovar.manufacturerId)?.nm
                ?.takeIf { it.isNotBlank() } ?: tovar.manufacturer?.nm.orEmpty(),
            name = tovar.nm.orEmpty(),
            isLoadingFull = true
        )
        current.value = initial

        val product = if (tovar.isManaged) RealmManager.INSTANCE.copyFromRealm(tovar) else tovar
        Exchange().getTovarImg(listOf(product), "full", object : Globals.OperationResult {
            override fun onSuccess() {
                scope.launch(Dispatchers.Main) {
                    // The download callback can precede the Realm update.
                    repeat(12) {
                        if (current.value?.loadToken != initial.loadToken) return@launch
                        val loaded = path(true)
                        if (loaded != null) {
                            current.value = initial.copy(
                                imagePath = loaded, imageQuality = TovarPhotoQuality.FULL,
                                isLoadingFull = false, imageVersion = System.currentTimeMillis()
                            )
                            return@launch
                        }
                        delay(250)
                    }
                    finishLoading()
                }
            }

            override fun onFailure(error: String?) {
                scope.launch(Dispatchers.Main) { finishLoading() }
            }

            private fun finishLoading() {
                val shown = current.value ?: return
                if (shown.loadToken == initial.loadToken) current.value = shown.copy(isLoadingFull = false)
            }
        })
        return true
    }

    fun dismiss() {
        current.value = null
    }
}
