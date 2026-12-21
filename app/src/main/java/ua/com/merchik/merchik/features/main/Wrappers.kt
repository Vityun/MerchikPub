package ua.com.merchik.merchik.features.main

import android.annotation.SuppressLint
import android.util.Log
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.Utils.ValidatorEKL
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.model.MerchModifier
import ua.com.merchik.merchik.dataLayer.model.Padding
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.realm.tables.OptionsRealm
import ua.com.merchik.merchik.database.realm.tables.PhotoTypeRealm
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm
import ua.com.merchik.merchik.database.realm.tables.TradeMarkRealm
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.EKL.EKLDataHolder
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

private val completedItemBackground = Color(0xFFA9FFD5)

object LogDBOverride {
    fun getHidedFieldsOnUI(): String =
        "id, tp, author"

    fun getTranslateId(key: String): Long? = when (key) {
        "nm" -> 1813
        "dt_update", "dt_start" -> 4043

        "addr_id" -> 5914
        "author" -> 5916
        "client_id" -> 5913
        "comments" -> 5911
        "dt" -> 5917
        "dt_action" -> 5910
        "id" -> 5909
        "obj_date" -> 5919
        "obj_id" -> 5915
        "session" -> 5918
        "tp" -> 5912
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
        "dt_update", "dt_start", "dt", "dt_action" -> {
            value.toString().toLongOrNull()?.let {
                "${SimpleDateFormat("dd MMMM HH:mm:ss.SSS").format(Date(it))} $value"
            } ?: value.toString()
        }

        else -> value.toString()
    }

    fun getFieldModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        "nm" -> MerchModifier(fontWeight = FontWeight.Bold, padding = Padding(end = 10.dp))
        "dt_update", "dt_start", "dt", "dt_action" -> MerchModifier(
            fontWeight = FontWeight.Bold,
            padding = Padding(end = 10.dp)
        )

        "comments" -> {
            if (!jsonObject.get("obj_id").toString().contains("20"))
                MerchModifier(
                    fontWeight = FontWeight.Bold,
                    padding = Padding(end = 10.dp),
                    background = Color.Green
                )
            else
                MerchModifier(fontWeight = FontWeight.Bold, padding = Padding(end = 10.dp))
        }

        else -> null
    }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        "obj_id" -> {
            if (jsonObject.get("obj_id").toString().contains("20"))
                MerchModifier(
                    fontStyle = FontStyle.Italic,
                    background = Color.Red,
                    alignment = Alignment.End,
                    weight = 1f
                )
            else
                MerchModifier(fontStyle = FontStyle.Italic)
        }

        "dt_update", "dt_start", "dt", "dt_action" -> MerchModifier(fontStyle = FontStyle.Italic)
        "comments" -> MerchModifier(fontStyle = FontStyle.Italic)
        else -> null
    }
}

object ThemeDBOverride {
    fun getTranslateId(key: String): Long? = when (key) {
        "nm" -> 5864
        "comment" -> 5862
        "ID" -> 5863

        "dt_update" -> 5984
        "grp_id" -> 5980
        "need_photo" -> 5982
        "need_report" -> 5983
        "tp" -> 5981
        else -> null
    }
}

object AddressSDBOverride {

    fun getTranslateId(key: String): Long? = when (key) {
        "dt_start", "dt", "dt_action" -> 4043

        "city_id" -> 5922
        "dt_update" -> 5926
        "id" -> 5920
        "kol_kass" -> 5929
        "location_xd" -> 5927
        "location_yd" -> 5928
        "nm" -> 5921
        "nomer_tt" -> 5930
        "obl_id" -> 5924
        "tp_id" -> 5923
        "tt_id" -> 5925
        else -> null
    }

    fun getFieldModifier(
        key: String,
        jsonObject: JSONObject
    ) = when (key) {
        "nm" -> MerchModifier(fontWeight = FontWeight.Bold, padding = Padding(end = 10.dp))
        "dt_update", "dt_start", "dt", "dt_action" -> MerchModifier(
            fontWeight = FontWeight.Bold,
            padding = Padding(end = 10.dp)
        )

        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
        "tp_id" -> {
            try {
                TradeMarkRealm.getTradeMarkRowById(value.toString()).nm
            } catch (e: Exception) {
                value.toString()
            }

        }

        else -> value.toString()
    }


}

object CustomerSDBOverride {
    fun getHidedFieldsOnUI(): String =
        "dt_update, ppa_auto, recl_reply_mode, main_tov_grp"

    fun getTranslateId(key: String): Long? = when (key) {
        "dt_update" -> 5935
        "edrpou" -> 5933
        "id" -> 5931
        "main_tov_grp" -> 5934
        "nm" -> 5932
        "ppa_auto" -> 5937
        "recl_reply_mode" -> 5936
        "work_restart_date" -> 5939
        "work_start_date" -> 5938
        else -> null
    }

    fun getFieldModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
//        "nm" -> MerchModifier(fontWeight = FontWeight.Bold, padding = Padding(end = 10.dp))
        else -> MerchModifier(padding = Padding(end = 10.dp))
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
        "dt_update", "dt_start", "dt", "dt_action" -> {
            value.toString().toLongOrNull()?.let {
                "${SimpleDateFormat("dd MMMM HH:mm:ss.SSS").format(Date(it))} $value"
            } ?: value.toString()
        }

        else -> value.toString()
    }
}

object OrderDataSDBOverride {
    fun getHidedFieldsOnUI(): String =
        "id, order_type_id, dt_create, dt_smeta_ymd, smeta_id, time_start, time_end, price_act, invoice_id, price_paid, order_status"

    fun getTranslateId(key: String): Long? = null

    fun getValueUI(key: String, value: Any): String = when (key) {
        "dt_create" -> formatUnixSeconds(value.toString()) ?: value.toString()
        "date_from_ymd", "date_to_ymd", "dt_smeta_ymd" -> formatYmd(value.toString())
            ?: value.toString()

        "price_plan", "price_act", "price_paid" -> formatMoney(value.toString()) ?: value.toString()
        "client_id", "isp_id" -> try {
            RoomManager.SQL_DB.customerDao().getById(value.toString()).nm
        } catch (_: Exception) {
            value.toString()
        }

        else -> value.toString()
    }

