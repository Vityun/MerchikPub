package ua.com.merchik.merchik.features.main.DBViewModels

import android.util.Log
import kotlinx.coroutines.*
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ViewHolders.Clicks
import kotlin.coroutines.resume

internal typealias CatalogRequest = (Clicks.clickObjectAndStatus<Any?>) -> Unit

internal interface CatalogPhotoScreen {
    val catalogLoading: kotlinx.coroutines.flow.StateFlow<Boolean>
}

/** Re-read the original filtered query once after its missing reference tables are committed. */
internal class CatalogRowsRefresh(private val scope: CoroutineScope, private val reload: () -> Unit) {
    private val attempted = mutableSetOf<Pair<Int, String>>()
    private val busy = kotlinx.coroutines.flow.MutableStateFlow(false)
    val loading: kotlinx.coroutines.flow.StateFlow<Boolean> get() = busy
    private var outstanding = 0

    fun request(key: String, vararg requests: CatalogRequest) {
        scope.launch(Dispatchers.Main.immediate) {
            val user = Globals.getCurrentUserId()
            val lookup = user to key
            if (!attempted.add(lookup)) return@launch
            outstanding++
            busy.value = true
            val results = requests.map { start ->
                async {
                    runCatching {
                        withTimeout(60_000) {
                            suspendCancellableCoroutine<Boolean> { continuation ->
                                start(object : Clicks.clickObjectAndStatus<Any?> {
                                    override fun onSuccess(data: Any?) {
                                        if (continuation.isActive) continuation.resume(true)
                                    }
                                    override fun onFailure(error: String) {
                                        Log.w("CatalogRows", "$key: $error")
                                        if (continuation.isActive) continuation.resume(false)
                                    }
                                })
                            }
                        }
                    }.getOrDefault(false)
                }
            }.awaitAll()
            busy.value = --outstanding > 0
            if (isActive && user == Globals.getCurrentUserId()) reload()
            // Don't turn a legitimately empty filtered list or failed exchange into a request loop.
            if (results.contains(false)) {
                delay(10_000)
                attempted.remove(lookup)
            }
        }
    }
}
