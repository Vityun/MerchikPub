package ua.com.merchik.merchik.features.main.DBViewModels

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import ua.com.merchik.merchik.Globals

internal class ProductEditTransferSession(
    val dad2: Long,
    private val automatic: () -> Boolean,
    private val enableAutomatic: () -> Unit,
    private val findTargets: (Long, ProductEdits) -> List<ProductEditTarget> = FutureVisitProductEdits::targets,
    private val write: (Long, ProductEdits, List<ProductEditTarget>) -> Unit = FutureVisitProductEdits::apply,
    private val onError: () -> Unit
) {
    class Offer(val edits: ProductEdits, val targets: List<ProductEditTarget>, val finished: () -> Unit)
    private val current = MutableStateFlow<Offer?>(null)
    val prompt = current.asStateFlow()
    private val waiting = ArrayDeque<Offer>()
    private val typing = mutableMapOf<Pair<Long, String>, ProductEdits>()

    fun begin(itemId: Long, row: String) { typing.getOrPut(itemId to row) { ProductEdits() } }
    fun typing(itemId: Long, row: String) = typing[itemId to row]
    fun finish(itemId: Long, row: String) { typing.remove(itemId to row)?.let { submit(it) } }
    fun discard(itemId: Long, row: String) { typing.remove(itemId to row) }

    fun submit(edits: ProductEdits, finished: () -> Unit = {}) {
        if (edits.products.isEmpty()) { finished(); return }
        val targets = runCatching { findTargets(dad2, edits) }
            .getOrElse { reportError(it); emptyList() }
        if (targets.isEmpty()) { finished(); return }
        waiting.addLast(Offer(edits, targets, finished))
        advance()
    }

    private fun advance() {
        while (current.value == null && waiting.isNotEmpty()) {
            val next = waiting.removeFirst()
            if (!automatic()) { current.value = next; return }
            copy(next)
            next.finished()
        }
    }

    fun answer(offer: Offer, yes: Boolean, remember: Boolean = false) {
        if (current.value !== offer) return
        if (yes && copy(offer) && remember) enableAutomatic()
        current.value = null
        offer.finished()
        advance()
    }

    private fun copy(offer: Offer) = runCatching {
        write(dad2, offer.edits, offer.targets)
    }.onFailure(::reportError).isSuccess

    private fun reportError(error: Throwable) {
        Globals.writeToMLOG("ERROR", "ReportPrepare/copyToFuture", "dad2=$dad2: $error")
        onError()
    }
}