    fun getFieldModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        "order_id",
        "order_status_txt",
        "order_type" -> MerchModifier(fontWeight = FontWeight.Bold, padding = Padding(end = 10.dp))

        else -> MerchModifier(padding = Padding(end = 10.dp))
    }

    private fun formatUnixSeconds(value: String): String? {
        val seconds = value.toLongOrNull() ?: return null
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(seconds * 1000L))
    }

    private fun formatYmd(value: String): String? {
        if (value.isBlank()) return null
        return runCatching {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(
                SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(value) ?: return null
            )
        }.getOrNull()
    }

    private fun formatMoney(value: String): String? {
        if (value.isBlank()) return null
        return "${
            value.toBigDecimalOrNull()
                ?.setScale(2, RoundingMode.HALF_UP)
                ?.toPlainString()
        } грн"
    }
}

object AchievementsSDBOverride {
    const val BONUS_STATUS_KEY = "bonus_status"

    internal val detailsHiddenByDefault = listOf(
        "code_dad2", "score_dt", "client_id", "addr_id", "user_id", "sotr_fio", "comment_dt", "dt_change",
        "confirm_state", "adresa_tp"
    )

    fun getFallbackTitle(key: String): String? = when (key) {
        BONUS_STATUS_KEY -> "Статус премії"
        else -> null
    }

    internal fun isDisplayField(key: String, contextUI: ContextUI? = null): Boolean =
        if (contextUI == ContextUI.ACHIEVEMENT_DETAILS) detailsFieldTitle(key, contextUI) != null
        else key != "dt_ut" && (getTranslateId(key) != null || getFallbackTitle(key) != null)

    // Only these fields are available in both the details card and its settings.
    internal fun detailsFieldTitle(key: String, contextUI: ContextUI?): String? =
        if (contextUI != ContextUI.ACHIEVEMENT_DETAILS) null else when (key) {
            "id" -> "Локальний ID"
            "ID" -> "ID на сервері"
            "dt" -> "Дата досягнення"
            "score" -> "Оцінка"
            "score_who_nm" -> "Хто оцінив"
            "score_dt" -> "Дата оцінювання"
            "adresa_tp" -> "Тип торгової точки"
            "addr_id" -> "Адреса"
            "client_id" -> "Клієнт"
            "code_dad2" -> "Код ДАД2"
            "user_id" -> "Виконавець"
            "sotr_fio" -> "ПІБ виконавця"
            "comment_dt" -> "Дата коментаря"
            "comment_txt" -> "Коментар"
            "prem_reason" -> "Підстава для премії"
            "prem_amount" -> "Сума премії"
            "prem_amount_dt" -> "Дата нарахування премії"
            "prem_sotr" -> "Працівник (премія)"
            "confirm_state" -> "Стан підтвердження"
            "theme_id" -> "Тема досягнення"
            "tovar_id" -> "ID товару"
            "showcase_nm" -> "Назва вітрини"
            "dt_change" -> "Час останньої зміни"
            "error" -> "Код помилки"
            "note" -> "Примітка контролю"
            "currentVisit" -> "Поточний візит"
            else -> getFallbackTitle(key)
        }

    private val positiveDetailFields = setOf(
        "id", "ID", "dt_ut", "dt_change", "code_dad2", "img_before_id", "img_after_id",
        "addr_id", "client_id", "user_id", "comment_user", "theme_id", "add_requirement_id",
        "manufacturer", "tovar_id", "showcase_id"
    )
    private val detailDateFields = setOf("dt", "score_dt", "comment_dt", "prem_amount_dt", "dt_change")

    internal fun isDetailsFieldVisibleByDefault(key: String, rawValue: Any?): Boolean =
        key !in detailsHiddenByDefault && hasDetailsFieldValue(key, rawValue)

    internal fun hasDetailsFieldValue(key: String, rawValue: Any?): Boolean {
        val value = rawValue?.let(::cleanValue).orEmpty()
        if (value.isEmpty()) return false
        if (key in positiveDetailFields) return value.toLongOrNull()?.let { it > 0 } ?: true
        if (key in detailDateFields) return value != "0" && !value.startsWith("0000-00-00")
        return true
    }

    internal fun detailsValueUI(key: String, value: Any, showcaseId: Int?): String {
        if (!hasDetailsFieldValue(key, value)) return "Не визначено"
        return when (key) {
            "showcase_nm" -> {
                val name = cleanValue(value)
                if (showcaseId == null || showcaseId <= 0) return name
                val title = name.removePrefix("№$showcaseId ").removePrefix("($showcaseId)").trimStart()
                "($showcaseId) $title".trimEnd()
            }
            in detailDateFields -> formatDetailsDate(cleanValue(value))
            else -> getValueUI(key, value)
        }
    }

