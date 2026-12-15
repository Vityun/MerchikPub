package ua.com.merchik.merchik.features.main.DBViewModels

import android.app.Application
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import io.realm.Realm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.com.merchik.merchik.Activities.Features.FeaturesActivity
import ua.com.merchik.merchik.Clock
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.ServerExchange.PhotoDownload
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy
import ua.com.merchik.merchik.Utils.TrustedTime
import ua.com.merchik.merchik.ViewHolders.Clicks
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB
import ua.com.merchik.merchik.data.Database.Room.AddressSDB
import ua.com.merchik.merchik.data.Database.Room.CustomerSDB
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.data.TestJsonUpload.PhotoFromSite.PhotoTableRequest
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.DataObjectUI
import ua.com.merchik.merchik.dataLayer.MainRepository
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.NameUIRepository
import ua.com.merchik.merchik.dataLayer.SelectedMode
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionEvent
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionIds
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.rawAs
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.CatalogPhotoLoader
import ua.com.merchik.merchik.dialogs.DialogAchievement.DialogCreateAchievement
import ua.com.merchik.merchik.dialogs.DialogAchievement.FilteringDialogDataHolder
import ua.com.merchik.merchik.dialogs.DialogData
import ua.com.merchik.merchik.dialogs.DialogData.DialogClickListener
import ua.com.merchik.merchik.dialogs.DialogFullPhotoR
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder
import ua.com.merchik.merchik.features.main.AchievementsSDBOverride
import ua.com.merchik.merchik.features.main.Main.Filters
import ua.com.merchik.merchik.features.main.Main.ItemFilter
import ua.com.merchik.merchik.features.main.Main.MainViewModel
import ua.com.merchik.merchik.features.main.Main.RangeDate
import ua.com.merchik.merchik.features.main.Main.SettingsUI
import ua.com.merchik.merchik.features.main.Main.StateUI
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.reflect.KClass

