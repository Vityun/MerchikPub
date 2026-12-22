package ua.com.merchik.merchik.features.main.DBViewModels

import io.realm.Realm
import ua.com.merchik.merchik.Utils.RpFaceAudit
import ua.com.merchik.merchik.Globals.OptionControlName
import ua.com.merchik.merchik.ServerExchange.ReportPrepareSync
import ua.com.merchik.merchik.ServerExchange.VisitRecoveryEdits
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.database.realm.RealmManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

// Only requisites shared across visits; local observations and row metadata never leave this report.
internal enum class RpField(val read: (ReportPrepareDB) -> String?, val write: (ReportPrepareDB, String?) -> Unit) {
    PRICE(ReportPrepareDB::getPrice, ReportPrepareDB::setPrice),
    MIN(ReportPrepareDB::getPriceMin, ReportPrepareDB::setPriceMin),
    MAX(ReportPrepareDB::getPriceMax, ReportPrepareDB::setPriceMax),
    FACE(ReportPrepareDB::getFace, ReportPrepareDB::setFace),
    AMOUNT({ it.getAmount().toString() }, { r, v -> r.setAmount(requireNotNull(v).toInt()) }),
    EXPIRY(ReportPrepareDB::getDtExpire, ReportPrepareDB::setDtExpire),
    BALANCE(ReportPrepareDB::getOborotvedNum, ReportPrepareDB::setOborotvedNum),
    BALANCE_DATE({ it.oborotved_num_date }, { r, v -> r.oborotved_num_date = v });

    companion object {
        fun snapshot(row: ReportPrepareDB) = values().associateWith { it.read(row) }

        // Editing promotion presence can also fill prices locally; that is not a transferable price edit.
        fun snapshot(row: ReportPrepareDB, origin: OptionControlName): Map<RpField, String?> = when (origin) {
            OptionControlName.PRICE, OptionControlName.PRICE_BEFORE_PROMOTION,
            OptionControlName.FACE, OptionControlName.AMOUNT, OptionControlName.DT_EXPIRE,
            OptionControlName.OBOROTVED_NUM -> snapshot(row)
            else -> emptyMap()
        }
    }
}

internal class ProductEdits {
    private val changes = mutableMapOf<String, MutableMap<RpField, Pair<String?, String?>>>()
    val products: Set<String> get() = changes.keys

    fun record(product: String, before: Map<RpField, String?>, after: ReportPrepareDB) {
        for ((field, previous) in before) {
            val value = field.read(after)
            if (previous == value) continue
            val fields = changes.getOrPut(product) { mutableMapOf() }
            val original = fields[field] ?: (previous to previous)
            if (original.first == value) fields.remove(field) else fields[field] = original.first to value
            if (fields.isEmpty()) changes.remove(product)
        }
    }

    fun applyTo(row: ReportPrepareDB): Boolean {
        var changed = false
        for ((field, edit) in changes[row.getTovarId()].orEmpty()) {
            if (field.read(row) != edit.second) {
                field.write(row, edit.second)
                changed = true
            }
        }
        return changed
    }
}

internal data class ProductEditTarget(val dad2: Long, val day: LocalDate, val products: Set<String>)

internal object FutureVisitProductEdits {
    private val zone = ZoneId.of("Europe/Kiev")
    private fun day(date: Date) = Instant.ofEpochMilli(date.time).atZone(zone).toLocalDate()

    internal fun eligible(source: WpDataDB, candidate: WpDataDB): Boolean =
        source.code_dad2 > 0 && candidate.code_dad2 > 0 && candidate.code_dad2 != source.code_dad2 &&
            !source.client_id.isNullOrBlank() && candidate.client_id == source.client_id &&
            source.addr_id > 0 && candidate.addr_id == source.addr_id &&
            source.user_id > 0 && candidate.user_id == source.user_id &&
            source.dt != null && candidate.dt != null && day(candidate.dt) > day(source.dt) &&
            candidate.visit_start_dt == 0L && candidate.client_start_dt == 0L &&
            candidate.visit_end_dt == 0L && candidate.client_end_dt == 0L && candidate.status == 0

    fun targets(sourceDad2: Long, edits: ProductEdits): List<ProductEditTarget> =
        targets(RealmManager.INSTANCE, sourceDad2, edits.products)

    private fun targets(realm: Realm, dad2: Long, products: Set<String>): List<ProductEditTarget> {
        if (products.isEmpty()) return emptyList()
        val source = realm.where(WpDataDB::class.java).equalTo("code_dad2", dad2).findFirst() ?: return emptyList()
        val nextDay = source.dt?.let { day(it).plusDays(1) } ?: return emptyList()
        if (source.client_id.isNullOrBlank() || source.addr_id <= 0 || source.user_id <= 0) return emptyList()
        val visits = realm.where(WpDataDB::class.java)
            .equalTo("client_id", source.client_id).equalTo("addr_id", source.addr_id)
            .equalTo("user_id", source.user_id).greaterThanOrEqualTo("dt", Date.from(nextDay.atStartOfDay(zone).toInstant()))
            .findAll().filter { eligible(source, it) }
        if (visits.isEmpty()) return emptyList()
        val rows = realm.where(ReportPrepareDB::class.java)
            .`in`("codeDad2", visits.map { it.code_dad2.toString() }.toTypedArray())
            .`in`("tovarId", products.toTypedArray()).findAll().groupBy { it.getCodeDad2() }
        return visits.mapNotNull { visit ->
            val ids = rows[visit.code_dad2.toString()].orEmpty().groupBy { it.getTovarId() }
                .filterValues { it.size == 1 }.keys
            if (ids.isEmpty()) null else ProductEditTarget(visit.code_dad2, day(visit.dt), ids)
        }.distinctBy { it.dad2 }.sortedBy { it.day }
    }

    fun apply(sourceDad2: Long, edits: ProductEdits, offered: List<ProductEditTarget>) {
        val approved = offered.associateBy { it.dad2 }
        val changed = mutableListOf<Long>()
        val changedVisits = mutableSetOf<Long>()
        val faceEvents = mutableListOf<String>()
        RealmManager.INSTANCE.executeTransaction { realm ->
            // A visit may have started or its product list changed while the dialog was open.
            val now = System.currentTimeMillis() / 1000
            for (target in targets(realm, sourceDad2, edits.products)) {
                val original = approved[target.dad2] ?: continue
                if (target.day != original.day) continue
                val products = target.products.intersect(original.products)
                if (products.isEmpty()) continue
                val rows = realm.where(ReportPrepareDB::class.java).equalTo("codeDad2", target.dad2.toString())
                    .`in`("tovarId", products.toTypedArray()).findAll()
                for (row in rows) {
                    val oldFace = row.getFace()
                    if (!edits.applyTo(row)) continue
                    RpFaceAudit.change(row, oldFace, RpFaceAudit.Source.TRANSFER, sourceDad2)?.let(faceEvents::add)
                    row.setUploadStatus(1)
                    row.setDtChange(now)
                    changed.add(row.getID())
                    changedVisits.add(target.dad2)
                }
            }
        }
        changedVisits.forEach { VisitRecoveryEdits.record(it) }
        changed.forEach { ReportPrepareSync.localEdit(it) }
        faceEvents.forEach(RpFaceAudit::write)
    }
}