    private fun formatDetailsDate(value: String): String = runCatching {
        val timestamp = value.toLongOrNull()
        val dateTime = if (timestamp != null) {
            val instant = if (timestamp >= 100_000_000_000L) Instant.ofEpochMilli(timestamp)
                          else Instant.ofEpochSecond(timestamp)
            instant.atZone(ZoneId.systemDefault()).toLocalDateTime()
        } else {
            LocalDateTime.parse(value.replace(' ', 'T'))
        }
        dateTime.format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.getDefault()))
    }.getOrElse { formatDateString(value) }

    internal fun updateDetailsVisibilityOverrides(
        defaults: Map<String, Boolean>,
        previous: Map<String, Boolean>,
        edited: Map<String, Boolean>
    ): Map<String, Boolean> = buildMap {
        putAll(previous)
        for ((key, defaultVisible) in defaults) {
            val visible = edited[key] ?: continue
            if (visible == (previous[key] ?: defaultVisible)) continue
            if (visible == defaultVisible) remove(key) else put(key, visible)
        }
    }

    fun prepareUiFields(jsonObject: JSONObject) {
        // UI-only field: keep the server amount and the Room schema unchanged.
        jsonObject.put(BONUS_STATUS_KEY, bonusStatus(jsonObject.optString("prem_amount")))
        if (cleanValue(jsonObject.optString("dt")).isBlank()) {
            val timestamp = jsonObject.optLong("dt_ut", 0L)
            if (timestamp > 0L) jsonObject.put("dt", timestamp.toString())
        }
    }

    internal fun bonusStatus(rawAmount: String?): String {
        val amount = accruedBonus(rawAmount)
        return if (amount != null) {
            val formatted = amount.setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString().replace('.', ',')
            "Нараховано премію: $formatted грн"
        } else {
            "Премія ще не нарахована"
        }
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier? =
        bonusBackground(jsonObject.optString("prem_amount"))?.let { MerchModifier(background = it) }

    internal fun bonusBackground(rawAmount: String?): Color? =
        completedItemBackground.takeIf { accruedBonus(rawAmount) != null }

    private fun accruedBonus(value: String?): BigDecimal? = value?.trim()
        ?.replace(',', '.')
        ?.toBigDecimalOrNull()
        ?.takeIf { it.signum() > 0 }

    fun getTranslateId(key: String): Long? = when (key) {
        "id" -> 5909
        "dt", "dt_ut" -> 1100
        "addr_id" -> 1101
        "client_id" -> 1102
        "theme_id" -> 8724
        "user_id" -> 1103
        "comment_txt" -> 5911
        "showcase_id" -> 4632
        "showcase_nm" -> 4396
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
        "dt" -> cleanValue(value).let { formatUnixSeconds(it) ?: formatDateString(it) }
        "dt_ut" -> formatUnixSeconds(cleanValue(value)) ?: cleanValue(value)
        "addr_id" -> formatAddress(cleanValue(value))
        "client_id" -> formatCustomer(cleanValue(value))
        "theme_id" -> formatTheme(cleanValue(value))
        "user_id" -> formatUser(cleanValue(value))
        "showcase_nm" -> value.toString().ifEmpty { "Вiтрина не зазначена" }
        else -> value.toString()
    }

    private fun cleanValue(value: Any): String =
        value.toString()
            .trim()
            .takeUnless { it.equals("null", ignoreCase = true) }
            ?: ""

    private fun formatUnixSeconds(value: String): String? {
        val seconds = value.toLongOrNull() ?: return null
        if (seconds <= 0L) return null
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(seconds * 1_000L))
    }

    private fun formatAddress(value: String): String {
        val id = value.toIntOrNull() ?: return value
        return runCatching {
            RoomManager.SQL_DB.addressDao().getById(id)?.nm
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Адреса ($value) не визначена"
    }

    private fun formatCustomer(value: String): String {
        if (value.isBlank()) return value
        return runCatching {
            RoomManager.SQL_DB.customerDao().getById(value)?.nm
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Клієнт ($value) не визначений"
    }

    private fun formatTheme(value: String): String {
        if (value.isBlank()) return value
        return runCatching {
            ThemeRealm.getThemeById(value).nm
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { "($value) $it" }
            ?: "Тема ($value) не визначена"
    }

    private fun formatUser(value: String): String {
        val id = value.toIntOrNull() ?: return value
        return runCatching {
            RoomManager.SQL_DB.usersDao().getUserById(id)?.fio
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Користувач ($value) не визначений"
    }
}

object DynamicAchievementSDBOverride {
    private val fallbackTitles = mapOf(
//        "rack_nm" to "Стелаж",
        "nm" to "Назва",
        "achieve_photo_count" to "Кількість фото",
        "theme_nm" to "Тема",
        "tovar_nm" to "Товар",
        "date_to" to "Дата по",
        "dt_update" to "Дата оновлення"
    )

    fun getFallbackTitle(key: String): String? = fallbackTitles[key]

    fun getTranslateId(key: String): Long? = when (key) {
        "ID" -> 5909
        "addr_id", "addr_nm", "addr_tp", "addr_city", "addr_addr" -> 1101
        "rack_nm" -> 4632
        "client_id", "client_nm" -> 1102
        "date_from", "date_to" -> 1100
        "dt_update" -> 5926
        "theme_id", "theme_nm" -> 8724
        "nm" -> 5911
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
        "date_from", "date_to", "dt_update" -> formatDynamicDate(cleanValue(value))
            .ifBlank { cleanValue(value).ifBlank { "-" } }

        "client_id" -> formatCustomer(cleanValue(value))
        "addr_id" -> formatAddress(cleanValue(value))
        "achieve_photo_count" -> cleanValue(value).ifBlank { "0" }
        else -> cleanValue(value).ifBlank { "-" }
    }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        "achieve_photo_count" -> MerchModifier(
            fontWeight = FontWeight.SemiBold,
            textColor = Color.Blue,
            textDecoration = TextDecoration.Underline,
            padding = Padding(end = 10.dp)
        )

        else -> MerchModifier(textColor = Color.Gray, padding = Padding(end = 10.dp))
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier? = null

    fun getPreferredFieldOrder(): List<String> = listOf(
        "rack_nm",
        "nm",
        "achieve_photo_count",
        "theme_nm",
        "tovar_nm",
        "date_to",
        "dt_update"
    )

    private fun cleanValue(value: Any): String =
        value.toString()
            .trim()
            .takeUnless { it.equals("null", ignoreCase = true) }
            ?: ""

    private fun formatCustomer(value: String): String {
        if (value.isBlank()) return ""
        return runCatching {
            RoomManager.SQL_DB.customerDao().getById(value)?.nm
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: value
    }

    private fun formatAddress(value: String): String {
        val id = value.toIntOrNull() ?: return value
        return runCatching {
            RoomManager.SQL_DB.addressDao().getById(id)?.nm
        }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: value
    }

    private fun formatDynamicDate(value: String): String {
        if (value.isBlank() || value == "0") return ""

        value.toLongOrNull()?.let { raw ->
            if (raw > 0L) {
                val millis = if (raw > 10_000_000_000L) raw else raw * 1_000L
                return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
            }
        }

        val patterns = listOf(
            "yyyy-MM-dd",
            "yyyy-MM-dd HH:mm:ss",
            "dd.MM.yyyy",
            "dd.MM.yyyy HH:mm",
            "dd.MM.yyyy HH:mm:ss"
        )

        return patterns.firstNotNullOfOrNull { pattern ->
            runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).parse(value)
            }.getOrNull()
        }?.let { date ->
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
        }.orEmpty()
    }
}

object AdditionalRequirementsDBOverride {
    fun getValueUI(key: String, value: Any): String = when (key) {
        "dt_change" -> {
            value.toString().toLongOrNull()?.let {
                SimpleDateFormat("dd MMMM yyyy").format(Date(it))
            } ?: value.toString()
        }

        "dt_start" -> {
            formatDateString(value.toString()) ?: value.toString()
        }

        "dt_end" -> {
            formatDateString(value.toString()) ?: value.toString()
        }

        else -> value.toString()
    }

    fun getTranslateId(key: String): Long? = when (key) {
        "ID" -> 5887
        "nm" -> 5901
        "notes" -> 5902
        "addr_id" -> 5879
        "addr_tt_id" -> 5904
        "author_id" -> 5880
        "client_id" -> 5899
        "color" -> 5900
        "disable_score" -> 5881
        "dt_change" -> 5882
        "dt_start" -> 5898
        "dt_end" -> 5897
        "exam_id" -> 5883
        "grp_id" -> 5884
        "hide_client" -> 5885
        "hide_user" -> 5886
        "not_approve" -> 5888
        "options_id" -> 5889
        "option_id" -> 5896
        "showcase_tp_id" -> 5890
        "site_id" -> 5891
        "summ" -> 5892
        "theme_id" -> 5893
        "tovar_id" -> 5894
        "tovar_manufacturer_id" -> 5903
        "user_id" -> 5895
        else -> null
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color =
            try {
                val colorHex = jsonObject.optString("color", "")
                Color(android.graphics.Color.parseColor("#$colorHex"))
            } catch (e: Exception) {
                null
            }
        return MerchModifier(background = color)
    }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        else -> MerchModifier(padding = Padding(start = 10.dp))
    }
}

object TradeMarkDBOverride {
    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        else -> MerchModifier(padding = Padding(start = 10.dp))
    }

    fun getTranslateId(key: String): Long? = when (key) {
        "ID" -> 5940
        "nm" -> 5941
        "dt_update" -> 5942
        "sort_type" -> 5943
        else -> null
    }
}