@HiltViewModel
class AchievementsSDBViewModel @Inject constructor(
    application: Application,
    repository: MainRepository,
    nameUIRepository: NameUIRepository,
    savedStateHandle: SavedStateHandle
) : MainViewModel(application, repository, nameUIRepository, savedStateHandle) {

    override val table: KClass<out DataObjectUI>
        get() = AchievementsSDB::class

    internal val isAchievementActionPicker: Boolean
        get() = contextUI == ContextUI.ACHIEVEMENT && modeUI == ModeUI.ONE_SELECT

    override val usesSharedSelection: Boolean
        get() = !isAchievementActionPicker && contextUI != ContextUI.ACHIEVEMENT_DETAILS

    private val screenArgs: AchievementScreenArgs get() = AchievementScreenArgs.fromJson(dataJson)
    private var achievementNoticeJob: Job? = null

    private val scheduledAchievementPhotoIds = ConcurrentHashMap.newKeySet<String>()
    private val achievementPhotoDownloadsInProgress = ConcurrentHashMap.newKeySet<String>()
    private val achievementPhotoDownloadFailures = ConcurrentHashMap.newKeySet<String>()
    private val _achievementPhotoLoadingIds = MutableStateFlow<Set<String>>(emptySet())
    val achievementPhotoLoadingIds: StateFlow<Set<String>> =
        _achievementPhotoLoadingIds.asStateFlow()


    override fun getDefaultSortUserFields(): List<String>? {
        return listOf(
            "dt", "addr_id", "client_id", "theme_id", "user_id", "showcase_nm", "comment_txt"
        )
    }

    override fun getDefaultHideUserFields(): List<String> =
        if (contextUI == ContextUI.ACHIEVEMENT_DETAILS) AchievementsSDBOverride.detailsHiddenByDefault
        else listOf("id", "user_id", "addr_id", "client_id", "showcase_id")

    override fun getDefaultHideFieldsForCards(): List<String> = getDefaultHideUserFields()

    private fun detailsVisibilityDefaults(items: List<DataItemUI>): Map<String, Boolean> =
        items.singleOrNull()?.rawFields.orEmpty().associate { field ->
            field.key to AchievementsSDBOverride.isDetailsFieldVisibleByDefault(field.key, field.value.rawValue)
        }

    private fun loadDetailsVisibilityOverrides(): Map<String, Boolean> {
        val settings = repository.getSettingsUI(table.java, contextUI)
        return settings?.fieldVisibilityOverrides ?: settings?.hideFields.orEmpty()
            .filter { AchievementsSDBOverride.detailsFieldTitle(it, contextUI) != null }
            .associateWith { false }
    }

    override fun resolveLoadedFieldVisibility(items: List<DataItemUI>): Map<String, Boolean> {
        if (contextUI != ContextUI.ACHIEVEMENT_DETAILS || items.isEmpty()) return emptyMap()
        val overrides = loadDetailsVisibilityOverrides()
        return detailsVisibilityDefaults(items).mapValues { (key, visible) -> overrides[key] ?: visible }
    }

    override fun settingsForSave(settings: SettingsUI, state: StateUI): SettingsUI {
        if (contextUI != ContextUI.ACHIEVEMENT_DETAILS) return settings
        return settings.copy(
            hideFields = settings.hideFields?.filter { AchievementsSDBOverride.detailsFieldTitle(it, contextUI) == null },
            fieldVisibilityOverrides = AchievementsSDBOverride.updateDetailsVisibilityOverrides(
                defaults = detailsVisibilityDefaults(state.items),
                previous = loadDetailsVisibilityOverrides(),
                edited = state.settingsItems.associate { it.key to it.isEnabled }
            )
        )
    }

    override suspend fun getItems(): List<DataItemUI> {
        return when (contextUI) {
            ContextUI.ACHIEVEMENT -> getAchievementItems()
            ContextUI.ACHIEVEMENT_FROM_CHAT -> {
                val serverId = screenArgs.achievementServerId ?: return emptyList()
                val achievement = withContext(Dispatchers.IO) {
                    RoomManager.SQL_DB.achievementsDao().getByServerId(serverId)
                }
                toAchievementItems(listOfNotNull(achievement))
            }
            ContextUI.ACHIEVEMENT_DETAILS -> {
                val localId = screenArgs.achievementLocalId ?: return emptyList()
                val achievement = withContext(Dispatchers.IO) {
                    RoomManager.SQL_DB.achievementsDao().getById(localId)
                }
                toAchievementItems(listOfNotNull(achievement))
            }
            else -> emptyList()
        }
    }

    override fun updateFilters() {
        when (contextUI) {
            ContextUI.ACHIEVEMENT_FROM_CHAT, ContextUI.ACHIEVEMENT_DETAILS -> {
                val app = getApplication<Application>()
                val title = app.getString(R.string.native_text_achievement_title)
                val subTitle = app.getString(R.string.ui_filter_not_available_edit)
                val searchText = uiState.value.filters?.searchText.orEmpty()
                filters = if (contextUI == ContextUI.ACHIEVEMENT_DETAILS) {
                    screenArgs.achievementLocalId?.let { localAchievementFilters(it, title, subTitle, searchText) }
                } else {
                    screenArgs.achievementServerId?.let { linkedAchievementFilters(it, title, subTitle, searchText) }
                } ?: Filters()
                return
            }
            ContextUI.ACHIEVEMENT -> Unit
            else -> return super.updateFilters()
        }

        val wpDataDB = getAchievementWpDataOrNull()
        if (wpDataDB == null) {
            Globals.writeToMLOG(
                "ERROR",
                "AchievementsSDBViewModel/updateFilters",
                "wpDataDB is null, dataJson=$dataJson"
            )

            updateFilters(
                Filters(
                    searchText = "",
                    items = emptyList(),
                    rangeDataByKey = RangeDate(
                        key = ACHIEVEMENT_DATE_FILTER_KEY,
                        start = rangeDataStart.value,
                        end = rangeDataEnd.value,
                        enabled = true
                    )
                )
            )
            return
        }

        val defaultStart = achievementDefaultStartDate(wpDataDB)
        val defaultEnd = achievementDefaultEndDate(wpDataDB)
        val existingFilters = uiState.value.filters ?: filters
        val existingRange = existingFilters?.rangeDataByKey
            ?.takeIf { it.key.equals(ACHIEVEMENT_DATE_FILTER_KEY, ignoreCase = true) }

        val startDate = existingRange?.start ?: defaultStart
        val endDate = existingRange?.end ?: defaultEnd
        if (rangeDataStart.value != startDate) setStartDate(startDate)
        if (rangeDataEnd.value != endDate) setEndDate(endDate)

        val existingAddressFilter = existingFilters?.items
            ?.firstOrNull { it.leftField.equals(ACHIEVEMENT_ADDRESS_FILTER_KEY, ignoreCase = true) }
        val existingClientFilter = existingFilters?.items
            ?.firstOrNull { it.leftField.equals(ACHIEVEMENT_CLIENT_FILTER_KEY, ignoreCase = true) }

        val addressRaw = wpDataDB.addr_id
            .takeIf { it > 0 }
            ?.toString()
        val clientRaw = wpDataDB.client_id
            ?.takeIf { it.isNotBlank() }

        val addressFilter = ItemFilter(
            "Адреса",
            AddressSDB::class,
            AddressSDBViewModel::class,
            ModeUI.MULTI_SELECT,
            "Адреса",
            "Оберіть адресу",
            ACHIEVEMENT_ADDRESS_FILTER_KEY,
            "id",
            existingAddressFilter?.rightValuesRaw ?: listOfNotNull(addressRaw),
            existingAddressFilter?.rightValuesUI ?: listOfNotNull(
                wpDataDB.addr_txt?.takeIf { it.isNotBlank() } ?: addressRaw
            ),
            enabled = false
        )

        val clientFilter = ItemFilter(
            "Клієнт",
            CustomerSDB::class,
            CustomerSDBViewModel::class,
            ModeUI.MULTI_SELECT,
            "Клієнт",
            "Оберіть клієнта",
            ACHIEVEMENT_CLIENT_FILTER_KEY,
            "id",
            existingClientFilter?.rightValuesRaw ?: listOfNotNull(clientRaw),
            existingClientFilter?.rightValuesUI ?: listOfNotNull(
                wpDataDB.client_txt?.takeIf { it.isNotBlank() } ?: clientRaw
            ),
            enabled = false
        )

        updateFilters(
            Filters(
                searchText = existingFilters?.searchText.orEmpty(),
                items = mutableListOf(addressFilter, clientFilter),
                rangeDataByKey = RangeDate(
                    key = ACHIEVEMENT_DATE_FILTER_KEY,
                    start = startDate,
                    end = endDate,
                    enabled = true
                ),
                selectedMode = existingFilters?.selectedMode ?: SelectedMode.ALL
            )
        )
    }

    override fun onClickAdditionalContent() {
        val owner = context ?: return
        when (contextUI) {
            ContextUI.ACHIEVEMENT_FROM_CHAT -> return showLinkedAchievementCreationNotice(owner)
            ContextUI.ACHIEVEMENT -> Unit
            else -> return super.onClickAdditionalContent()
        }
        val dialog = createAchievementDialog() ?: run {
            Toast.makeText(owner, R.string.achievement_creation_visit_not_found, Toast.LENGTH_LONG).show()
            return
        }
        dialog.show()

        val dialogData = DialogData(owner)
        dialogData.setTitle("Створення досягнення")
        dialogData.setText(
            "У разі, якщо ви покращили розташування товару клієнта на вітрині, по зрівнянню з попереднім ДОСЯГНЕННЯМ, то введіть поточне Досягнення на підставі попереднього. " +
                    "Для цього, закрийте це віконце та натисніть довгим кліком на ПОПЕРЕДНЬОМУ Досягненні.Це суттєво збільшить шанс на отримання додаткової премії."
        )
        dialogData.setClose { dialogData.dismiss() }
        dialogData.show()
    }

    fun createAchievementDialog(themeId: Int? = null): DialogCreateAchievement? {
        if (contextUI != ContextUI.ACHIEVEMENT) return null
        val owner = context ?: return null
        val wpDataDB = getAchievementWpDataOrNull() ?: return null
        return DialogCreateAchievement(owner).apply {
            setData(wpDataDB)
            setClose { dismiss() }
            setTitle("Створення нового Досягнення")
            buttonPhotoTo()
            buttonPhotoAfter()
            // setData resets the holder, so apply the initial theme afterwards.
            themeId?.let { setTheme(it) }
        }
    }

    private fun getAchievementItems(): List<DataItemUI> {
        val wpDataDB = getAchievementWpDataOrNull() ?: return emptyList()

        val dateFrom = rangeDataStart.value
            ?.atStartOfDay(ZoneId.systemDefault())
            ?.toEpochSecond()
            ?: achievementDefaultStartSeconds(wpDataDB)
        val dateTo = rangeDataEnd.value
            ?.atTime(LocalTime.MAX)
            ?.atZone(ZoneId.systemDefault())
            ?.toEpochSecond()
            ?: achievementDefaultEndSeconds(wpDataDB)

        val clientIds = selectedFilterValues(ACHIEVEMENT_CLIENT_FILTER_KEY)
        val addressIds = selectedFilterValues(ACHIEVEMENT_ADDRESS_FILTER_KEY)
            .mapNotNull { it.toIntOrNull() }

        val clientId = clientIds.singleOrNull()
        val addressId = addressIds.singleOrNull()

        val data = RoomManager.SQL_DB.achievementsDao()
            .getAchievementsListByFilters(dateFrom, dateTo, clientId, addressId, null)

        Log.e(
            "AchievementsViewModel",
            "ACHIEVEMENT: dateFrom=$dateFrom, dateTo=$dateTo, clientId=$clientId, addressId=$addressId, data=${data.size}"
        )
        return toAchievementItems(data)
    }

    private fun toAchievementItems(data: List<AchievementsSDB>): List<DataItemUI> {
        scheduleMissingAchievementPhotos(data)

        val items = repository.toItemUIList(
            AchievementsSDB::class,
            data,
            contextUI,
            null
        )
        if (isAchievementActionPicker || contextUI == ContextUI.ACHIEVEMENT_DETAILS) return items

        val selectedIds = FilteringDialogDataHolder.instance().filters?.items
            ?.firstOrNull { it.clazz == table }?.rightValuesRaw
        return items.map { it.copy(selected = selectedIds?.contains(it.rawAs<AchievementsSDB>()?.id.toString()) == true) }
    }

    fun getLoadingImageIndexes(itemUI: DataItemUI, loadingPhotoIds: Set<String>): Set<Int> {
        val achievement = itemUI.rawObj.firstOrNull { it is AchievementsSDB } as? AchievementsSDB
            ?: return emptySet()
        return achievement.loadingPhotoIndexes(loadingPhotoIds)
    }

    private fun scheduleMissingAchievementPhotos(data: List<AchievementsSDB>) {
        val photoIds = data
            .flatMap { achievement ->
                listOfNotNull(
                    achievement.imgBeforeId?.toString().normalizePhotoServerId(),
                    achievement.imgAfterId?.toString().normalizePhotoServerId()
                )
            }
            .distinct()
            .filter { scheduledAchievementPhotoIds.add(it) }

        if (photoIds.isEmpty()) return

        viewModelScope.launch(Dispatchers.IO) {
            delay(ACHIEVEMENT_PHOTO_PREFETCH_DELAY_MS)
            for (photoServerId in photoIds) {
                if (!isActive) break
                requestAchievementPhotoIfNeeded(photoServerId)
                delay(ACHIEVEMENT_PHOTO_PREFETCH_STEP_DELAY_MS)
            }
        }
    }

    private fun requestAchievementPhotoIfNeeded(rawPhotoServerId: String?) {
        val photoServerId = rawPhotoServerId.normalizePhotoServerId() ?: return
        if (achievementPhotoDownloadFailures.contains(photoServerId)) return

        val localPhoto = getLocalStackPhotoByServerId(photoServerId)
        if (localPhoto?.hasFullLocalPhotoFile() == true) return
        if (!achievementPhotoDownloadsInProgress.add(photoServerId)) return
        updateAchievementPhotoLoadingState()

        scheduleAchievementPhotoDownloadTimeout(photoServerId)

        if (localPhoto != null) {
            if (localPhoto.getPhotoServerURL().isNullOrBlank()) {
                finishAchievementPhotoDownload(
                    photoServerId = photoServerId,
                    success = false,
                    error = "StackPhotoDB exists without photoServerURL"
                )
            } else {
                downloadAchievementPhotoFile(photoServerId, localPhoto)
            }
        } else {
            downloadAchievementPhotoInfoById(photoServerId)
        }
    }

    private fun downloadAchievementPhotoInfoById(photoServerId: String) {
        val request = PhotoTableRequest().apply {
            mod = "images_view"
            act = "list_image"
            nolimit = "1"
            id_list = photoServerId
        }
        val requestJson = Gson().toJson(request)
        Globals.writeToMLOG(
            "INFO",
            "AchievementsSDBViewModel/downloadAchievementPhotoInfoById/request",
            "photoServerId=$photoServerId, request=$requestJson"
        )

        PhotoDownload().getPhotoInfoAndSaveItToDB(
            request,
            object : Clicks.clickObjectAndStatus<StackPhotoDB> {
                override fun onSuccess(data: StackPhotoDB) {
                    Globals.writeToMLOG(
                        "INFO",
                        "AchievementsSDBViewModel/downloadAchievementPhotoInfoById/response",
                        "photoServerId=$photoServerId, stackPhoto=${Gson().toJson(data)}"
                    )
                    if (data.getPhotoServerURL().isNullOrBlank()) {
                        finishAchievementPhotoDownload(
                            photoServerId = photoServerId,
                            success = false,
                            error = "images_view.list_image returned empty photoServerURL"
                        )
                    } else {
                        downloadAchievementPhotoFile(photoServerId, data)
                    }
                }

                override fun onFailure(error: String) {
                    Globals.writeToMLOG(
                        "ERROR",
                        "AchievementsSDBViewModel/downloadAchievementPhotoInfoById/response",
                        "photoServerId=$photoServerId, request=$requestJson, error=$error"
                    )
                    finishAchievementPhotoDownload(photoServerId, success = false, error = error)
                }
            }
        )
    }

    private fun downloadAchievementPhotoFile(photoServerId: String, stackPhotoDB: StackPhotoDB) {
        PhotoDownload().downloadPhoto(
            true,
            stackPhotoDB,
            ACHIEVEMENT_PHOTO_FOLDER,
            object : PhotoDownload.downloadPhotoInterface {
                override fun onSuccess(data: StackPhotoDB) {
                    finishAchievementPhotoDownload(photoServerId, success = true)
                }

                override fun onFailure(s: String) {
                    finishAchievementPhotoDownload(photoServerId, success = false, error = s)
                }
            }
        )
    }

    private fun finishAchievementPhotoDownload(
        photoServerId: String,
        success: Boolean,
        error: String? = null
    ) {
        viewModelScope.launch(Dispatchers.Main) {
            achievementPhotoDownloadsInProgress.remove(photoServerId)
            if (success) {
                achievementPhotoDownloadFailures.remove(photoServerId)
            } else {
                achievementPhotoDownloadFailures.add(photoServerId)
                Globals.writeToMLOG(
                    "ERROR",
                    "AchievementsSDBViewModel/downloadAchievementPhoto",
                    "photoServerId=$photoServerId, error=$error"
                )
            }
            updateAchievementPhotoLoadingState()
            if (success) updateContent()
        }
    }

    private fun scheduleAchievementPhotoDownloadTimeout(photoServerId: String) {
        viewModelScope.launch {
            delay(ACHIEVEMENT_PHOTO_DOWNLOAD_TIMEOUT_MS)
            if (achievementPhotoDownloadsInProgress.remove(photoServerId)) {
                achievementPhotoDownloadFailures.add(photoServerId)
                updateAchievementPhotoLoadingState()
                Globals.writeToMLOG(
                    "ERROR",
                    "AchievementsSDBViewModel/downloadAchievementPhoto",
                    "photoServerId=$photoServerId, error=timeout"
                )
            }
        }
    }

    private fun updateAchievementPhotoLoadingState() {
        _achievementPhotoLoadingIds.value = achievementPhotoDownloadsInProgress.toSet()
    }

    private fun getLocalStackPhotoByServerId(photoServerId: String): StackPhotoDB? {
        return runCatching {
            val realm = Realm.getDefaultInstance()
            try {
                realm.where(StackPhotoDB::class.java)
                    .equalTo("photoServerId", photoServerId)
                    .findFirst()
                    ?.let { realm.copyFromRealm(it) }
            } finally {
                realm.close()
            }
        }.onFailure { error ->
            Globals.writeToMLOG(
                "ERROR",
                "AchievementsSDBViewModel/getLocalStackPhotoByServerId",
                "photoServerId=$photoServerId, error=$error"
            )
        }.getOrNull()
    }

    private fun AchievementsSDB.loadingPhotoIndexes(loadingPhotoIds: Set<String>): Set<Int> {
        val indexes = mutableSetOf<Int>()
        imgBeforeId?.toString().normalizePhotoServerId()
            ?.takeIf { it in loadingPhotoIds }
            ?.let { indexes.add(0) }
        imgAfterId?.toString().normalizePhotoServerId()
            ?.takeIf { it in loadingPhotoIds }
            ?.let { indexes.add(1) }
        return indexes
    }

    private fun StackPhotoDB.hasFullLocalPhotoFile(): Boolean {
        val photoPath = getPhoto_num()
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "0" && !it.equals("null", ignoreCase = true) }
            ?: return false

        val isFullPhoto = getPhoto_size()?.equals("Full", ignoreCase = true) == true ||
                photoPath.contains("_Full", ignoreCase = true)

        return isFullPhoto && File(photoPath).exists()
    }

    private fun String?.normalizePhotoServerId(): String? {
        return this
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it != "0" && !it.equals("null", ignoreCase = true) }
    }

    override fun onClickItemImage(clickedDataItemUI: DataItemUI, context: Context, index: Int) {
        val ref = clickedDataItemUI.rawAs<AchievementsSDB>()?.photoForPreview(index) ?: return
        val preview = ref.serverId?.let(::getLocalStackPhotoByServerId)
            ?: ref.hash?.let(RealmManager::getPhotoByHash)
        val serverId = ref.serverId ?: preview?.photoServerId?.takeIf(PhotoEvidencePolicy::hasServerPhotoId)
        if (serverId == null && !CatalogPhotoLoader.usable(preview?.photo_num)) {
            Toast.makeText(context, "Фото недоступне", Toast.LENGTH_SHORT).show()
            return
        }

        DialogFullPhotoR(context).apply {
            hideCamera()
            hideComment()
            setClose { dismiss() }
            if (serverId == null || preview?.hasFullLocalPhotoFile() == true) setPhoto(preview)
            else setCatalogPhotoWithDownload(preview, serverId)
            show()
        }
    }

    override fun onClickItem(itemUI: DataItemUI, context: Context) {
        when {
            contextUI == ContextUI.ACHIEVEMENT_FROM_CHAT -> showLinkedAchievementCreationNotice(context)
            contextUI == ContextUI.ACHIEVEMENT_DETAILS -> Unit
            isAchievementActionPicker -> showAchievementMenu(itemUI)
            else -> improveAchievement(itemUI, context)
        }
    }

    override fun shouldOpenContextMenuOnCardClick(): Boolean = isAchievementActionPicker

    override fun onLongClickItem(itemUI: DataItemUI, context: Context) {
        if (isAchievementActionPicker) showAchievementMenu(itemUI)
    }

    override fun onLongClickItems(items: List<DataItemUI>, context: Context, clickedItem: DataItemUI) {
        onLongClickItem(clickedItem, context)
    }

    private fun showAchievementMenu(item: DataItemUI) {
        val state = uiState.value
        showContextMenu(AchievementMenus.forItem(
            item = item,
            grouped = state.groupingFields.any { !it.key.isNullOrBlank() },
            hasSelection = state.items.any { it.selected }
        ))
    }

    override fun onContextMenuAction(event: ContextMenuActionEvent) {
        if (!isAchievementActionPicker) return
        val item = event.payload.firstItem
        when (event.actionId) {
            ContextMenuActionIds.OPEN -> context?.let { openAchievementDetails(item, it) }
            AchievementMenus.CREATE -> onClickAdditionalContent()
            AchievementMenus.IMPROVE -> context?.let { improveAchievement(item, it) }
            ContextMenuActionIds.MARK, ContextMenuActionIds.UNMARK ->
                updateItemSelect(event.actionId == ContextMenuActionIds.MARK, item)
            ContextMenuActionIds.UNMARK_ALL -> updateItemsSelect(
                ids = uiState.value.items.filter { it.selected }.map { it.stableId }, checked = false
            )
            ContextMenuActionIds.LIST_SETTINGS -> openSortingDialog()
            ContextMenuActionIds.COLLAPSE_LIST -> collapseAllDecks()
            ContextMenuActionIds.EXPAND_LIST -> expandAllDecks()
            ContextMenuActionIds.CLOSE -> hideContextMenu()
            else -> super.onContextMenuAction(event)
        }
    }

    private fun openAchievementDetails(item: DataItemUI, owner: Context) {
        val localId = item.rawAs<AchievementsSDB>()?.id?.takeIf { it > 0 } ?: return
        owner.startActivity(Intent(owner, FeaturesActivity::class.java).apply {
            putExtra("viewModel", AchievementsSDBViewModel::class.java.canonicalName)
            putExtra("contextUI", ContextUI.ACHIEVEMENT_DETAILS.name)
            putExtra("modeUI", ModeUI.DEFAULT.name)
            putExtra("title", owner.getString(R.string.native_text_achievement_title))
            putExtra("dataJson", AchievementScreenArgs(achievementLocalId = localId).toJson())
        })
    }

    private fun improveAchievement(item: DataItemUI, owner: Context) {
        val visit = getAchievementWpDataOrNull() ?: return
        val achievement = item.rawAs<AchievementsSDB>() ?: return
        val previousPhoto = RealmManager.getPhotoByPhotoId(achievement.imgAfterId.toString()) ?: return
        DialogCreateAchievement(owner).apply {
            setData(visit)
            setClose { dismiss() }
            setTitle("Створення Досягнення на основі створеного")
            setPhotoDo(previousPhoto)
            buttonPhotoAfter()
        }.show()
    }

    private fun showLinkedAchievementCreationNotice(context: Context) {
        if (achievementNoticeJob?.isActive == true) return
        val activity = Globals.unwrap(context)
        val serverId = screenArgs.achievementServerId
        val item = uiState.value.items.firstOrNull { it.rawAs<AchievementsSDB>()?.serverId == serverId }
        val achievement = item?.rawAs<AchievementsSDB>()
        val client = item?.achievementFieldText("client_id") ?: achievement?.spiskliNm?.takeIf { it.isNotBlank() }
        val address = item?.achievementFieldText("addr_id") ?: achievement?.adresaAddr?.takeIf { it.isNotBlank() }
        val message = if (client != null && address != null) {
            context.getString(R.string.achievement_chat_creation_next_visit_details, client, address)
        } else {
            context.getString(R.string.achievement_chat_creation_next_visit)
        }
        val userId = Globals.getCurrentUserId()
        achievementNoticeJob = viewModelScope.launch {
            val nextVisit = try {
                achievement?.let { withContext(Dispatchers.IO) { findNextVisit(it, userId) } }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Globals.writeToMLOG("ERROR", "AchievementsSDBViewModel/findNextVisit", error.toString())
                null
            }
            if (activity.isFinishing || activity.isDestroyed || Globals.getCurrentUserId() != userId) return@launch

            val dialog = MessageDialogBuilder(activity)
                .setTitle(context.getString(R.string.native_text_achievement_title))
                .setMessage(message)
            if (nextVisit != null) {
                dialog.setOnConfirmAction(context.getString(R.string.achievement_chat_open_next_visit)) {
                    openDetailedReport(nextVisit.id, nextVisit.code_dad2)
                }.setOnCancelAction { }
            } else {
                dialog.setOnConfirmAction("OK") { }
            }
            dialog.show()
        }
    }

    private fun DataItemUI.achievementFieldText(key: String): String? =
        rawFields.firstOrNull { it.key == key }?.value?.value?.takeIf { it.isNotBlank() }

    private fun findNextVisit(achievement: AchievementsSDB, userId: Int): WpDataDB? {
        val clientId = achievement.clientId?.takeIf { it.isNotBlank() } ?: return null
        val addressId = achievement.addrId?.takeIf { it > 0 } ?: return null
        if (userId <= 0) return null
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochSecond(TrustedTime.nowServerSecOrLocalSec()).atZone(zone).toLocalDate()
        return Realm.getDefaultInstance().use { realm ->
            val origin = achievement.codeDad2?.takeIf { it > 0 }?.let { dad2 ->
                realm.where(WpDataDB::class.java).equalTo("code_dad2", dad2).findFirst()
            }
            val visits = realm.where(WpDataDB::class.java)
                .equalTo("user_id", userId)
                .equalTo("client_id", clientId)
                .equalTo("addr_id", addressId)
                .greaterThanOrEqualTo("dt", Date.from(today.atStartOfDay(zone).toInstant()))
                .findAll()
            nextVisitForAchievement(visits, achievement, origin, userId, today, zone)
                ?.let { realm.copyFromRealm(it) }
        }
    }

    override fun onSelectedItemsUI(itemsUI: List<DataItemUI>) {
        if (isAchievementActionPicker) {
            itemsUI.singleOrNull()?.let { showContextMenu(AchievementMenus.forActions(it)) }
            return
        }
        if (contextUI == ContextUI.ACHIEVEMENT_FROM_CHAT || contextUI == ContextUI.ACHIEVEMENT_DETAILS) return
        FilteringDialogDataHolder.instance().filters.apply {
            this?.let { filters ->
                filters.items = filters.items.map { itemFilter ->
                    if (itemFilter.clazz == table) {
                        val rightValuesRaw = mutableListOf<String>()
                        val rightValuesUI = mutableListOf<String>()
                        itemsUI.forEach {
                            (it.rawObj.firstOrNull() as? AchievementsSDB)?.let { achievement ->
                                achievement.id?.toString()?.let { id ->
                                    rightValuesRaw.add(id)
                                    rightValuesUI.add(
                                        achievement.commentTxt
                                            ?.takeIf { comment -> comment.isNotBlank() }
                                            ?: id
                                    )
                                }
                            }
                        }
                        itemFilter.copy(
                            rightValuesRaw = rightValuesRaw,
                            rightValuesUI = rightValuesUI
                        )
                    } else {
                        itemFilter
                    }
                }
            }
        }
    }

    private fun getAchievementWpDataOrNull(): WpDataDB? {
        val codeDad2 = screenArgs.visitDad2 ?: return null
        return runCatching {
            RealmManager.getWorkPlanRowByCodeDad2(codeDad2)?.let { RealmManager.INSTANCE.copyFromRealm(it) }
        }.onFailure { error ->
            Globals.writeToMLOG(
                "ERROR",
                "AchievementsSDBViewModel/getAchievementWpDataOrNull",
                "codeDad2=$codeDad2, error=$error"
            )
        }.getOrNull()
    }

    private fun selectedFilterValues(leftField: String): List<String> {
        val currentFilters = uiState.value.filters ?: filters
        return currentFilters
            ?.items
            ?.firstOrNull { it.leftField.equals(leftField, ignoreCase = true) }
            ?.rightValuesRaw
            ?.mapNotNull { it?.takeIf { value -> value.isNotBlank() } }
            .orEmpty()
    }

    private fun achievementDefaultStartSeconds(wpDataDB: WpDataDB): Long {
        return Clock.getDatePeriodLong(visitMillis(wpDataDB), -41) / 1000
    }

    private fun achievementDefaultEndSeconds(wpDataDB: WpDataDB): Long {
        return Clock.getDatePeriodLong(visitMillis(wpDataDB), 3) / 1000
    }

    private fun achievementDefaultStartDate(wpDataDB: WpDataDB): LocalDate {
        return achievementDefaultStartSeconds(wpDataDB).toLocalDateFromSeconds()
    }

    private fun achievementDefaultEndDate(wpDataDB: WpDataDB): LocalDate {
        return achievementDefaultEndSeconds(wpDataDB).toLocalDateFromSeconds()
    }

    private fun Long.toLocalDateFromSeconds(): LocalDate {
        return Instant.ofEpochSecond(this)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
    }

    private fun visitMillis(wpDataDB: WpDataDB): Long {
        return wpDataDB.dt?.time ?: System.currentTimeMillis()
    }

    companion object {
        private const val ACHIEVEMENT_DATE_FILTER_KEY = "dt_ut"
        private const val ACHIEVEMENT_ADDRESS_FILTER_KEY = "addr_id"
        private const val ACHIEVEMENT_CLIENT_FILTER_KEY = "client_id"
        private const val ACHIEVEMENT_PHOTO_FOLDER = "/Achievements"
        private const val ACHIEVEMENT_PHOTO_DOWNLOAD_TIMEOUT_MS = 45_000L
        private const val ACHIEVEMENT_PHOTO_PREFETCH_DELAY_MS = 350L
        private const val ACHIEVEMENT_PHOTO_PREFETCH_STEP_DELAY_MS = 80L
    }
}

