package ua.com.merchik.merchik.ServerExchange

import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.RetrofitResponse.TovarImgList
import java.util.UUID

// The server uses the same photo ID for both sizes. The product UI looks up the size in comment.
internal class ProductPhoto(row: TovarImgList, full: Boolean) {
    companion object {
        const val TYPE = 18
        fun isProduct(row: TovarImgList) = row.photoTp?.trim()?.toBigDecimal()?.intValueExact() == TYPE
    }

    val id = row.getID().trim().also { require(it.toLong() > 0) }
    val productId = row.tovarId.trim().toBigDecimal().intValueExact().also { require(it > 0) }
    val size = if (full) "full" else "small"
    val name = if (full) "Tovar-full-${productId}_SID$id" else "Tovar-TOVAR_${productId}_SID$id"
    private val address = row.addrId.trim().toBigDecimal().intValueExact()
    private val approve = row.approve.trim().toBigDecimal().intValueExact()
    private val dvi = row.dvi?.trim()?.toBigDecimal()?.intValueExact() ?: 0
    private val created = Math.multiplyExact(row.dt.trim().toBigDecimal().longValueExact(), 1000L)
    private val codeIza = row.codeIZA
    private val hash = row.hash

    fun initialize(photo: StackPhotoDB) {
        photo.photo_type = TYPE
        photo.object_id = productId
        photo.comment = size
        photo.addr_id = address
        photo.approve = approve
        photo.dvi = dvi
        photo.create_time = created
        photo.code_iza = codeIza
        photo.photo_hash = hash
    }
}

// The employee directory supplies a thumbnail URL, not a server photo ID.
internal class EmployeePhoto(val userId: Int, val url: String?, private val fio: String?) {
    companion object {
        const val TYPE = 29
    }

    val name get() = "Sotr${userId}_${UUID.nameUUIDFromBytes(url.orEmpty().toByteArray())}"

    fun matches(photo: StackPhotoDB) = photo.photo_type == TYPE && photo.user_id == userId &&
        (url.isNullOrBlank() || photo.photoServerURL == url)

    fun initialize(photo: StackPhotoDB) {
        val now = System.currentTimeMillis()
        photo.photo_type = TYPE
        photo.user_id = userId
        photo.userTxt = fio
        photo.create_time = now
        photo.upload_to_server = now
        photo.get_on_server = now
        photo.vpi = now / 1000
    }
}