object LogMPDBOverride {
    fun getTranslateId(key: String): Long? = when (key) {
//        "CoordAccuracy" -> 5562
//        "CoordTime" -> 5563
//        "distance" -> 5564
//        "provider" -> 5566

        "address" -> 5957
        "codeDad2" -> 5955
        "CoordAccuracy" -> 5953
        "CoordAltitude" -> 5950
        "CoordSpeed" -> 5952
        "CoordTime" -> 5951
        "CoordX" -> 5948
        "CoordY" -> 5949
        "distance" -> 5958
        "gp" -> 5946
        "id" -> 5944
        "inPlace" -> 5959
        "locationUniqueString" -> 5961
        "mocking" -> 5954
        "provider" -> 5947
        "serverId" -> 5945
        "upload" -> 5960
        "vpi" -> 5956
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
        "CoordTime" ->
            value.toString().toLongOrNull()?.let {
                SimpleDateFormat("dd.MM HH:mm:ss").format(Date(it))
            } ?: value.toString()

        "distance" ->
            (value as? Int)?.let {
                if (it > 1000) "${it / 1000} км." else "$it м."
            } ?: "0 м."

        "provider" -> if (value == 1) "GPS" else "GSM"

        "CoordAccurancy" -> if (value == 1) "GPS" else "GSM"

        "locationUniqueString" -> formatLocationUniqueToDms(value.toString())

        "CoordY" ->
            (value as? Number)?.let { String.format(Locale.US, "%.6f", it.toDouble()) } ?: ""


        "CoordX" ->
            (value as? Number)?.let { String.format(Locale.US, "%.6f", it.toDouble()) } ?: ""


        else -> value.toString()
    }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        else -> MerchModifier(padding = Padding(start = 10.dp))
    }

    private fun parseLatLonUkraine(raw: String?): Pair<Double, Double>? {
        if (raw.isNullOrBlank()) return null
        val s = raw.removePrefix("1") // убираем возможный префикс

        // собрать индексы точек
        val dotIndexes = s.withIndex().filter { it.value == '.' }.map { it.index }
        if (dotIndexes.size < 2) return null

        // Попробуем все возможные разрезы между первой и второй точкой
        val firstDot = dotIndexes[0]
        val secondDot = dotIndexes[1]

        for (end in (firstDot + 1)..(secondDot - 1)) {
            try {
                val latStr = s.substring(0, end + 1)   // включительно end (точка и дробная часть)
                val lonStr = s.substring(end + 1)      // остаток

                val lat = latStr.toDoubleOrNull() ?: continue
                val lon = lonStr.toDoubleOrNull() ?: continue

                // ограничение для Украины: широта ~ [44,53], долгота ~ [22,40]
                if (lat in 44.0..53.0 && lon in 22.0..40.0) {
                    return Pair(lat, lon)
                }
            } catch (t: Throwable) {
                // игнорируем и пробуем следующую позицию
            }
        }

        // fallback: взять первые два вещественных числа и проверить диапазон
        val regex = Regex("[-+]?[0-9]*\\.?[0-9]+")
        val found = regex.findAll(s).map { it.value }.toList()
        if (found.size >= 2) {
            val lat = found[0].toDoubleOrNull()
            val lon = found[1].toDoubleOrNull()
            if (lat != null && lon != null && lat in 44.0..53.0 && lon in 22.0..40.0) {
                return Pair(lat, lon)
            }
        }

        return null
    }

    /**
    градусов-минут-секунд (DMS)
     **/
    fun toDmsString(lat: Double, lon: Double): String {
        fun convert(coord: Double, isLat: Boolean): String {
            val hemi = if (isLat) if (coord >= 0) "N" else "S" else if (coord >= 0) "E" else "W"
            val absCoord = abs(coord)
            val degrees = floor(absCoord).toInt()
            val minutesFloat = (absCoord - degrees) * 60.0
            val minutes = floor(minutesFloat).toInt()
            val seconds = (minutesFloat - minutes) * 60.0
            // форматируем секунды с одной десятичной
            val secondsStr = String.format(Locale.US, "%.1f", seconds)
            return "%d°%d'%s\"%s".format(degrees, minutes, secondsStr, hemi)
        }

        val latStr = convert(lat, true)
        val lonStr = convert(lon, false)
        // между ними пробел
        return "$latStr\n$lonStr"
    }

    /** Вывод координат в десятичном формате с 6 знаками после запятой */
    fun toDecimalString(lat: Double, lon: Double): String {
        return String.format(Locale.US, "%.6f, %.6f", lat, lon)
    }

    /** Удобная оболочка: принимает строку из БД и возвращает DMS либо пустую строку */
    fun formatLocationUniqueToDms(raw: String?): String {
        val latLon = parseLatLonUkraine(raw) ?: return ""
        return toDecimalString(latLon.first, latLon.second)
    }
}

