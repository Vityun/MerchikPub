package ua.com.merchik.merchik.dataLayer

import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.request.Options
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import io.realm.Realm
import io.realm.RealmChangeListener
import io.realm.RealmObject
import io.realm.RealmResults
import io.realm.Sort
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONObject
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB
import ua.com.merchik.merchik.data.Database.Room.AddressSDB
import ua.com.merchik.merchik.data.Database.Room.BonusSDB
import ua.com.merchik.merchik.data.Database.Room.CustomerSDB
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatMessageItem
import ua.com.merchik.merchik.features.main.tar.TarListItem
import ua.com.merchik.merchik.features.rno.WorkRequestItem
import ua.com.merchik.merchik.features.main.tar.TarCommentItem
import ua.com.merchik.merchik.data.Database.Room.DynamicAchievementSDB
import ua.com.merchik.merchik.data.Database.Room.OpinionSDB
import ua.com.merchik.merchik.data.Database.Room.OrderDataSDB
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammSDB
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammVizitShowcaseSDB
import ua.com.merchik.merchik.data.Database.Room.SMS.SMSPlanSDB
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.Database.Room.SettingsUISDB
import ua.com.merchik.merchik.data.Database.Room.UsersSDB
import ua.com.merchik.merchik.data.Database.Room.VacancySDB
import ua.com.merchik.merchik.data.Database.Room.WPDataPauseSDB
import ua.com.merchik.merchik.data.Lessons.SiteHints.SiteHintsDB
import ua.com.merchik.merchik.data.QuestionAnswerDB
import ua.com.merchik.merchik.data.RealmModels.ErrorDB
import ua.com.merchik.merchik.data.RealmModels.ImagesTypeListDB
import ua.com.merchik.merchik.data.RealmModels.OptionsDB
import ua.com.merchik.merchik.data.RealmModels.ThemeDB
import ua.com.merchik.merchik.data.RealmModels.TradeMarkDB
import ua.com.merchik.merchik.data.RealmModels.UsersDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.IMAGE_DISPLAY_MODE_SETTINGS_KEY
import ua.com.merchik.merchik.dataLayer.model.ImageDisplayMode
import ua.com.merchik.merchik.dataLayer.model.MerchModifier
import ua.com.merchik.merchik.dataLayer.model.Padding
import ua.com.merchik.merchik.dataLayer.model.SettingsItemUI
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.realm.tables.ImagesTypeListRealm
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm
import ua.com.merchik.merchik.database.realm.tables.TradeMarkRealm
import ua.com.merchik.merchik.database.realm.tables.UsersRealm
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.features.main.DynamicAchievementSDBOverride
import ua.com.merchik.merchik.features.main.AchievementsSDBOverride
import ua.com.merchik.merchik.features.main.OptionsDBOverride
import ua.com.merchik.merchik.features.main.Main.SettingsUI
import ua.com.merchik.merchik.features.main.Main.SortingField
import ua.com.merchik.merchik.features.main.WPDataBDOverride
import kotlin.reflect.KClass

fun <T : RealmObject> RealmResults<T>.toFlow(): Flow<RealmResults<T>> = callbackFlow {
    val listener = RealmChangeListener<RealmResults<T>> { results ->
        trySend(results).isSuccess
    }
    addChangeListener(listener)
    awaitClose { removeChangeListener(listener) }
}


inline fun <reified T : RealmObject> Realm.hasData(): Boolean {
    return where(T::class.java).findFirst() != null
}