internal data class AchievementPhotoRef(val serverId: String?, val hash: String?)

internal fun AchievementsSDB.photoForPreview(index: Int): AchievementPhotoRef? {
    val (id, hash) = when (index) {
        0 -> imgBeforeId to img_before_hash
        1 -> imgAfterId to img_after_hash
        else -> return null
    }
    return AchievementPhotoRef(
        id?.takeIf { it > 0 }?.toString(),
        hash?.trim()?.takeIf(PhotoEvidencePolicy::isUsableHash)
    )
}

internal fun linkedAchievementFilters(
    serverId: Int,
    title: String,
    subTitle: String,
    searchText: String
): Filters = singleAchievementFilters("ID", serverId, title, subTitle, searchText)

internal fun localAchievementFilters(
    localId: Int,
    title: String,
    subTitle: String,
    searchText: String
): Filters = singleAchievementFilters("id", localId, title, subTitle, searchText)

private fun singleAchievementFilters(
    key: String,
    id: Int,
    title: String,
    subTitle: String,
    searchText: String
): Filters {
    val rawId = id.toString()
    return Filters(
        subTitle = subTitle,
        searchText = searchText,
        items = listOf(ItemFilter(
            title = title,
            clazz = AchievementsSDB::class,
            modeUI = ModeUI.ONE_SELECT,
            titleContext = title,
            subTitleContext = subTitle,
            leftField = key,
            rightField = key,
            rightValuesRaw = listOf(rawId),
            rightValuesUI = listOf(rawId),
            enabled = false
        ))
    )
}