object PlanogrammSDBOverride {
    fun getFallbackTitle(key: String): String? = when (key) {
        "ID" -> "Планограма"
        "nm" -> "Назва"
        "comments" -> "Коментар"
        "client_txt" -> "Клієнт"
        "dt_start" -> "Дата початку"
        "dt_end" -> "Дата закінчення"
        "planogrammPhoto" -> "Фото за відвідування"
        else -> null
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier? =
        when (jsonObject.optInt("planogrammPhoto", -1)) {
            -1 -> null
            0 -> MerchModifier(background = Color(android.graphics.Color.parseColor("#FFC4C4")))
            else -> MerchModifier(background = Color(android.graphics.Color.parseColor("#00FF77")))
        }
}

object SamplePhotoSDBOverride {
    fun getFieldsForOrderOnUI(): List<String> = "nm, about".split(",").map { it.trim() }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier {
        return MerchModifier(
            maxLine = 50
        )
    }

    fun getHidedFieldsOnUI(): String =
        "photoServerId, example_id, commentUpload, doc_id"
}

object TovarDBOverride {
    fun getHidedFieldsOnUI(): String =
        "client_id, client_id2, deleted, depth, dt_update, " +
//                "group_id, " +
                "height, ID, " +
                "article, fcdCode, timeColor, " +
//                "manufacturer_id, " +
                "photo_id, " +
                "tovar_image_balance_comment, " +
                "related_tovar_id," +
                " width, " +
                "sortcol, " +
                "manufacturer," +
                "weight_gr"

    fun getFieldFirstImageUI(): String = "photo_id"

    fun getTranslateId(key: String): Long? = when (key) {
        "barcode" -> 5970
        "client_id" -> 5963
        "client_id2" -> 5964
        "deleted" -> 5978
        "depth" -> 5977
        "dt_update" -> 5972
        "expire_period" -> 5979
        "group_id" -> 6110
        "height" -> 5975
        "ID" -> 5962
        "manufacturer_id" -> 9591
        "manufacturer" -> 5969
        "nm" -> 5965
        "photo_id" -> 5974
        "related_tovar_id" -> 5971
        "sortcol" -> 5973
        "weight" -> 5966
        "weight_gr" -> 5967
        "width" -> 5976
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {
//        "weight_gr" -> "ФП/ЦВКДОШАНП"
        "option_code" -> {
            val vv = value.toString()
            vv
        }

        "expire_period" -> {
            if (value.toString() == "0") "Не вказаний термiн" else "$value дiб"
        }

        "manufacturer_id" -> {
            try {
                val manufacturer_id = value.toString()
                TradeMarkRealm.getTradeMarkRowById(manufacturer_id).nm
            } catch (_: Exception) {
                value.toString()
            }

        }

        "group_id" -> {
            try {
                val id = (value as? Int) ?: (value as? String)?.toIntOrNull() ?: 0
                if (id == 0)
                    "Група не визначена"
                else {
                    val group = RoomManager.SQL_DB.tovarGroupDao().getById(id)
                    group.nm
                }
            } catch (_: Exception) {
                value.toString()
            }
        }

        else -> value.toString()
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color =
            try {
                val colorHex = jsonObject.optString("timeColor", "")
                Color(android.graphics.Color.parseColor("#$colorHex"))
            } catch (e: Exception) {
                null
            }
        return MerchModifier(background = color)
    }

}

object UsersSDBOverride {

    fun getHidedFieldsOnUI(): String =
//        ""
        "user_id, author_id, report_date_01, report_date_05, report_date_20, report_date_40, report_date_200, " +
                "img_personal_photo_thumb, img_personal_photo, img_personal_photo_path, " +
                "department, dt_update, city_id, inn, send_sms, fired, fired_reason, fired_dt, report_count, " +
                "tel_corp, " +
                "tel2_corp, " +
//                "tel, tel2" +
                "flag" +
                ""

    fun getValueUI(key: String, value: Any): String = when (key) {
//        "tel" -> {
//            value.toString().takeIf { it.isNotEmpty() }?.let {
//                it.replace(Regex(".(?=.{4})"), "*")
//            } ?: value.toString()
//        }
//
//        "tel2" -> {
//            value.toString().takeIf { it.isNotEmpty() }?.let {
//                it.replace(Regex(".(?=.{4})"), "*")
//            } ?: value.toString()
//        }


        "otdel_id" -> {
            RoomManager.SQL_DB.tovarGroupDao().getById(value as Int)?.nm
                ?: "Відділ не визначено ($value)"
        }

        else -> value.toString()
    }