class MainRepository(
//    private val databaseRoom: AppDatabase,
//    private val databaseRealm: Realm,
    val nameUIRepository: NameUIRepository
) {
    private fun fieldTitleSource(obj: DataObjectUI, key: String): String =
        when (obj) {
            is AchievementsSDB -> AchievementsSDBOverride.getFallbackTitle(key) ?: key
            is DynamicAchievementSDB -> DynamicAchievementSDBOverride.getFallbackTitle(key) ?: key
            is WpDataDB -> WPDataBDOverride.getFallbackTitle(key) ?: key
            is OptionsDB -> OptionsDBOverride.getFallbackTitle(key) ?: key
            is ChatListItem -> obj.fieldTitle(key)
            is ChatMessageItem -> obj.fieldTitle(key)
            is TarListItem -> obj.fieldTitle(key)
            is WorkRequestItem -> obj.fieldTitle(key)
            is TarCommentItem -> obj.fieldTitle(key)
            else -> key
        }

    private fun fieldTitle(obj: DataObjectUI, key: String, contextUI: ContextUI?): String {
        val detailTitle = if (obj is AchievementsSDB) AchievementsSDBOverride.detailsFieldTitle(key, contextUI) else null
        return detailTitle ?: nameUIRepository.getTranslateString(fieldTitleSource(obj, key), obj.getFieldTranslateId(key))
    }

    private fun canUseModelField(klass: KClass<*>, key: String, contextUI: ContextUI?): Boolean =
        klass != AchievementsSDB::class || AchievementsSDBOverride.isDisplayField(key, contextUI)

    private fun getRoomBackedLegacySample(klass: KClass<*>): DataObjectUI? =
        when (klass) {
            ThemeDB::class -> ThemeRealm.getAll().firstOrNull() ?: ThemeDB()
            TradeMarkDB::class -> TradeMarkRealm.getAll().firstOrNull() ?: TradeMarkDB()
            ImagesTypeListDB::class -> ImagesTypeListRealm.getAll().firstOrNull() ?: ImagesTypeListDB()
            UsersDB::class -> UsersRealm.getAll().firstOrNull() ?: UsersDB()
            ChatListItem::class -> ChatListItem()
            ChatMessageItem::class -> ChatMessageItem()
            TarListItem::class -> TarListItem()
            WorkRequestItem::class -> WorkRequestItem()
            TarCommentItem::class -> TarCommentItem()
            AchievementsSDB::class -> AchievementsSDB()
            else -> null
        }

    fun getSettingsUI(
        clazz: Class<*>,
        contextUI: ContextUI?,
        settingsVisitId: Long? = null
    ): SettingsUI? =
        try {
            val dao = RoomManager.SQL_DB.settingsUIDao()
            val visitSettings = settingsVisitId?.let {
                dao.getTableByContext(clazz.simpleName, settingsVisitTag(contextUI, it))
            }
            val json = (visitSettings
                ?: dao.getTableByContext(clazz.simpleName, contextUI?.settingsContext?.name))?.settingsJson

            Gson().fromJson(json, SettingsUI::class.java)

        } catch (e: Exception) {
            Globals.writeToMLOG("ERROR", "MainRepository.getSettingsUI", "error: ${e.message}")

            null
        }

    private fun settingsVisitPrefix(contextUI: ContextUI?): String =
        "${contextUI?.settingsContext?.name ?: ContextUI.DEFAULT.name}:visit:"

    private fun settingsVisitTag(contextUI: ContextUI?, visitId: Long): String =
        "${settingsVisitPrefix(contextUI)}$visitId"

//    fun <T : DataObjectUI> getSortingFields(klass: KClass<T>, contextUI: ContextUI?) =
//        getSettingsUI(klass.java, contextUI)?.sortFields ?: emptyList()

    fun <T : DataObjectUI> getSettingsItemList(
        klass: KClass<T>,
        contextUI: ContextUI?,
        defaultHideUserFields: List<String>?,
        modeUI: ModeUI,
        settingsVisitId: Long? = null
    ): List<SettingsItemUI> {

        val item = getRoomBackedLegacySample(klass) ?: (klass.java.newInstance() as? RealmObject)?.let {
            (RealmManager.INSTANCE
                .where(it::class.java)
                .findFirst()?.let {
                    RealmManager.INSTANCE
                        .copyFromRealm(it)
                } as? DataObjectUI)
        } ?: run {
            val roomManager = RoomManager.SQL_DB
            runCatching {
                when (klass) {
                    PlanogrammSDB::class -> roomManager.planogrammDao().all.firstOrNull() as DataObjectUI
                    CustomerSDB::class -> roomManager.customerDao().all.firstOrNull() as DataObjectUI
                    UsersSDB::class -> roomManager.usersDao().all2.firstOrNull() as DataObjectUI
                    VacancySDB::class -> roomManager.vacancyDao().all.firstOrNull() as DataObjectUI
                    SamplePhotoSDB::class -> roomManager.samplePhotoDao().all.firstOrNull() as DataObjectUI
                    AddressSDB::class -> roomManager.addressDao().all.firstOrNull() as DataObjectUI
                    SMSPlanSDB::class -> roomManager.smsPlanDao().all.firstOrNull() as DataObjectUI
                    QuestionAnswerDB::class -> roomManager.questionAnswerDao().all.firstOrNull() as DataObjectUI
                    OrderDataSDB::class -> roomManager.orderDataDao().all.firstOrNull() as DataObjectUI
                    WPDataPauseSDB::class -> roomManager.wpDataPauseDao().all.firstOrNull() as DataObjectUI
                    SiteHintsDB::class -> RealmManager.getAllVideoLessons().firstOrNull() as DataObjectUI
                    DynamicAchievementSDB::class -> roomManager.dynamicAchievementsDao().all.firstOrNull()
                        ?: DynamicAchievementSDB()
                    else -> null
                }
            }.getOrNull()
        }

        val gson = GsonBuilder()
            .serializeNulls()
            .create()

        item?.let { obj ->
            val jsonObject = JSONObject(gson.toJson(obj))
            if (obj is AchievementsSDB) {
                AchievementsSDBOverride.prepareUiFields(jsonObject)
            }
            val imageCommentKeys = obj.getCommentsForImageKeys()
            val settingsUI = getSettingsUI(obj::class.java, contextUI, settingsVisitId)
            val imageKeys = obj.getFieldsImageOnUI()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val canConfigureImageDisplayMode = obj.getIdResImage() != null && imageKeys.size <= 1

            val fields = linkedSetOf<String>()

            fields.add("column_name")
            fields.add("group_header")

            if (contextUI != ContextUI.ACHIEVEMENT_DETAILS &&
                (modeUI == ModeUI.DEFAULT || modeUI == ModeUI.FILTER_SELECT)
            ) {
                fields.add("filter_select")
            }

            obj.getIdResImage()?.let {
                if (canConfigureImageDisplayMode) {
                    fields.add(IMAGE_DISPLAY_MODE_SETTINGS_KEY)
                }
                fields.add("id_res_image")
            }

            imageCommentKeys.forEach { key ->
                fields.add(key)
            }

            jsonObject.keys().forEach { key ->
                if (canUseModelField(klass, key, contextUI)) fields.add(key)
            }

            // базовый список скрытых (или дефолтный)
            val baseHide = settingsUI?.hideFields ?: defaultHideUserFields

            // 👉 если пользователь ещё ничего не настраивал (settingsUI == null),
            //    НЕ скрываем group_header, он по умолчанию включён
            val hideUserFields: List<String>? = if (settingsUI == null) {
                val preparedHide = baseHide
                    .orEmpty()
                    .filterNot { it.equals("group_header", ignoreCase = true) }
                    .map { it.trim() }
                    .toMutableList()

                if (modeUI == ModeUI.DEFAULT) {
                    preparedHide.add("filter_select")
                } else if (modeUI == ModeUI.FILTER_SELECT) {
                    preparedHide.removeAll { it.equals("filter_select", ignoreCase = true) }
                }

                preparedHide
            } else {
                baseHide?.map { it.trim() }
            }

            val hidedFieldsOnUI = obj.getHidedFieldsOnUI().split(",").map { it.trim() }

            return fields
                .filter { field ->
                    hidedFieldsOnUI.none { it == field }
                }
                .map { key ->
                    SettingsItemUI(
                        key = key,
                        text = when (key) {
                            "column_name" -> "Назва реквізитів"
                            IMAGE_DISPLAY_MODE_SETTINGS_KEY -> "Режим відображення"
                            "id_res_image" -> "Зображення"
                            "group_header" -> "Заголовок групи"
                            "filter_select" -> "Можливість вибору елемента"
                            in imageCommentKeys -> nameUIRepository.getTranslateString(
                                key,
                                obj.getFieldTranslateId(key)
                            ).takeIf { it.isNotBlank() } ?: "Опис зображення"

                            else -> fieldTitle(obj, key, contextUI)
                        },
                        // 👇 логика видимости оставлена как была
                        isEnabled = if (key == IMAGE_DISPLAY_MODE_SETTINGS_KEY ||
                            (klass == OptionsDB::class && contextUI == ContextUI.OPTIONS_IN_CONTAINER &&
                                    key == "option_txt")
                        ) {
                            true
                        } else {
                            hideUserFields?.contains(key) != true
                        },
                        index = 0,
                        imageDisplayMode = if (key == IMAGE_DISPLAY_MODE_SETTINGS_KEY) {
                            settingsUI?.imageDisplayMode ?: ImageDisplayMode.DEFAULT
                        } else {
                            null
                        }
                    )
                }
        } ?: return emptyList()
    }

    fun getImageDisplayMode(
        klass: KClass<out DataObjectUI>,
        contextUI: ContextUI?,
        settingsVisitId: Long? = null
    ): ImageDisplayMode? = getSettingsUI(klass.java, contextUI, settingsVisitId)?.imageDisplayMode

    fun <T : DataObjectUI> saveSettingsUI(
        klass: KClass<T>,
        settingsUI: SettingsUI,
        contextUI: ContextUI?,
        settingsVisitId: Long? = null
    ) {
        val database = RoomManager.SQL_DB
        database.runInTransaction {
            val contextTAG = if (settingsVisitId != null) {
                settingsVisitTag(contextUI, settingsVisitId)
            } else {
                contextUI?.settingsContext?.name ?: ContextUI.DEFAULT.name
            }
            val dao = database.settingsUIDao()
            val settingsUISDB = dao.getTableByContext(klass.java.simpleName, contextTAG)
                ?: SettingsUISDB()
            settingsUISDB.contextTAG = contextTAG
            settingsUISDB.tableDB = klass.java.simpleName
            settingsUISDB.settingsJson = Gson().toJson(settingsUI)
            dao.insert(settingsUISDB)
        }
    }

    fun <T : DataObjectUI> getSortingFields(
        klass: KClass<T>,
        contextUI: ContextUI?,
        defaultSortKeys: List<String>? = null,
        hideSortKeys: List<String>? = null,
        settingsVisitId: Long? = null
    ): List<SortingField> {

        val hiddenSortKeys = hideSortKeys
            .orEmpty()
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // 1) если в настройках уже есть сортировка — отдаем её,
        // но без полей, которые запрещены для сортировки/группировки
        val savedSortingFields = getSettingsUI(klass.java, contextUI, settingsVisitId)?.sortFields
            ?.filter { sortField ->
                val key = sortField.key?.trim().orEmpty()
                canUseModelField(klass, key, contextUI) && hiddenSortKeys.none { it.equals(key, ignoreCase = true) }
            }
            ?.takeIf { it.isNotEmpty() }

        savedSortingFields?.let { saved ->
            val hasActiveSavedSorting = saved.any { sortField ->
                !sortField.key.isNullOrBlank() && (sortField.order == 1 || sortField.order == -1)
            }

            if (hasActiveSavedSorting || defaultSortKeys.isNullOrEmpty()) return saved
        }

        // 2) иначе пробуем собрать из дефолтных ключей
        if (defaultSortKeys.isNullOrEmpty()) return savedSortingFields ?: emptyList()

        val sample: DataObjectUI? =
            getRoomBackedLegacySample(klass) ?: (klass.java.newInstance() as? RealmObject)?.let {
                (RealmManager.INSTANCE
                    .where(it::class.java)
                    .findFirst()?.let { found ->
                        RealmManager.INSTANCE.copyFromRealm(found)
                    } as? DataObjectUI)
            } ?: run {
                val room = RoomManager.SQL_DB
                runCatching {
                    when (klass) {
                        PlanogrammSDB::class -> room.planogrammDao().all.firstOrNull() as DataObjectUI
                        CustomerSDB::class -> room.customerDao().all.firstOrNull() as DataObjectUI
                        UsersSDB::class -> room.usersDao().all2.firstOrNull() as DataObjectUI
                        VacancySDB::class -> room.vacancyDao().all.firstOrNull() as DataObjectUI
                        SamplePhotoSDB::class -> room.samplePhotoDao().all.firstOrNull() as DataObjectUI
                        AddressSDB::class -> room.addressDao().all.firstOrNull() as DataObjectUI
                        SMSPlanSDB::class -> room.smsPlanDao().all.firstOrNull() as DataObjectUI
                        OrderDataSDB::class -> room.orderDataDao().all.firstOrNull() as DataObjectUI
                        DynamicAchievementSDB::class -> room.dynamicAchievementsDao().all.firstOrNull()
                            ?: DynamicAchievementSDB()
                        else -> null
                    }
                }.getOrNull()
            }

        val defaultSortingFields = defaultSortKeys
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { canUseModelField(klass, it, contextUI) }
            .filterNot { key ->
                hiddenSortKeys.any { hiddenKey ->
                    hiddenKey.equals(key, ignoreCase = true)
                }
            }
            .map { key ->
                SortingField(
                    key = key,
                    title = sample?.let { fieldTitle(it, key, contextUI) } ?: key,
                    order = if (key.equals("create_time", ignoreCase = true)
                        || (key.equals("dt", ignoreCase = true) &&
                            (klass == QuestionAnswerDB::class || klass == ChatListItem::class || klass == ChatMessageItem::class ||
                                    klass == TarListItem::class || klass == TarCommentItem::class))) -1 else 1
                )
            }

        return savedSortingFields?.let { saved ->
            val result = saved.map { savedField ->
                val defaultField = defaultSortingFields.firstOrNull { defaultField ->
                    defaultField.key?.trim()?.equals(
                        savedField.key?.trim().orEmpty(),
                        ignoreCase = true
                    ) == true
                }

                if (defaultField != null && (savedField.order != 1 && savedField.order != -1)) {
                    savedField.copy(
                        title = savedField.title ?: defaultField.title,
                        order = defaultField.order
                    )
                } else {
                    savedField
                }
            }.toMutableList()

            defaultSortingFields.forEach { defaultField ->
                val alreadyExists = result.any { savedField ->
                    savedField.key?.trim()?.equals(
                        defaultField.key?.trim().orEmpty(),
                        ignoreCase = true
                    ) == true
                }

                if (!alreadyExists) {
                    result.add(defaultField)
                }
            }

            result
        } ?: defaultSortingFields
    }

    suspend fun hasUserSorting(
        table: KClass<out DataObjectUI>,
        contextUI: ContextUI?,
        hideSortKeys: List<String>? = null,
        settingsVisitId: Long? = null
    ): Boolean {
        val settings = getSettingsUI(
            table.java,
            contextUI,
            settingsVisitId
        )

        val hiddenSortKeys = hideSortKeys
            .orEmpty()
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return settings?.sortFields?.any { sortField ->
            val key = sortField.key?.trim().orEmpty()

            key.isNotEmpty() &&
                    canUseModelField(table, key, contextUI) &&
                    (sortField.order == 1 || sortField.order == -1) &&
                    hiddenSortKeys.none { hiddenKey ->
                hiddenKey.equals(key, ignoreCase = true)
            }
        } == true
    }


    fun <T : RealmObject> getAllRealm(
        kClass: KClass<T>,
        contextUI: ContextUI?,
        typePhoto: Int?
    ): List<DataItemUI> {
        Log.e("!!!!!!TEST!!!!!!", "getAllRealm: start")
        return getAllRealmDataObjectUI(kClass).toItemUI(kClass, contextUI, typePhoto)
    }


    fun <T : RealmObject> getByRangeDateRealmDataObjectUI(
        kClass: KClass<T>,
        fieldName: String,
        startTime: Long,
        endTime: Long,
        contextUI: ContextUI?,
        typePhoto: Int?
    ): List<DataItemUI> {
        var query = RealmManager.INSTANCE.where(kClass.java)
        query = query.greaterThanOrEqualTo("CoordTime", startTime)
        query = query.and().lessThanOrEqualTo("CoordTime", endTime)
        val results = query
            .sort(fieldName, Sort.DESCENDING) // Сортировка по убыванию
            .notEqualTo("CoordX", 0.0)
            .notEqualTo("CoordY", 0.0)
            .findAllAsync()

        return RealmManager.INSTANCE.copyFromRealm(results)
            .filter { it is DataObjectUI }
            .map { it as DataObjectUI }
            .toItemUI(kClass, contextUI, typePhoto)
    }


    fun <T : RealmObject> getAllRealmDataObjectUI(kClass: KClass<T>): List<DataObjectUI> {
        Log.e("!!!!!!TEST!!!!!!", "getAllRealmDataObjectUI: start")
        when (kClass) {
            ThemeDB::class -> return ThemeRealm.getAll().map { it as DataObjectUI }
            TradeMarkDB::class -> return TradeMarkRealm.getAll().map { it as DataObjectUI }
            ImagesTypeListDB::class -> return ImagesTypeListRealm.getAll().map { it as DataObjectUI }
            UsersDB::class -> return UsersRealm.getAll().map { it as DataObjectUI }
        }

        return RealmManager.INSTANCE
            .copyFromRealm(
                RealmManager.INSTANCE
                    .where(kClass.java)
                    .findAllAsync()
            )
            .filter { it is DataObjectUI }
            .map { it as DataObjectUI }
    }

    fun <T : DataObjectUI> getAllRoom(
        kClass: KClass<T>,
        contextUI: ContextUI?,
        typePhoto: Int?
    ): List<DataItemUI> {
        return getAllRoomDataObjectUI(kClass).toItemUI(kClass, contextUI, typePhoto)
    }

    fun <T : DataObjectUI> getAllRoomDataObjectUI(kClass: KClass<T>): List<DataObjectUI> {
        val roomManager = RoomManager.SQL_DB
        return when (kClass) {
            PlanogrammSDB::class -> roomManager.planogrammDao().all
            CustomerSDB::class -> roomManager.customerDao().all
            UsersSDB::class -> roomManager.usersDao().all2
            VacancySDB::class -> roomManager.vacancyDao().all
            SamplePhotoSDB::class -> roomManager.samplePhotoDao().all
            AddressSDB::class -> roomManager.addressDao().all
            OpinionSDB::class -> roomManager.opinionDao().all
            PlanogrammVizitShowcaseSDB::class -> roomManager.planogrammVizitShowcaseDao().all
            SMSPlanSDB::class -> roomManager.smsPlanDao().all
            ErrorDB::class -> RealmManager.getAllErrorDbNotZero()
            QuestionAnswerDB::class -> roomManager.questionAnswerDao().all
            OrderDataSDB::class -> roomManager.orderDataDao().all
            WPDataPauseSDB::class -> roomManager.wpDataPauseDao().all
            SiteHintsDB::class -> RealmManager.getAllVideoLessons()
            AchievementsSDB::class -> roomManager.achievementsDao().all
            DynamicAchievementSDB::class -> roomManager.dynamicAchievementsDao().all
            else -> {
                emptyList()
            }
        }
    }

    fun <T : DataObjectUI> toItemUIList(
        kClass: KClass<T>,
        data: List<DataObjectUI>,
        contextUI: ContextUI?,
        typePhoto: Int?,
        groupingKeys: List<String> = emptyList(),
        settingsVisitId: Long? = null
    ): List<DataItemUI> {
//        Log.e("!!!!!!TEST!!!!!!","getItems: end 0?")
//        Globals.writeToMLOG("INFO","MainRepository.toItemUIList","data size: ${data.size}")
        return data.map {
//            Globals.writeToMLOG("INFO","MainRepository.toItemUIList","data.map: $it")
            it.toItemUI(
                nameUIRepository,
                getSettingsUI(kClass.java, contextUI, settingsVisitId)?.hideFields?.joinToString { "," },
                typePhoto,
                groupingKeys,
                contextUI
            )
        }
    }

    private fun <T : DataObjectUI> List<T>.toItemUI(
        kClass: KClass<*>,
        contextUI: ContextUI?,
        typePhoto: Int?
    ): List<DataItemUI> {
        Log.e("!!!!!!TEST!!!!!!", "getItems: end 1?")
//        Globals.writeToMLOG("INFO","MainRepository.toItemUI","toItemUI: $this" )
        return this.map {
            (it as DataObjectUI).toItemUI(
                nameUIRepository,
                getSettingsUI(kClass.java, contextUI)?.hideFields?.joinToString { "," },
                typePhoto,
                contextUI = contextUI
            )
        }
    }

}