    fun getTranslateId(key: String): Long? = when (key) {
        "fio" -> 7789
        "tel" -> 7790
        "tel2" -> 7791
        "otdel_id" -> 7792
        "work_addr_id" -> 5879
        else -> null
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color = try {

            val otdelId =
                jsonObject.optInt("otdel_id", -1) // Получаем значение "otdel_id", по умолчанию -1

            if (otdelId == 0 || otdelId == -1) {
                Color(android.graphics.Color.parseColor("#FFC4C4")) // Цвет для несовпадения
            } else
            // Проверка на пустоту или наличие только одного элемента 0
                if (EKLDataHolder.instance().usersPTTtovarIdList.isEmpty() || (EKLDataHolder.instance().usersPTTtovarIdList.size == 1 && EKLDataHolder.instance().usersPTTtovarIdList[0] == 0)) {
//                    Log.d("getContainerModifier", "usersPTTtovarIdList is empty or contains only 0")
//                Color(android.graphics.Color.parseColor("#FFC4C4")) // Цвет для несовпадения
                    Color(android.graphics.Color.parseColor("#00FF77")) // Цвет для совпадения
                } else if (otdelId in EKLDataHolder.instance().usersPTTtovarIdList) {
//                    Log.d("getContainerModifier", "otdel_id in usersPTTtovarIdList: $otdelId")
                    Color(android.graphics.Color.parseColor("#00FF77")) // Цвет для совпадения
                } else {
//                    Log.d("getContainerModifier", "otdel_id out usersPTTtovarIdList: $otdelId")
                    if (ValidatorEKL.controlEKL().result)
                        Color(android.graphics.Color.parseColor("#00FF77")) // Цвет для совпадения
                    else
                        Color(android.graphics.Color.parseColor("#FFC4C4")) // Цвет для несовпадения
                }
        } catch (e: Exception) {
            Log.e("getContainerModifier", "getContainerModifier Error: ${e.message}", e)
            null // Обработка ошибок
        }
//        Log.d("getContainerModifier", "Color: $color")
        return MerchModifier(background = color)
    }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {

        "tel", "tel2" -> {
            MerchModifier(fontStyle = FontStyle.Italic)
        }

        "notes" -> {
            MerchModifier(
                maxLine = 50
            )
        }

        else -> null
    }

//    fun getFieldsForOrderOnUI(jsonObject: JSONObject): List<String> {
//         val js = jsonObject.keys().forEach { key ->
//            if (this.getFieldsForOrderOnUI()?.contains(key) != true) updateFields(key)
//        }
//        return js
//    }

}

object OpinionSDBOverride {

    fun getHidedFieldsOnUI(): String =
        "dt_change, grp_id, ID"


}

object QuestionAnswerDBOverride {

    fun getHidedFieldsOnUI(): String =
        "dt_change, grp_id, id_quest_com, type_user, option_id, element_id, object_str, " +
                "mnenie_id, object_id, answer, question, user_id, object_date, avg_answer, timeColor"


    fun getTranslateId(key: String): Long? = when (key) {
        "dt" -> 5917
        "comment" -> 5911
        "id_quest" -> 8724
        "adr_id" -> 1101
        "kli_id" -> 1102
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {

        "dt" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.getDefault())
            val raw = value.toString().trim()

            if (raw.isEmpty() || raw == "0" || raw.equals("null", ignoreCase = true)) {
                "-"
            } else {
                try {
                    val seconds = raw.toLong()
                    Instant.ofEpochSecond(seconds)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter)
                } catch (e: Exception) {
                    raw
                }
            }
        }

        "id_quest" -> try {
            val tmeme = ThemeRealm.getThemeById(value.toString())
            "($value) ${tmeme.nm}"
        } catch (_: Exception) {
            value.toString()
        }


        "adr_id" -> try {
            val address = RoomManager.SQL_DB.addressDao().getById(value.toString().toInt())
            address.nm
        } catch (_: Exception) {
            value.toString()
        }

        "kli_id" -> try {
            val client = RoomManager.SQL_DB.customerDao().getById(value.toString())
            client.nm
        } catch (_: Exception) {
            value.toString()
        }

        else -> value.toString()
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color =
            try {
                val colorHex = jsonObject.optString("timeColor", "")
                Color(android.graphics.Color.parseColor("#$colorHex"))
            } catch (e: Exception) {
                null
            }
        return MerchModifier(background = color)
    }


}

object PlanogrammVizitShowcaseSDBOverride {

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        "comments" -> {
            val score = jsonObject.optString("score", "") // Безопасное получение score
//            val commentsText = if (score == "0") {
//                "Вкажіть оцінку планограми від 1 до 9"
//            } else {
//                "Поточна оцінка планограми:"
//            }

            // Обновляем значение comments в JSONObject
            jsonObject.put(
                "comments",
                "Фото ще не завантажилися. Зачекайте кілька хвилин і спробуйте ще раз. Або зробіть примусову синхронізацію"
            )

            // Возвращаем модификатор в зависимости от условия
            if (score == "0") {
                MerchModifier(
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Normal,
                    weight = 1f
                )
            } else {
                MerchModifier()
            }
        }

        else -> null
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color =
            try {
                val colorHex = jsonObject.optString("color", "")
                Color(android.graphics.Color.parseColor("#$colorHex"))
            } catch (e: Exception) {
                null
            }
        return MerchModifier(background = color)
    }
}

object StackPhotoDBOverride {

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        try {
            val specialCol = jsonObject.optInt("specialCol", 0)
            Log.e("!!!!Stack!!!!", "specialCol: $specialCol")
            if (specialCol == -1)
                return MerchModifier(background = Color(android.graphics.Color.parseColor("#00FF77")))
            if (specialCol == 2)
                return MerchModifier(background = Color(android.graphics.Color.parseColor("#FFC4C4")))
            if (specialCol == 1)
                return MerchModifier(background = Color(android.graphics.Color.parseColor("#00FF77")))
            val hasError = jsonObject.has("error") && !jsonObject.isNull("error")
            if (hasError)
                return MerchModifier(background = Color(android.graphics.Color.parseColor("#FFC4C4")))

            val uploadTime = jsonObject.optLong("upload_to_server", 0)
            return if (uploadTime > 0)
                MerchModifier(background = completedItemBackground)
            else
                MerchModifier(background = Color(android.graphics.Color.parseColor("#FFC4C4"))) //FAF7BB


        } catch (e: Exception) {
            Log.e("!!!!Stack!!!!", "Exception: ${e.message}")
        }
        Log.e("!!!!Stack!!!!", " 0")