fun List<BonusSDB>.getBonusText(): Pair<String, Float> {
    val baseZP = Globals.getAverageSalary()
    var result = ""
    var sumPrem = 0f
    this.forEach {
        val themeComment = ThemeRealm.getThemeById(it.themeId.toString()).comment
        val bonus = Math.round((it.percent.toFloatOrNull() ?: 0f) * baseZP)
        sumPrem += bonus
        result += "\n- $bonus грн. $themeComment"
    }
    return result to sumPrem
}

fun List<DataItemUI>.join(rightTable: List<DataItemUI>, query: String): List<DataItemUI> {
    val keyLeft = query.split(":")[0].trim().split("=")[0].trim()
    val keyRight = query.split(":")[0].trim().split("=")[1].trim()
    val expFields = query.split(":")[1].replace(" ", "").split(",")

    return this.map { itemLeftUI ->
        val joinedFields: MutableList<FieldValue> = mutableListOf()
        var itemRightUI: DataItemUI? = null
        itemLeftUI.fields.firstOrNull { it.key.equals(keyLeft, true) }?.let { fieldLeftUI ->
            itemRightUI = rightTable.firstOrNull {
                it.fields.firstOrNull {
                    it.key.equals(
                        keyRight,
                        true
                    )
                }?.value?.value == fieldLeftUI.value.value
            }
            expFields.forEach { expField ->
                itemRightUI?.fields?.firstOrNull { it.key.equals(expField, true) }
                    ?.let { fieldRightUI ->
                        joinedFields.add(
                            FieldValue(
                                "${fieldLeftUI.key}_${fieldRightUI.key}",
                                fieldRightUI.field,
                                fieldRightUI.value,
                            )
                        )
                    }
            }
        }

        val newFields = mutableListOf<FieldValue>()
        newFields.addAll(itemLeftUI.fields)
        newFields.addAll(joinedFields)

        val rawObj = mutableListOf<DataObjectUI>()
        rawObj.addAll(itemLeftUI.rawObj)
        itemRightUI?.let {
            rawObj.addAll(it.rawObj)
        }

        itemLeftUI.copy(rawObj = rawObj, fields = newFields)
    }
}

fun getDefaultImageCommentValueModifier(): MerchModifier {
    return MerchModifier(
        textColor = Color(0xFF1565C0),
        padding = Padding(top = 4.dp, bottom = 2.dp),
        maxLine = 2,
        textDecoration = TextDecoration.Underline
    )
}