        return MerchModifier()
    }

    fun getFieldModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {

        else -> null
    }

    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {

        else -> null
    }


    fun getTranslateId(key: String): Long? = when (key) {
        "dt" -> 1100
        "create_time" -> 1100
        "user_txt" -> 1103
        "user_id" -> 1103
        "addr_txt" -> 1101
        "addr_id" -> 1101
        "client_txt" -> 1102
        "client_id" -> 1102
        "theme_id" -> 8724
        "status" -> 3167
        "main_option_id" -> 8725
        "mainOption" -> 8725
        "cash_ispolnitel" -> 8751
        "cash_fact" -> 8752
        //группа 2340

        "dt_update" -> 5926
        "nomer_tt" -> 5930
        "obl_id" -> 5924
        "tp_id" -> 5923
        "tt_id" -> 5925
        "client_start_dt" -> 9062
        "client_end_dt" -> 9063
        "sku" -> 9065
        "duration" -> 9064
        "smeta" -> 9154
        "doc_num_otchet" -> 9155

        "comment" -> 5911
        "photo_type" -> 5981
        "showcase_id" -> 4632
        "showcaseId" -> 4632
        "showcaseName" -> 4396

        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {

        "client_id" -> {
            try {
                val client = RoomManager.SQL_DB.customerDao().getById(value.toString())
                client.nm
            } catch (e: Exception) {
                "Клієнт ($value) не визначений"
            }
        }

        "addr_id" -> {
            try {
                val adres = RoomManager.SQL_DB.addressDao().getById(value as Int)
                adres.nm
            } catch (e: Exception) {
                "Адреса ($value) не визначена"
            }
        }

        "photo_type" -> try {
            val type = PhotoTypeRealm.getPhotoTypeById(value as Int)
            type.nm
        } catch (e: Exception) {
            "Тип фото ($value) не визначено"
        }

        "user_id" -> {
            try {
                val user = RoomManager.SQL_DB.usersDao().getUserById(value as Int)
                user.fio
            } catch (e: Exception) {
                "Користувач ($value) не визначений"
            }
        }

        "dt" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
            if (value.toString() == "0")
                "-"
            else
                try {
                    val millis = value.toString().toLong()
                    Instant.ofEpochSecond(millis)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter)
                } catch (e: Exception) {
                    "Час не визначено"
                }
        }

        "create_time" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
            if (value.toString() == "0")
                "-"
            else
                try {
                    val millis = value.toString().toLong()
                    Instant.ofEpochMilli(millis)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter)
                } catch (e: Exception) {
                    "Робота не розпочата"
                }
        }

        "statusShowcase" -> try {
            if (value.toString() == "1")
                "Актуальна"
            else
                "Не актуальна"
        } catch (e: Exception) {
            "Не визначено"
        }

        "mainOption" -> {
            val optionId = value.toString().toIntOrNull()?.takeIf { it > 0 }
            if (optionId == null) {
                "-"
            } else {
                try {
                    OptionsRealm.getOptionById(optionId.toString())
                        ?.optionTxt
                        ?.takeIf { it.isNotBlank() }
                        ?: optionId.toString()
                } catch (e: Exception) {
                    optionId.toString()
                }
            }
        }

        else -> value.toString()
    }

    fun getFieldsForOrderOnUI(): List<String> =
        "create_time, addr_id".split(",").map { it.trim() }

}


object LogMPDBDBOverride {

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        try {
            val distance = jsonObject.optInt("distance", 0)
            if (distance == 0)
                return MerchModifier()
            return if (distance > Globals.distanceMin)
                MerchModifier(background = Color(android.graphics.Color.parseColor("#FFC4C4"))) //error
            else
                MerchModifier(background = Color(android.graphics.Color.parseColor("#00FF77"))) //good


        } catch (_: Exception) {

        }
        return MerchModifier()
    }
}

object WPDataPauseSDBOverride {

    fun getValueUI(key: String, value: Any): String = when (key) {
        "dt_start" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss", Locale.getDefault())
            if (value.toString() == "0")
                "-"
            else
                try {
                    val millis = value.toString().toLong()
                    Instant.ofEpochMilli(millis * 1000)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter)
                } catch (e: Exception) {
                    "Робота не розпочата"
                }
        }

        "dt_end" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss", Locale.getDefault())
            if (value.toString() == "0")
                "-"
            else
                try {
                    val millis = value.toString().toLong()
                    Instant.ofEpochMilli(millis * 1000)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter).toString()
                } catch (e: Exception) {
                    "Робота не закінчена"
                }
        }

        else -> value.toString()
    }

    fun getTranslateId(key: String): Long? = when (key) {

        "dt_start" -> 9062
        "dt_end" -> 9063

        else -> null
    }

}


object WPDataBDOverride {
    fun getFallbackTitle(key: String): String? = when (key) {
        "cash_fact" -> "Премія (факт)"
        "cash_penalty" -> "Зниження"
        "distanceForTT" -> "Відстань до ТТ"
        else -> null
    }

    fun getValueUI(key: String, value: Any, wpDataDB: WpDataDB): String = when (key) {
        "distanceForTT" -> {
            val meters = value.toString().toDoubleOrNull()
            when {
                meters == null || !meters.isFinite() || meters < 0.0 -> "-"
                meters < 1000.0 -> "${
                    BigDecimal.valueOf(meters).setScale(0, RoundingMode.HALF_UP)
                } м"

                else -> {
                    val kilometers = BigDecimal.valueOf(meters)
                        .divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP)
                        .toPlainString()
                        .replace('.', ',')
                    "$kilometers км"
                }
            }
        }

        "dt" -> {
            formatDateString(value.toString()) ?: value.toString()
        }

        "client_start_dt" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.getDefault())
            if (value.toString() == "0")
                "-"
            else
                try {
                    val millis = value.toString().toLong()
                    Instant.ofEpochMilli(millis * 1000)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter)
                } catch (e: Exception) {
                    "Робота не розпочата"
                }
        }

        "client_end_dt" -> {
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.getDefault())
            if (value.toString() == "0")
                "-"
            else
                try {
                    val millis = value.toString().toLong()
                    Instant.ofEpochMilli(millis * 1000)
                        .atZone(ZoneId.systemDefault())
                        .format(formatter).toString()
                } catch (e: Exception) {
                    "Робота не закінчена"
                }
        }

        "theme_id" -> try {
            val tt = ThemeRealm.getThemeById(value.toString()).nm
            tt
        } catch (e: Exception) {
            "Тема не виявлена"
        }

        "cash_ispolnitel" -> try {
            "$value грн"
        } catch (e: Exception) {
            "Дані відсутні"
        }

        "duration" -> try {
            "$value хв."
        } catch (e: Exception) {
            value.toString()
        }

        "duration_fact" -> try {
            "$value хв."
        } catch (e: Exception) {
            value.toString()
        }

        "status" -> try {
            when (value) {
                0 -> "Робота не розпочата (звiт не проведено)"
                1 -> "Роботу виконано (звiт проведено)"
                2 -> "Роботу виконано (звiт не проведено)"
                3 -> "Робота виконується (звiт не проведено)"
                else -> "Дані відсутні"
            }

        } catch (e: Exception) {
            "Дані відсутні"
        }

        "user_txt" -> try {
            if (wpDataDB.user_id == 14041)
                "Нет исполнителя" else
                value.toString()
        } catch (e: Exception) {
            ""
        }

        "sku" -> try {
            "$value шт."
        } catch (e: Exception) {
            ""
        }

        else -> value.toString()
    }

    fun getTranslateId(key: String): Long? = when (key) {
        "dt" -> 1100
        "user_txt" -> 1103
        "addr_txt" -> 1101
        "client_txt" -> 1102
        "theme_id" -> 8724
        "status" -> 3167
        "main_option_id" -> 8725
        "cash_ispolnitel" -> 8752

        "dt_update" -> 5926
        "nomer_tt" -> 5930
        "obl_id" -> 5924
        "tp_id" -> 5923
        "tt_id" -> 5925
        "client_start_dt" -> 9062
        "client_end_dt" -> 9063
        "sku" -> 9065
        "duration" -> 100998
        "duration_fact" -> 100999
        "smeta" -> 9154
        "doc_num_otchet" -> 9155

        else -> null
    }

    fun getFieldsForOrderOnUI(): List<String> =
        "theme_id, main_option_id".split(",").map { it.trim() }


    fun getValueModifier(key: String, jsonObject: JSONObject): MerchModifier? = when (key) {
        "status" -> {
            val status: String = jsonObject.get("status").toString()
            when (status) {
                "0" -> {
                    val dtStart = jsonObject.getLong("client_start_dt")
                    if (dtStart > 0)
                        MerchModifier(
                            textColor = Color(android.graphics.Color.parseColor("#FF6D00"))
                        )
                    else
                        MerchModifier(
                            textColor = Color.Red
                        )
                }

                "1" -> {
                    MerchModifier(
                        textColor = Color(android.graphics.Color.parseColor("#66BB6A"))
                    )
                }

                else -> MerchModifier(
                    textColor = Color(android.graphics.Color.parseColor("#FF6D00"))
                )
            }
        }

        else -> null
    }

    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color =
            try {
                val themeId = jsonObject.optInt("theme_id", 0)
                if (themeId == 1182)
                    Color(android.graphics.Color.parseColor("#FAF7BB"))
                else
                    null
            } catch (e: Exception) {
                null
            }
        return MerchModifier(background = color)
    }

}

object ErrorDBOverride {

    fun getValueUI(key: String, value: Any): String = when (key) {

        "parent_id" -> {
            try {
                val name =
                    RealmManager.getErrorDbById(value.toString())
                name.nm
            } catch (e: Exception) {
                value.toString()
            }
//            RoomManager.SQL_DB.tovarGroupDao().getById(value as Int)?.nm
//                ?: "Відділ не визначено ($value)"
        }

        else -> value.toString()
    }

}

object OptionsDBOverride {

    fun getFallbackTitle(key: String): String? = when (key) {
        "sum_penalty" -> "Зниження та премії"
        "option_txt" -> "Назва опції"
        "option_id" -> "ID опції"
        else -> null
    }

    fun getValueUI(key: String, value: Any): String = when (key) {

        "sum_penalty" -> {
            try {
                val sum = formatUah(value.toString())
                if (sum.contains("0.00"))
                    sum
                else
                    "-${formatUah(value.toString())}"
            } catch (_: Exception) {
                value.toString()
            }
        }

        "sum_premiya" -> {
            try {
                val sum = formatUah(value.toString())
                if (sum.contains("0.00"))
                    sum
                else
                    "+${formatUah(value.toString())}"
            } catch (_: Exception) {
                value.toString()
            }
        }

        else -> value.toString()

    }


    fun getContainerModifier(jsonObject: JSONObject): MerchModifier {
        val color =
            try {
                val colorHex = jsonObject.optString("timeColor", "")
                Color(android.graphics.Color.parseColor("#$colorHex"))
            } catch (e: Exception) {
                null
            }
        return MerchModifier(background = color)
    }

    fun getHidedFieldsOnUI(): String =
        "ID, client_id, addr_id, user_id, dt, code_dad2, doc_id, doc_type, " +
                "option_control_id, option_block_1, option_block_2, " +
                "priznak, proveden, deleted, lesson_id, so, is_signal, notes, " +
                "author_id, dt_change, sum_premiya, amount, amount_min, " +
                "amount_max, price, percent, block_pns, key_option, indulgence, " +
                "option_descr, option_control_txt, option_control_descr, " +
                "option_group, option_group_txt, timeColor"


    private fun formatUah(value: String?): String {
        val amount = value
            ?.trim()
            ?.replace(',', '.')
            ?.toBigDecimalOrNull()
            ?.setScale(2, RoundingMode.HALF_UP)
            ?: BigDecimal.ZERO.setScale(2)

        return "${amount.toPlainString()} грн"
    }

}

@SuppressLint("SimpleDateFormat")
fun formatDateString(raw: String?): String {
    if (raw.isNullOrBlank()) return ""

    val possiblePatterns = listOf(
        "EEE MMM dd HH:mm:ss zzz yyyy",   // Wed Oct 09 18:42:15 GMT+03:00 2024
        "MMM dd, yyyy hh:mm:ss a",        // Oct 09, 2025 12:00:00 AM
        "MMM dd yyyy HH:mm:ss",           // Oct 09 2025 00:00:00
        "MMM d, yyyy HH:mm:ss",
        "MMM d yyyy HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss",          // ISO без зоны
        "yyyy-MM-dd HH:mm:ss",            // частый формат SQL
        "dd.MM.yyyy"
    )

    val date = possiblePatterns.firstNotNullOfOrNull { pattern ->
        try {
            SimpleDateFormat(pattern, Locale.ENGLISH).parse(raw)
        } catch (_: Exception) {
            null
        }
    } ?: return raw

    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return formatter.format(date)
}


