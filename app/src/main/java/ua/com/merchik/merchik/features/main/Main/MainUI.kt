package ua.com.merchik.merchik.features.main.Main

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.rememberAsyncImagePainter
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import ua.com.merchik.merchik.dialogs.CatalogPhotoLoader
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import ua.com.merchik.merchik.features.main.DBViewModels.StackPhotoDBViewModel
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.nanihadesuka.compose.LazyColumnScrollbar
import my.nanihadesuka.compose.ScrollbarSettings
import rememberDialogCloseController
import ua.com.merchik.merchik.Activities.CronchikViewModel
import ua.com.merchik.merchik.Activities.DetailedReportActivity.DetailedReportActivity
import ua.com.merchik.merchik.Activities.WorkPlanActivity.feature.helpers.ScrollDataHolder
import ua.com.merchik.merchik.Clock
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Utils.CustomString
import ua.com.merchik.merchik.Utils.observeInternetState
import ua.com.merchik.merchik.data.Database.Room.OrderDataSDB
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammVizitShowcaseSDB
import ua.com.merchik.merchik.data.Database.Room.SamplePhotoSDB
import ua.com.merchik.merchik.data.QuestionAnswerDB
import ua.com.merchik.merchik.data.RealmModels.AdditionalRequirementsMarkDB
import ua.com.merchik.merchik.data.RealmModels.ThemeDB
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.DataObjectUI
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.SelectedMode
import ua.com.merchik.merchik.dataLayer.common.ServerIssueScenario
import ua.com.merchik.merchik.dataLayer.common.rememberImeVisible
import ua.com.merchik.merchik.dataLayer.getCommentsForImageKeys
import ua.com.merchik.merchik.dataLayer.model.ClickTextAction
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.IMAGE_DISPLAY_MODE_SETTINGS_KEY
import ua.com.merchik.merchik.dataLayer.model.ImageDisplayMode
import ua.com.merchik.merchik.dataLayer.model.SettingsItemUI
import ua.com.merchik.merchik.dataLayer.model.rawAs
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.Activities.DetailedReportActivity.DetailedReportTovar.TovarRequisites
import ua.com.merchik.merchik.dialogs.DialogAchievement.FilteringDialogDataHolder
import ua.com.merchik.merchik.dialogs.DialogData
import ua.com.merchik.merchik.dialogs.features.LoadingDialogWithPercent
import ua.com.merchik.merchik.dialogs.features.dialogLoading.DialogDismissedListener
import ua.com.merchik.merchik.dialogs.features.dialogLoading.ProgressViewModel
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialogChoice
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialogSingleChoice
import ua.com.merchik.merchik.dialogs.features.indicator.LineSpinFadeLoaderIndicator
import ua.com.merchik.merchik.features.main.DBViewModels.AddressSDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.AchievementsSDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.AkciyaPresence
import ua.com.merchik.merchik.features.main.DBViewModels.CustomAditionalAddressSelectionHolder
import ua.com.merchik.merchik.features.main.DBViewModels.CustomAditionalOrderSelectionHolder
import ua.com.merchik.merchik.features.main.DBViewModels.OptionsDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.ChatSDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.TarHomeViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.TarCommentsViewModel
import ua.com.merchik.merchik.features.main.tar.TarAddCommentItem
import ua.com.merchik.merchik.features.main.DBViewModels.OrderDataSDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.SamplePhotoSDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.TovarDBViewModel
import ua.com.merchik.merchik.features.main.componentsUI.CustomAditionalDialog
import ua.com.merchik.merchik.features.main.componentsUI.CustomAditionalDialogButton
import ua.com.merchik.merchik.features.main.componentsUI.CustomAditionalWorkForm
import ua.com.merchik.merchik.features.main.componentsUI.ImageButton
import ua.com.merchik.merchik.features.main.componentsUI.ImageWithText
import ua.com.merchik.merchik.features.main.componentsUI.QuestionAnswerDialog
import ua.com.merchik.merchik.features.main.componentsUI.QuestionAnswerDialogUiState
import ua.com.merchik.merchik.features.main.componentsUI.ROUND_CHECKBOX_SIZE
import ua.com.merchik.merchik.features.main.componentsUI.RoundCheckbox
import ua.com.merchik.merchik.features.main.componentsUI.TextFieldInputRounded
import ua.com.merchik.merchik.features.main.componentsUI.TextInStrokeCircle
import ua.com.merchik.merchik.features.main.componentsUI.Tooltip
import ua.com.merchik.merchik.features.main.order.OrderDataPreloadRepository
import ua.com.merchik.merchik.features.maps.presentation.main.MapsDialog
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt


private val LocalProductCodePhotoTitle = staticCompositionLocalOf { "Фото остатков товара" }
private val LocalProductCodePhotoCounts = compositionLocalOf<Map<String, Int>> { emptyMap() }
private val LocalProductCodePhotoVisible = compositionLocalOf { true }
private val LocalReportPhotos = compositionLocalOf { false }

@SuppressLint("StateFlowValueCalledInComposition")
@OptIn(ExperimentalFoundationApi::class)
@RequiresApi(Build.VERSION_CODES.N)
@Composable
fun MainUI(modifier: Modifier, viewModel: MainViewModel, context: Context) {
    val photoTitle = if (viewModel.contextUI == ContextUI.TOVAR_FROM_OPTION_175121)
        remember { TovarRequisites.promotionPhotoTitle() } else LocalProductCodePhotoTitle.current
    val photoCounts = if (viewModel is TovarDBViewModel && viewModel.isVisitProductEditor) {
        val counts by viewModel.productPhotoCounts.collectAsState()
        val owner = LocalLifecycleOwner.current
        DisposableEffect(viewModel, owner, viewModel.dataJson, viewModel.contextUI) {
            // Covers both the visit tab and the product correction window, including nested photo screens.
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshProductPhotoCounts()
            }
            owner.lifecycle.addObserver(observer)
            onDispose { owner.lifecycle.removeObserver(observer) }
        }
        counts
    } else emptyMap()
    val transfer = (viewModel as? TovarDBViewModel)?.productTransfer()
    CompositionLocalProvider(
        LocalReportPhotos provides (viewModel is StackPhotoDBViewModel),
        LocalCatalogImageMenuOwner provides viewModel,
        LocalProductTransfer provides transfer,
        LocalProductCodePhotoTitle provides photoTitle,
        LocalProductCodePhotoCounts provides photoCounts,
        LocalProductCodePhotoVisible provides (viewModel !is TovarDBViewModel || viewModel.showProductCodePhoto)
    ) {
        InlinePriceEditorHost(viewModel, context) { MainUIContent(modifier, viewModel, context) }
        if (transfer != null) FutureVisitProductEditDialog(transfer)
    }
}

@SuppressLint("StateFlowValueCalledInComposition")
@OptIn(ExperimentalFoundationApi::class)
@RequiresApi(Build.VERSION_CODES.N)
@Composable
private fun MainUIContent(modifier: Modifier, viewModel: MainViewModel, context: Context) {

    val optionsViewModel = (viewModel as? OptionsDBViewModel)
        ?.takeIf { it.contextUI == ContextUI.OPTIONS_IN_CONTAINER }

    var showQuestionAnswerDialog by rememberSaveable(viewModel.dataJson) { mutableStateOf(false) }
    var showCustomAditionalConfirmDialog by remember { mutableStateOf(false) }
    var showCustomAditionalDialog by remember { mutableStateOf(false) }
    var customAditionalDate by remember { mutableStateOf("") }
    var customAditionalDateYmd by remember { mutableStateOf("") }
    var customAditionalExecutorFirm by remember { mutableStateOf("") }
    var customAditionalCustomer by remember { mutableStateOf("") }
    var customAditionalAddress by remember { mutableStateOf("") }
    var customAditionalAddressId by remember { mutableStateOf("") }
    var customAditionalOrder by remember { mutableStateOf("") }
    var customAditionalOrderId by remember { mutableStateOf("") }
    var customAditionalSubmitDialogState by remember {
        mutableStateOf<CustomAditionalSubmitDialogState?>(null)
    }
    var customAditionalSubmitInProgress by remember { mutableStateOf(false) }


    val uiInstanceId = remember { System.identityHashCode(Any()) }
    Log.e("MAIN_UI", "compose instance = $uiInstanceId")
    val uiState by viewModel.uiState.collectAsState()
    val rangeDataStart by viewModel.rangeDataStart.collectAsState()
    val rangeDataEnd by viewModel.rangeDataEnd.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val productCodeEditorState by viewModel.productCodeEditorState.collectAsState()

    val isActiveFiltered = remember(uiState.filters, rangeDataStart, rangeDataEnd, viewModel.contextUI) {
        val filters = uiState.filters
        filters?.searchText?.trim()?.isNotEmpty() == true ||
                filters?.items?.any {
                    it.rightValuesRaw.isNotEmpty() ||
                        (viewModel.contextUI == ContextUI.CHATS_IN_CONTAINER && it.selectedChoice != null)
                } == true ||
                (filters?.rangeDataByKey != null && (rangeDataStart != null || rangeDataEnd != null))
    }

    val isActiveSorted = remember(uiState.sortingFields) {
        uiState.sortingFields.any {
            it.key?.isNotBlank() == true && (it.order == 1 || it.order == -1)
        }
    }

    val isActiveGrouped = remember(uiState.groupingFields) {
        uiState.groupingFields.any { it.key?.isNotBlank() == true }
    }

    val isImageDisplayModeToolbarContext = remember(viewModel.contextUI) {
        viewModel.contextUI.isImageDisplayModeToolbarContext()
    }

    val showImageDisplayModeButton =
        remember(isImageDisplayModeToolbarContext, uiState.settingsItems) {
            isImageDisplayModeToolbarContext && uiState.settingsItems.canUseImageDisplayMode()
        }

    var showAdditionalContent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val noDataText = "(нет данных)"
        val currentUserData = withContext(Dispatchers.IO) {
            runCatching {
                val db = RoomManager.SQL_DB
                val user = db
                    .usersDao()
                    .getById(Globals.getCurrentUserId())
                val executorFirm = user
                    ?.clientId
                    ?.takeIf { it.isNotBlank() }
                    ?.let { clientId ->
                        db
                            .customerDao()
                            ?.getById(clientId)
                            ?.nm
                    }
                    ?.takeIf { it.isNotBlank() }
                    ?: noDataText

                val customer = user
                    ?.fio
                    ?.takeIf { it.isNotBlank() }
                    ?: noDataText

                executorFirm to customer
            }.getOrDefault(noDataText to noDataText)
        }
        customAditionalExecutorFirm = currentUserData.first
        customAditionalCustomer = currentUserData.second
    }

    var showSettingsDialog by remember { mutableStateOf(false) }
    val settingPulse = rememberPulseController()
    var settingsBtnRect by remember { mutableStateOf<Rect?>(null) }

    var showSortingDialog by remember { mutableStateOf(false) }
    val sortingPulse = rememberPulseController()
    var sortingBtnRect by remember { mutableStateOf<Rect?>(null) }

    var showFilteringDialog by remember { mutableStateOf(false) }
    val filterPulse = rememberPulseController()
    var filterBtnRect by remember { mutableStateOf<Rect?>(null) }

    var showToolTipDialog by remember { mutableStateOf(false) }

    var showAditionalWorkDialog by remember { mutableStateOf(false) }

    var showMapsDialog by remember { mutableStateOf(false) }
    val mapsPulse = rememberPulseController()
    var mapsBtnRect by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(viewModel.openMapsOnStart, mapsBtnRect, uiState.lastUpdate) {
        if (viewModel.openMapsOnStart && mapsBtnRect != null && uiState.lastUpdate != 0L) {
            delay(80)
            showMapsDialog = true
            viewModel.openMapsOnStart = false
        }
    }

//    var showMessageDialog by remember { mutableStateOf<MessageDialogData?>(null) }

    var showEmptyDataDialogLocal by remember { mutableStateOf(false) }
    val showEmptyDataDialog by viewModel.showEmptyDataDialog.collectAsState()
    var showSortingDataDialogLocal by remember { mutableStateOf(false) }
    var filtredElementAnimation by remember { mutableStateOf(false) }
    val showActivityFilter by viewModel.showActivityFilter.collectAsState()

    val offsetSizeFont by viewModel.offsetSizeFonts.collectAsState()

    var maxLinesSubTitle by remember(viewModel.contextUI) {
        mutableStateOf(if (viewModel is TovarDBViewModel && viewModel.isOptionCorrection) 99 else 1)
    }

    val listState = rememberLazyListState()

    val showKostilDialog by viewModel.kostilDialog.collectAsState()

    var showSavedMessage by remember { mutableStateOf(false) }
    var validationErrorMessage by remember { mutableStateOf<String?>(null) }

    var repeatComplaintDialogState by remember {
        mutableStateOf<RepeatComplaintDialogState?>(null)
    }

    val activity = context as ComponentActivity
    val shouldShow = activity.intent
        ?.getBooleanExtra("showWPDataWithFilters", false) == true
    LaunchedEffect(Unit) {
        if (!shouldShow) {
            ScrollDataHolder.instance().init()
        }
    }

    LaunchedEffect(shouldShow, showActivityFilter) {
        if (shouldShow) {
            if (showActivityFilter) {
                showSortingDataDialogLocal = true
            }
            val updated =
                (uiState.filters ?: Filters()).copy(selectedMode = SelectedMode.ONLY_SELECTED)
            viewModel.updateFilters(updated)
            FilteringDialogDataHolder.instance().filters = updated
        }
    }


    // Каждый раз, когда обновляется контент (lastUpdate меняется) — прыгаем в начало
    LaunchedEffect(uiState.lastUpdate) {
        if (viewModel.contextUI != ContextUI.ADD_REQUIREMENTS_FROM_OPTIONS && optionsViewModel == null &&
            viewModel !is ChatSDBViewModel && viewModel !is TarHomeViewModel &&
            viewModel !is TarCommentsViewModel)
            listState.scrollToItem(0)
    }

    val mapsCloseController = rememberDialogCloseController()

    rememberContextMenuHost(
        viewModel = viewModel,
        onOpenSortingDialog = { showSortingDialog = true },
        onOpenAdditionalWorkDialog = { showAditionalWorkDialog = true }
//        closeMapsDialogAnimated = { mapsCloseController.close() }
    )

    var searchFocused by remember { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current

    val imeVisible by rememberImeVisible()

//        ## проверим, как будет работать без него
    val dataItemsUI_ by viewModel.dataItems.collectAsState()
    val groupsUI by viewModel.groups.collectAsState()

    var flying by remember { mutableStateOf<Flying<DataItemUI>?>(null) }
    // === 2) Новый режим: призрак для перетаскивания + сжатие при отпускании ===
    var dragging by remember { mutableStateOf<Dragging<DataItemUI>?>(null) }
    var shrinking by remember { mutableStateOf<Shrinking<DataItemUI>?>(null) }

    // Какой элемент скрываем в списке (во время полёта)
    var disappearingKey by remember { mutableStateOf<Any?>(null) }

    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    // Лаунчер на результат
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val selectedOrder = CustomAditionalOrderSelectionHolder.consume()
        val selectedAddress = CustomAditionalAddressSelectionHolder.consume()

        if (result.resultCode == Activity.RESULT_OK) {
            selectedOrder?.let { selection ->
                customAditionalOrderId = selection.id.orEmpty()
                customAditionalOrder = selection.name
                    ?.takeIf { it.isNotBlank() }
                    ?: selection.id.orEmpty()
            }
            selectedAddress?.let { selection ->
                customAditionalAddressId = selection.id.orEmpty()
                customAditionalAddress = selection.name
                    ?.takeIf { it.isNotBlank() }
                    ?: selection.id.orEmpty()
            }
            viewModel.updateContent()
        }
    }

    var pendingId by remember { mutableStateOf<Long?>(null) }

    // Ловим запросы скролла и кладём «ожидание» в локальный стейт
    LaunchedEffect(Unit) {
        viewModel.scrollToHash.collectLatest { h -> pendingId = h }
    }

    // сколько элементов сверху не из основного списка (хедеры/stickyHeader и т.п.)
    val headerCount = if (viewModel is TarCommentsViewModel) 1 else 0
    // хотим зазор сверху после скролла
    val topOffsetPx = -with(LocalDensity.current) { 38.dp.roundToPx() }

    // На кнопку Back тоже корректно сворачиваем
    BackHandler(enabled = searchFocused) {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
    }

    // как только клавиатура скрылась — снимаем фокус → панель схлопнется
//    LaunchedEffect(imeVisible) {
//        if (!imeVisible && searchFocused) {
//            focusManager.clearFocus(force = true)
//        }
//    }

    viewModel.launcher = launcher

    // Карта stableId -> LayoutCoordinates (MutableStateMap чтобы изменения триггерили recomposition при необходимости)
    val coordsMap = remember { mutableStateMapOf<Long, LayoutCoordinates>() }

    // Состояние летающей копии (null = нет анимации)
//    var flying by remember { mutableStateOf<Flying?>(null) }

    // Слушаем запросы на полёт от ViewModel
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Collect fly requests from ViewModel
            viewModel.flyRequests.collect { stableId ->
                // Найти координаты по stableId
                val coords = coordsMap[stableId]
                coords?.let { c ->
                    if (c.isAttached) {
                        // получаем позицию и размер
                        val pos = coords.positionInRoot()
                        val size = coords.size

                        // создаём Flying (можно модифицировать параметры)
                        flying = Flying(
                            item = dataItemsUI_.firstOrNull { it.stableId == stableId }
                                ?: return@collect,
                            startOffset = IntOffset(pos.x.roundToInt(), pos.y.roundToInt()),
                            size = size
                        )
                    } else {
                        // Если координат нет (элемент не отрисован), можно:
                        // 1) игнорировать, 2) отложить и попробовать позже, 3) скроллить к позиции (если ты знаешь индекс).
                        // Для простоты — игнорируем. Можно логировать:
                        Log.d("MainUI", "requestFly no coords for stableId=$stableId")
                    }
                }

            }
        }
    }
    Log.e("CONTAINER_MULT", "contextUI: ${viewModel.contextUI.name}")

//    val holder = WpSelectionDataHolder.instance()
//    val version = holder.version
    val additionalEarningsDialogState by viewModel.additionalEarningsDialogState.collectAsState()
    val customAditionalDialogRequest by viewModel.customAditionalDialogRequest.collectAsState()
    val wpDataList = remember { mutableStateListOf<WpDataDB>() }
    val selectedItemColor = colorResource(id = R.color.selected_item)

    var hasInternet by remember { mutableStateOf(true) }
    var pendingMainDialog by remember { mutableStateOf(false) }
    var notReadyMenu by remember { mutableStateOf(false) }

    LaunchedEffect(customAditionalDialogRequest?.id) {
        if (customAditionalDialogRequest != null) {
            showCustomAditionalConfirmDialog = true
            viewModel.clearCustomAditionalDialogRequest()
        }
    }

    fun resetCustomAditionalFormState() {
        customAditionalDate = ""
        customAditionalDateYmd = ""
        customAditionalAddress = ""
        customAditionalAddressId = ""
        customAditionalOrder = ""
        customAditionalOrderId = ""
        CustomAditionalAddressSelectionHolder.clear()
        CustomAditionalOrderSelectionHolder.clear()
    }

    fun closeCustomAditionalDialog() {
        showCustomAditionalDialog = false
        resetCustomAditionalFormState()
    }

    fun openExistingCustomAditionalVisit(wpDataId: Long) {
        if (wpDataId <= 0L || !activity.isAlive()) return

        customAditionalSubmitDialogState = null
        closeCustomAditionalDialog()
        activity.startActivity(
            Intent(activity, DetailedReportActivity::class.java).apply {
                putExtra("WpDataDB_ID", wpDataId)
            }
        )
    }

    fun showCreatedCustomAditionalVisits(wpDataIds: List<Long>, dateYmd: String) {
        val ids = wpDataIds
            .filter { it > 0L }
            .distinct()
        if (ids.isEmpty()) return

        customAditionalSubmitDialogState = null
        ensureCustomAditionalDateVisible(viewModel, dateYmd)
        ScrollDataHolder.instance().addIdsWithClear(ids)
        ids.forEach { viewModel.highlightBId(it, selectedItemColor) }
        viewModel.selectOnlyItemsByStableIds(ids)
        viewModel.updateContent()
        viewModel.requestScrollToVisit(ids.first())
    }

    fun preloadCustomAditionalVisitDetailsInBackground(codeDad2List: List<Long>) {
        val requestedDad2 = codeDad2List
            .filter { it > 0L }
            .distinct()
        if (requestedDad2.isEmpty()) return

        viewModel.viewModelScope.launch {
            runCatching {
                OrderDataPreloadRepository.preloadCreatedVisitDetailsByDad2(requestedDad2)
            }.onSuccess { result ->
                Log.e(
                    "CustomAditionalSubmit",
                    "created visit details loaded: dad2=${result.requestedDad2}, options=${result.savedOptionsCount}, reportPrepare=${result.savedReportPrepareCount}, errors=${result.errors}"
                )
                Globals.writeToMLOG(
                    "INFO",
                    "CustomAditionalSubmit/preloadCreatedVisitDetails",
                    "dad2=${result.requestedDad2}, options=${result.savedOptionsCount}, reportPrepare=${result.savedReportPrepareCount}, errors=${result.errors}"
                )
            }.onFailure { throwable ->
                Log.e("CustomAditionalSubmit", "created visit details preload failed", throwable)
                Globals.writeToMLOG(
                    "ERROR",
                    "CustomAditionalSubmit/preloadCreatedVisitDetails",
                    throwable.message ?: throwable.toString()
                )
            }
        }
    }

    fun openCustomAditionalDialogAfterLoading() {
        customAditionalSubmitDialogState = null
        resetCustomAditionalFormState()

        coroutineScope.launch {
            val progress = ProgressViewModel(1)
            val loadingDialog = LoadingDialogWithPercent(activity, progress)
            val startedAtMs = System.currentTimeMillis()
            val preloadJob = async(Dispatchers.IO) {
                OrderDataPreloadRepository.preload(context.applicationContext)
            }
            var completed = false
            var dismissedByUser = false

            loadingDialog.setOnDismissListener(object : DialogDismissedListener {
                override fun onDialogDismissed() {
                    dismissedByUser = true
                }
            })

            try {
                progress.reset("Подготовка формы")
                loadingDialog.show()
                progress.setProgressPercent(
                    progressPercent = 100f,
                    message = "Загрузка заказов и адресов",
                    durationMillis = 15_000L
                )

                runCatching { preloadJob.await() }
                    .onSuccess { result ->
                        val message =
                            "savedOrderCount=${result.savedOrderCount}, savedAddressCount=${result.savedAddressCount}, savedTradeMarkCount=${result.savedTradeMarkCount}, missingTradeMarkIds=${result.missingTradeMarkIds}, errors=${result.errors}"
                        Log.e("CustomAditionalPreload", "completed: $message")
                        Globals.writeToMLOG("INFO", "CustomAditionalPreload/result", message)
                    }
                    .onFailure { throwable ->
                        Log.e("CustomAditionalPreload", "failed", throwable)
                        Globals.writeToMLOG(
                            "ERROR",
                            "CustomAditionalPreload/error",
                            throwable.message ?: throwable.toString()
                        )
                    }

                withContext(Dispatchers.IO) {
                    RoomManager.SQL_DB.orderDataDao().all
                        .takeIf { it.size == 1 }
                        ?.firstOrNull()
                }?.let { singleOrder ->
                    customAditionalOrderId = singleOrder.toCustomAditionalOrderId()
                    customAditionalOrder = singleOrder.toCustomAditionalOrderTitle()
                }

                if (!dismissedByUser) {
                    val durationText = formatCustomAditionalDuration(
                        System.currentTimeMillis() - startedAtMs
                    )
                    progress.setProgressPercent(
                        progressPercent = 100f,
                        message = "Готово за $durationText",
                        durationMillis = 300L
                    )
                    delay(300L)
                }
                completed = !dismissedByUser
            } finally {
                loadingDialog.dismiss()
            }

            if (completed) {
                if (customAditionalDate.isBlank() || customAditionalDateYmd.isBlank()) {
                    val now = Date()
                    customAditionalDate = formatCustomAditionalDisplayDate(now)
                    customAditionalDateYmd = formatCustomAditionalYmdDate(now)
                }
                showCustomAditionalDialog = true
            }
        }
    }

    fun submitCustomAditionalVisit() {
        if (customAditionalSubmitInProgress) {
            return
        }

        val dateYmd = customAditionalDateYmd
            .takeIf { it.isNotBlank() }
            ?: formatCustomAditionalYmdDate(Date())
        val addrId = customAditionalAddressId.toIntOrNull()
        val orderId = customAditionalOrderId.toIntOrNull()
        val currentUserId = Globals.getCurrentUserId()
        val missingFields = mutableListOf<String>()

        if (customAditionalDate.isBlank() || customAditionalDateYmd.isBlank()) {
            missingFields.add("дату")
        }
        if (addrId == null) {
            missingFields.add("адрес")
        }
        if (orderId == null) {
            missingFields.add("заказ")
        }
        if (currentUserId <= 0) {
            missingFields.add("пользователя")
        }

        if (missingFields.isNotEmpty()) {
            customAditionalSubmitDialogState = CustomAditionalSubmitDialogState(
                title = "Добавить новую работу",
                status = DialogStatus.ERROR,
                message = "Не удалось отправить заявку.<br>Заполните: ${missingFields.joinToString(", ")}."
            )
            return
        }

        if (isCustomAditionalDateBeforeToday(dateYmd)) {
            customAditionalSubmitDialogState = CustomAditionalSubmitDialogState(
                title = "Добавить новую работу",
                status = DialogStatus.ERROR,
                message = "Не удалось отправить заявку.<br>Выберите дату не раньше сегодняшнего дня."
            )
            return
        }

        val requestAddrId = addrId ?: return
        val requestOrderId = orderId ?: return

        customAditionalSubmitInProgress = true

        coroutineScope.launch {
            var loadingDialog: LoadingDialogWithPercent? = null

            try {
                val requestOrderKey = requestOrderId.toString()
                val selectedOrder = withContext(Dispatchers.IO) {
                    val dao = RoomManager.SQL_DB.orderDataDao()
                    dao.getById(requestOrderKey)
                        ?: dao.all.firstOrNull { order ->
                            order.id == requestOrderKey || order.orderId == requestOrderKey
                        }
                }
                val orderClientId = selectedOrder
                    ?.clientId
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }

                if (orderClientId == null) {
                    customAditionalSubmitDialogState = CustomAditionalSubmitDialogState(
                        title = "Добавить новую работу",
                        status = DialogStatus.ERROR,
                        message = "Не удалось проверить заявку.<br>В выбранном заказе нет клиента."
                    )
                    return@launch
                }

                val existingVisit = OrderDataPreloadRepository.findExistingVisit(
                    dateYmd = dateYmd,
                    addrId = requestAddrId,
                    clientId = orderClientId
                )

                if (existingVisit != null) {
                    val existingWpDataId = existingVisit.id
                    customAditionalSubmitDialogState = CustomAditionalSubmitDialogState(
                        title = "Такой визит уже есть",
                        status = DialogStatus.ALERT,
                        message = "В плане работ уже есть визит по выбранному клиенту, адресу и дате." +
                                "<br><br>Дата: ${customAditionalDate.toHtmlMessage()}" +
                                "<br>Адрес: ${customAditionalAddress.toHtmlMessage()}" +
                                "<br><br>Вы можете <a href=\"app://click\">перейти в него</a>.",
                        onTextLinkClick = {
                            openExistingCustomAditionalVisit(existingWpDataId)
                        }
                    )
                    return@launch
                }

                val progress = ProgressViewModel(1)
                val activeLoadingDialog = LoadingDialogWithPercent(activity, progress)
                loadingDialog = activeLoadingDialog
                progress.reset("Создание визита")
                activeLoadingDialog.show()
                progress.setProgressPercent(
                    progressPercent = 85f,
                    message = "Отправка заявки на сервер",
                    durationMillis = 400L
                )

                val response = withContext(Dispatchers.IO) {
                    OrderDataPreloadRepository.createVisitOneTime(
                        OrderDataPreloadRepository.VisitAddOneTimePayload(
                            dateYmd = dateYmd,
                            timeStart = CUSTOM_ADITIONAL_DEFAULT_TIME_START,
                            timeStop = CUSTOM_ADITIONAL_DEFAULT_TIME_STOP,
                            addrId = requestAddrId,
                            userId = currentUserId,
                            docNum1cId = requestOrderId
                        )
                    )
                }

                val success = response.optBoolean("state") == true
                val createdDad2List = if (success) {
                    response.extractCodeDad2List()
                } else {
                    emptyList()
                }
                var createdVisitsSyncResult: OrderDataPreloadRepository.CreatedVisitsSyncResult? =
                    null
                var createdVisitWpIds = emptyList<Long>()

                if (createdDad2List.isNotEmpty()) {
                    progress.setProgressPercent(
                        progressPercent = 95f,
                        message = "Загрузка созданного визита",
                        durationMillis = 20_000L
                    )

                    val syncResult = OrderDataPreloadRepository.syncCreatedVisitsByDad2(
                        codeDad2List = createdDad2List,
                        dateYmd = dateYmd
                    )
                    createdVisitsSyncResult = syncResult
                    val foundWpIds = syncResult.foundVisits
                        .map { it.id }
                        .filter { it > 0L }
                        .distinct()
                    val foundDad2 = syncResult.foundVisits
                        .map { it.code_dad2 }
                        .filter { it > 0L }
                        .distinct()

                    if (foundWpIds.isNotEmpty()) {
                        createdVisitWpIds = foundWpIds
                        ensureCustomAditionalDateVisible(viewModel, dateYmd)
                        ScrollDataHolder.instance().setIds(foundWpIds)
                        viewModel.requestScrollToVisit(foundWpIds.first())
                        preloadCustomAditionalVisitDetailsInBackground(foundDad2)
                    } else {
                        Log.e(
                            "CustomAditionalSubmit",
                            "created visits not found: dad2=${syncResult.missingDad2}, attempts=${syncResult.attempts}, error=${syncResult.lastError}"
                        )
                        Globals.writeToMLOG(
                            "ERROR",
                            "CustomAditionalSubmit/syncCreatedVisits",
                            "missingDad2=${syncResult.missingDad2}, attempts=${syncResult.attempts}, error=${syncResult.lastError}"
                        )
                    }
                }

                progress.setProgressPercent(
                    progressPercent = 100f,
                    message = "Готово",
                    durationMillis = 300L
                )
                delay(300L)

                customAditionalSubmitDialogState = CustomAditionalSubmitDialogState(
                    title = if (success) "Заявка отправлена" else "Заявка не отправлена",
                    status = if (success) DialogStatus.NORMAL else DialogStatus.ERROR,
                    subTitle = formatVisitAddOneTimeResponseSubTitle(response),
                    message = formatVisitAddOneTimeResponse(response)
                        .withCreatedVisitsSyncWarning(createdVisitsSyncResult)
                        .withCreatedVisitsLink(createdVisitWpIds.size),
                    onTextLinkClick = if (createdVisitWpIds.isNotEmpty()) {
                        { url ->
                            if (url == CUSTOM_ADITIONAL_CREATED_VISITS_LINK) {
                                showCreatedCustomAditionalVisits(createdVisitWpIds, dateYmd)
                            }
                        }
                    } else {
                        null
                    }
                )

                if (success) {
                    closeCustomAditionalDialog()
                    viewModel.updateContent()
                }
            } catch (throwable: Throwable) {
                Log.e("CustomAditionalSubmit", "visit_add_one_time failed", throwable)
                Globals.writeToMLOG(
                    "ERROR",
                    "CustomAditionalSubmit/visit_add_one_time",
                    throwable.message ?: throwable.toString()
                )
                customAditionalSubmitDialogState = CustomAditionalSubmitDialogState(
                    title = "Заявка не отправлена",
                    status = DialogStatus.ERROR,
                    message = "Во время отправки заявки произошла ошибка.<br>${throwable.message.orEmpty()}"
                )
            } finally {
                loadingDialog?.dismiss()
                customAditionalSubmitInProgress = false
            }
        }
    }

    fun restoreSelected(
        items: List<DataItemUI>,
        selectedIds: Set<Long>
    ): List<DataItemUI> {
        return items.map { item ->
            item.copy(
                selected = item.selected || (item.stableId in selectedIds)
            )
        }
    }

    var selectedIds by remember {
        mutableStateOf(ScrollDataHolder.instance().getAllSnapshot())
    }

    if (!shouldShow && selectedIds.isNotEmpty())
        selectedIds = emptySet()

    DisposableEffect(Unit) {
        val removeListener = ScrollDataHolder.instance().addOnIdsChangedListener { ids ->
            selectedIds = ids.toSet()
        }
        onDispose { removeListener() }
    }

    LaunchedEffect(Unit) {
        viewModel.additionalEarningsIncoming.collect { wpList ->
            if (wpList.isEmpty()) return@collect

            wpDataList.clear()
            wpDataList.addAll(wpList)

            Toast.makeText(
                viewModel.context,
                "Знайдено результатів: ${wpDataList.size}",
                Toast.LENGTH_LONG
            ).show()

            if (hasInternet) {
                viewModel.showAdditionalEarningsDialog(wpList)
                pendingMainDialog = false
            } else {
                pendingMainDialog = true
                viewModel.showServerIssueDialog(
                    wpDataList,
                    ServerIssueScenario.INTERNET_DISABLED
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        context.let { ctx ->
            observeInternetState(ctx).collect { isConnected ->
                Log.d("InternetStateWatcher", "Internet changed: $isConnected")
                hasInternet = isConnected

                if (!isConnected && wpDataList.isNotEmpty()) {
                    pendingMainDialog = true
                    viewModel.showServerIssueDialog(
                        wpDataList,
                        ServerIssueScenario.INTERNET_DISABLED
                    )
                } else if (isConnected && pendingMainDialog && wpDataList.isNotEmpty()) {
                    pendingMainDialog = false
                    viewModel.hideServerIssueDialog()
                    viewModel.showAdditionalEarningsDialog(wpDataList)
                }
            }
        }
    }

    val cronchikViewModel: CronchikViewModel =
        remember(activity) { ViewModelProvider(activity)[CronchikViewModel::class.java] }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(color = Color.Transparent)
    ) {

        if (!(viewModel.typeWindow ?: "").equals("full", true) &&
            !(viewModel.typeWindow ?: "").equals("container", true)
        ) {
            TopButton(
                modifier = Modifier
                    .statusBarsPadding()
                    .align(alignment = Alignment.End),
                onSettings = { showSettingsDialog = true },
                onRefresh = { viewModel.updateContent() },
                onClose = { (context as? Activity)?.finish() },
                onSettingsBounds = { settingsBtnRect = it },
                onShowToolTipDialog = if (viewModel.contextUI == ContextUI.WP_DATA ||
                    viewModel is SamplePhotoSDBViewModel
                ) {
                    { showToolTipDialog = true }
                } else null
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(
                    if (!(viewModel.typeWindow ?: "").equals(
                            "container",
                            true
                        )
                    ) RoundedCornerShape(8.dp) else RoundedCornerShape(0.dp)
                )
                .background(color = colorResource(id = R.color.main_form))
        ) {
            val visibilityColumName =
                if (uiState.settingsItems.firstOrNull { it.key == "column_name" }?.isEnabled == true) View.VISIBLE else View.GONE

            val visibilityHeaderGroupName =
                uiState.settingsItems.firstOrNull { it.key == "group_header" }?.isEnabled == true

            val filterSelectMode =
                uiState.settingsItems.firstOrNull { it.key == "filter_select" }?.isEnabled == true
//            if (viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER)
//                filterSelectMode = !filterSelectMode

            LaunchedEffect(filterSelectMode) {
                if (viewModel.modeUI == ModeUI.MULTI_SELECT || viewModel.modeUI == ModeUI.ONE_SELECT) {
                    return@LaunchedEffect
                }

                if (viewModel.contextUI == ContextUI.WP_DATA_PAUSED) {
                    viewModel.modeUI = ModeUI.DEFAULT
                    return@LaunchedEffect
                }

                viewModel.modeUI = if (!filterSelectMode) {
                    ModeUI.DEFAULT
                } else {
                    ModeUI.FILTER_SELECT
                }
            }

            Column {

                if ((viewModel.typeWindow ?: "").equals("full", true)) {
                    Spacer(modifier = Modifier.padding(26.dp))
                    TopButton(
                        modifier = Modifier
                            .align(alignment = Alignment.End)
                            .padding(top = 10.dp, end = 10.dp),
                        onSettings = { showSettingsDialog = true },
                        onRefresh = { viewModel.updateContent() },
                        onClose = { (context as? Activity)?.finish() },
                        onSettingsBounds = { settingsBtnRect = it },
                        onShowToolTipDialog = if (viewModel.contextUI == ContextUI.WP_DATA) {
                            { showToolTipDialog = true }
                        } else null
                    )
                    HorizontalDivider()
                } else if ((viewModel.typeWindow ?: "").equals("container", true)) {
                    Spacer(modifier = Modifier.padding(4.dp))
                }

                // TODO убрать пересчет из MainUI
                val dataItemsUI = remember(dataItemsUI_, selectedIds) {
                    if (selectedIds.isEmpty()) dataItemsUI_ else restoreSelected(
                        dataItemsUI_,
                        selectedIds
                    )
                }

                LaunchedEffect(uiState.items, dataItemsUI) {
                    if (uiState.items.isNotEmpty() && dataItemsUI.isEmpty()) {
                        delay(150)
                        if (viewModel.uiState.value.items.isNotEmpty() && viewModel.dataItems.value.isEmpty()) {
                            showEmptyDataDialogLocal = true
                        }
                    }
                }

                val groups: List<GroupMeta> = groupsUI

                if (viewModel.contextUI == ContextUI.WP_DATA ||
                    viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER
                ) {
                    val data: List<WpDataDB> = dataItemsUI.flatMap { it.rawObj }
                        .mapNotNull { it as? WpDataDB }

                    val shortMode = if (viewModel.contextUI == ContextUI.WP_DATA)
                        CustomString.TitleMode.SHORT_RNO
                    else
                        CustomString.TitleMode.SHORT

                    val short =
                        CustomString.createTitleMsg(data, shortMode).toString()

                    val longMode = if (viewModel.contextUI == ContextUI.WP_DATA)
                        CustomString.TitleMode.RNO
                    else
                        CustomString.TitleMode.FULL

                    val long = CustomString.createTitleMsg(data, longMode).toString()

                    viewModel.updateSubtitle(short, long)
                }

                uiState.title?.let {
                    Text(
                        text = it, fontSize = (16 + offsetSizeFont).sp, modifier = Modifier
                            .padding(start = 10.dp, bottom = 7.dp, end = 10.dp, top = 10.dp)
                            .align(Alignment.CenterHorizontally),
                        fontWeight = FontWeight.Bold
                    )
                }

                uiState.idResImage?.let {
                    Image(
                        painter = painterResource(it),
                        modifier = Modifier
                            .size(50.dp)
                            .align(Alignment.CenterHorizontally),
                        contentScale = ContentScale.Inside,
                        contentDescription = null
                    )
                }
                uiState.subTitle?.let {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                    ) {
                        Text(
                            text = if ((viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER || viewModel.contextUI == ContextUI.WP_DATA)
                                && maxLinesSubTitle == 99
                            ) uiState.subTitleLong ?: it else it,

                            maxLines = maxLinesSubTitle,
                            overflow = TextOverflow.Ellipsis,
                            color = if ((viewModel.typeWindow ?: "").equals(
                                    "container",
                                    true
                                )
                            ) Color.DarkGray else Color.Black,
                            textDecoration = if (maxLinesSubTitle == 1) TextDecoration.Underline else null,
                            modifier = Modifier
                                .padding(start = 10.dp, bottom = 7.dp, end = 10.dp)
                                .clickable {
                                    maxLinesSubTitle = if (maxLinesSubTitle == 1) 99 else 1
                                }
                        )
                    }
                }


                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, bottom = 10.dp, end = 10.dp)
                        // плавная перестройка строки при появлении/исчезновении кнопок
                        .animateContentSize(animationSpec = tween(durationMillis = 220))
                ) {

                    // Поле ввода — всегда стоит первым, а при фокусе перекрывает остальных
                    TextFieldInputRounded(
                        viewModel = viewModel,
                        value = uiState.filters?.searchText ?: "",
                        onValueChange = {
                            val current = uiState.filters
                            if (current != null)
                                viewModel.updateFilters(current.copy(searchText = it))
                            else {
                                val filters = Filters(
                                    searchText = it
                                )
                                viewModel.updateFilters(filters)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            // при фокусе поле поднимаем над соседями
                            .zIndex(if (searchFocused) 2f else 0f),
                        onFocusChangedParent = { focused -> searchFocused = focused }
                    )

                    // Все кнопки показываем только когда поле НЕ в фокусе
                    AnimatedVisibility(
                        visible = !searchFocused,
                        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
                    ) {
                        Row {

                            if (isImageDisplayModeToolbarContext) {
                                ImageButton(
                                    sizeButton = 40.dp, sizeImage = 24.dp,
                                    modifier = Modifier.padding(start = 7.dp),
                                    onClick = {
//                                    ##
                                        showAdditionalContent = true
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    id = R.drawable.ic_plus
                                )

                                if (showImageDisplayModeButton) {
                                    ImageDisplayModeToolbarButton(
                                        imageDisplayMode = uiState.imageDisplayMode,
                                        modifier = Modifier.padding(start = 7.dp),
                                        onClick = {
                                            viewModel.updateImageDisplayMode(
                                                uiState.imageDisplayMode.next()
                                            )
                                        }
                                    )
                                }

                                ImageButton(
                                    id = if (isActiveSorted) R.drawable.ic_sort_down_checked else R.drawable.ic_sort_down,
                                    sizeButton = 40.dp, sizeImage = 24.dp,
                                    modifier = Modifier
                                        .padding(start = 7.dp)
                                        .pulseOn(sortingPulse)
                                        .captureBoundsInWindow { sortingBtnRect = it },
                                    onClick = { showSortingDialog = true },
                                    shape = RoundedCornerShape(4.dp)
                                )

                                ImageButton(
                                    id = if (isActiveFiltered) R.drawable.ic_filterbold else R.drawable.ic_filter,
                                    sizeButton = 40.dp, sizeImage = 24.dp,
                                    modifier = Modifier
                                        .padding(start = 7.dp)
                                        .pulseOn(filterPulse)
                                        .captureBoundsInWindow { filterBtnRect = it },
                                    onClick = { showFilteringDialog = true },
                                    shape = RoundedCornerShape(4.dp)
                                )
                            } else {
                                if (viewModel.contextUI != ContextUI.WORK_REQUEST_FROM_CHAT &&
                                    viewModel.contextUI != ContextUI.CHATS_IN_CONTAINER && viewModel !is TarHomeViewModel &&
                                    viewModel !is TarCommentsViewModel) ImageButton(
                                    id = R.drawable.ic_maps,
                                    shape = RoundedCornerShape(4.dp),
                                    sizeButton = 40.dp,
                                    sizeImage = 24.dp,
                                    modifier = Modifier
                                        .padding(start = 7.dp)
                                        .pulseOn(mapsPulse)
                                        .captureBoundsInWindow { mapsBtnRect = it },
                                    onClick = {
                                        showMapsDialog = true
//                                        Toast.makeText(context, "Карта в разработке", Toast.LENGTH_SHORT).show()
                                    }
                                )

                                if ((viewModel.typeWindow ?: "").equals("container", true)) {
                                    ImageButton(
                                        id = R.drawable.ic_settings_empt,
                                        shape = RoundedCornerShape(4.dp),
                                        sizeButton = 40.dp, sizeImage = 24.dp,
                                        modifier = Modifier
                                            .padding(start = 7.dp)
                                            .pulseOn(settingPulse)
                                            .captureBoundsInWindow { settingsBtnRect = it },
                                        onClick = { showSettingsDialog = true }
                                    )

                                    ImageButton(
                                        id = R.drawable.ic_refresh,
                                        shape = RoundedCornerShape(4.dp),
                                        sizeButton = 40.dp, sizeImage = 24.dp,
                                        modifier = Modifier.padding(start = 7.dp),
                                        onClick = { viewModel.updateContent() }
                                    )
                                }

                                if (viewModel.contextUI != ContextUI.WORK_REQUEST_FROM_CHAT) ImageButton(
                                    id = R.drawable.ic_plus,
                                    sizeButton = 40.dp, sizeImage = 24.dp,
                                    modifier = Modifier.padding(start = 7.dp),
                                    onClick = {
//                                    ##
                                        showAdditionalContent = true
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                )

                                ImageButton(
                                    id = if (isActiveSorted) R.drawable.ic_sort_down_checked else R.drawable.ic_sort_down,
                                    sizeButton = 40.dp, sizeImage = 24.dp,
                                    modifier = Modifier
                                        .padding(start = 7.dp)
                                        .pulseOn(sortingPulse)
                                        .captureBoundsInWindow { sortingBtnRect = it },
                                    onClick = { showSortingDialog = true },
                                    shape = RoundedCornerShape(4.dp)
                                )

                                ImageButton(
                                    id = if (isActiveFiltered) R.drawable.ic_filterbold else R.drawable.ic_filter,
                                    sizeButton = 40.dp, sizeImage = 24.dp,
                                    modifier = Modifier
                                        .padding(start = 7.dp)
                                        .pulseOn(filterPulse)
                                        .captureBoundsInWindow { filterBtnRect = it },
                                    onClick = { showFilteringDialog = true },
                                    shape = RoundedCornerShape(4.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                        .shadow(4.dp, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .background(colorResource(id = R.color.main_form_list))
                ) {
                    if (viewModel is ua.com.merchik.merchik.features.main.DBViewModels.CatalogPhotoScreen &&
                        viewModel.catalogLoading.collectAsState().value) {
                        androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    LazyColumnScrollbar(
                        modifier = Modifier
                            .padding(start = 2.dp, top = 10.dp, bottom = 10.dp)
                            .weight(1f),
                        state = listState,
                        settings = ScrollbarSettings(
                            scrollbarPadding = 2.dp,
                            alwaysShowScrollbar = true,
                            thumbUnselectedColor = colorResource(id = R.color.scrollbar),
                            thumbSelectedColor = colorResource(id = R.color.scrollbar),
                            thumbShape = CircleShape,
                        ),
                    ) {
                        if (optionsViewModel != null) {
                            OptionsItemsUI(
                                modifier = Modifier,
                                viewModel = optionsViewModel,
                                dataItems = dataItemsUI,
                                groups = if (isActiveGrouped) groups else emptyList(),
                                listState = listState
                            )
                        } else if (viewModel is ChatSDBViewModel) {
                            ChatItemsUI(
                                viewModel = viewModel,
                                dataItems = dataItemsUI,
                                groups = if (isActiveGrouped) groups else emptyList(),
                                listState = listState
                            )
                        } else LazyColumn(
                            state = listState,
                        ) {
                            if (viewModel is TarCommentsViewModel) {
                                item(key = "tar_add_comment") {
                                    TarAddCommentItem(viewModel::onClickAdditionalContent)
                                }
                            }
                            if (!isActiveGrouped || groups.isEmpty()) {
                                val imageGridColumns = uiState.imageDisplayMode.columns
                                    ?.takeIf {
                                        it > 1 && uiState.settingsItems.canUseImageDisplayMode()
                                    }

                                if (imageGridColumns != null) {
                                    items(
                                        items = dataItemsUI.chunked(imageGridColumns),
                                        key = { rowItems ->
                                            rowItems.joinToString(separator = "_") {
                                                it.stableId.toString()
                                            }
                                        }
                                    ) { rowItems ->
                                        ImageDisplayModeItemRows(
                                            items = rowItems,
                                            columns = imageGridColumns,
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            context = context,
                                            visibilityColumName = visibilityColumName,
                                            productCodeEditorState = productCodeEditorState
                                        )
                                    }
                                } else {
                                    // ----- обычный режим, как сейчас -----
                                    itemsIndexed(
                                        items = dataItemsUI,
                                        key = { _, item -> item.stableId }
                                    ) { index, item ->
//                                    ItemRowCard(
//                                        item = item,
//                                        uiState = uiState,
//                                        viewModel = viewModel,
//                                        context = context,
//                                        visibilityColumName = visibilityColumName
//                                    )
                                        ItemRowCard(
                                            item = item,
                                            uiState = uiState,
                                            viewModel = viewModel,
                                            context = context,
                                            visibilityColumName = visibilityColumName,
                                            productCodeEditorState = productCodeEditorState
                                        )
                                    }
                                }
                            } else {
                                // ----- режим колод -----
                                itemsIndexed(
                                    items = groups,
                                    key = { index, groupMeta ->
                                        "group_${index}_${groupMeta.groupKey}_${groupMeta.startIndex}_${groupMeta.endIndexExclusive}"
                                    }
                                ) { _, groupMeta ->
                                    val groupItems = dataItemsUI.subList(
                                        groupMeta.startIndex,
                                        groupMeta.endIndexExclusive
                                    )

                                    GroupDeck(
                                        groupMeta = groupMeta,
                                        items = groupItems,
                                        visibilityColumName = visibilityColumName,
                                        settingsItems = uiState.settingsItems,
                                        viewModel = viewModel,
                                        context = context,
                                        groupingFields = uiState.groupingFields, // 👈 список всех группировок
                                        level = 0                                // 👈 верхний уровень
                                    )
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.padding(start = 1.dp)) {
                        Tooltip(
                            text = viewModel.getTranslateString(
                                stringResource(
                                    id = R.string.total_number_selected,
                                    dataItemsUI.size
                                )
                            )
                        ) {
                            Text(
                                text = "\u2211 ${dataItemsUI.size}",
                                fontSize = 16.sp,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
                            )
                        }

                        Tooltip(
                            text = viewModel.getTranslateString(
                                stringResource(
                                    id = R.string.total_number_selected,
                                    0
                                )
                            )
                        ) {
                            Text(
                                text = "⚲ ${0}",
                                fontSize = 16.sp,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
                            )
                        }

                        Tooltip(
                            text = viewModel.getTranslateString(
                                stringResource(
                                    id = R.string.total_number_selected,
                                    0
                                )
                            )
                        ) {
                            val selectedCount = dataItemsUI.filter { it.selected }.size
                            Text(
                                text = "\u2207 ${selectedCount}",
                                fontSize = 16.sp,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        if (viewModel.modeUI == ModeUI.ONE_SELECT || viewModel.modeUI == ModeUI.MULTI_SELECT ||
                            viewModel.modeUI == ModeUI.FILTER_SELECT
                        ) {
                            val selectedCount = dataItemsUI.filter { it.selected }.size
                            Tooltip(
                                text = viewModel.getTranslateString(
                                    stringResource(
                                        id = R.string.total_number_marked,
                                        selectedCount
                                    )
                                )
                            ) {
                                Text(
                                    text = "\u2713 $selectedCount",
                                    fontSize = 16.sp,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier
                                        .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
                                )
                            }
                        }

                    }
                }

//                Column(
//                    modifier = Modifier
//                        .weight(1f)
//                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
//                        .shadow(4.dp, RoundedCornerShape(8.dp))
//                        .clip(RoundedCornerShape(8.dp))
//                        .focusable()
//                        .background(colorResource(id = R.color.main_form_list))
//                ) {
//                    // Верхняя часть – анимируем область, где либо стопка, либо полный список
//                    Box(
//                        modifier = Modifier
//                            .weight(1f)
//                            .fillMaxWidth()
//                            .animateContentSize(
//                                animationSpec = spring(
//                                    dampingRatio = Spring.DampingRatioNoBouncy,
//                                    stiffness = Spring.StiffnessMedium
//                                )
//                            )
//                    ) {
//                        AnimatedContent(
//                            targetState = isCollapsed,
//                            modifier = Modifier.fillMaxSize(),
//                            transitionSpec = {
//                                if (!targetState) {
//                                    // Свернуто -> развернуто (лента выезжает из области стопки)
//                                    (slideInVertically(
//                                        initialOffsetY = { fullHeight -> -fullHeight / 4 } // слегка сверху
//                                    ) + fadeIn()) togetherWith
//                                            (slideOutVertically(
//                                                targetOffsetY = { fullHeight -> fullHeight / 4 }
//                                            ) + fadeOut())
//                                } else {
//                                    // Развернуто -> свернуто (список стягивается в область стопки)
//                                    (slideInVertically(
//                                        initialOffsetY = { fullHeight -> fullHeight / 4 }
//                                    ) + fadeIn()) togetherWith
//                                            (slideOutVertically(
//                                                targetOffsetY = { fullHeight -> -fullHeight / 4 }
//                                            ) + fadeOut())
//                                }
//                            },
//                            label = "stack_expand_collapse"
//                        ) { collapsed ->
//                            if (collapsed) {
//                                // --- СВЕРНУТОЕ СОСТОЯНИЕ: СТОПКА КАРТОЧЕК ---
//                                val previewItems = remember(dataItemsUI) { dataItemsUI.take(3) }
//
//                                val elevation by animateDpAsState(targetValue = 10.dp, label = "stack_elevation")
//                                val offsetY by animateDpAsState(targetValue = (-8).dp, label = "stack_offset_y")
//
//                                Box(
//                                    modifier = Modifier
//                                        .fillMaxSize()
//                                        .padding(start = 10.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)
//                                        .offset(y = offsetY)
//                                        .clickable {
//                                            // по клику разворачиваем список
//                                            isCollapsed = false
//                                        }
//                                ) {
//                                    previewItems.forEachIndexed { index, item ->
//                                        val cardOffset = (index * 6).dp
//                                        val cardAlpha = 1f - index * 0.18f
//
//                                        Card(
//                                            shape = RoundedCornerShape(8.dp),
//                                            elevation = CardDefaults.cardElevation(
//                                                defaultElevation = elevation - index.dp
//                                            ),
//                                            modifier = Modifier
//                                                .fillMaxWidth()
//                                                .align(Alignment.TopCenter)
//                                                .offset(y = cardOffset)
//                                                .zIndex((previewItems.size - index).toFloat())
//                                                .graphicsLayer { alpha = cardAlpha }
//                                        ) {
//                                            // внутри используем тот же ItemUI (можно считать превью)
//                                            ItemUI(
//                                                item = item,
//                                                visibilityColumName = visibilityColumName,
//                                                settingsItemUI = uiState.settingsItems,
//                                                contextUI = viewModel.modeUI,
//                                                onClickItem = {
//                                                    // разворачиваем и обрабатываем клик как раньше
//                                                    isCollapsed = false
////                                                    viewModel.onClickItem(it, context)
//                                                },
//                                                onClickItemImage = {
//                                                    viewModel.onClickItemImage(it, context)
//                                                },
//                                                onMultipleClickItemImage = { dataItem, idx ->
//                                                    viewModel.onClickItemImage(dataItem, context, idx)
//                                                },
//                                                onCheckItem = { checked, it2 ->
//                                                    viewModel.updateItemSelect(checked, it2)
//                                                }
//                                            )
//                                        }
//                                    }
//                                }
//                            } else {
//                                // --- РАЗВЁРНУТОЕ СОСТОЯНИЕ: ТВОЙ ОРИГИНАЛЬНЫЙ СПИСОК ---
//                                LazyColumnScrollbar(
//                                    modifier = Modifier
//                                        .padding(start = 10.dp, top = 10.dp, bottom = 7.dp)
//                                        .fillMaxSize(),
//                                    state = listState,
//                                    settings = ScrollbarSettings(
//                                        scrollbarPadding = 2.dp,
//                                        alwaysShowScrollbar = true,
//                                        thumbUnselectedColor = colorResource(id = R.color.scrollbar),
//                                        thumbSelectedColor = colorResource(id = R.color.scrollbar),
//                                        thumbShape = CircleShape,
//                                    ),
//                                ) {
//                                    LazyColumn(
//                                        state = listState,
//                                    ) {
//                                        itemsIndexed(
//                                            items = dataItemsUI,
//                                            key = { _, item -> item.stableId }
//                                        ) { index, item ->
//                                            val key = item.stableId
//                                            var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
//                                            // Анимированный уход «в ноль» для исходного элемента
//                                            this@Column.AnimatedVisibility(
//                                                visible = disappearingKey != key,
//                                                label = "",
//                                                modifier = Modifier
//                                                    .fillMaxWidth()
//                                                    .animateItemPlacement(animationSpec = tween(300)), // плавное смещение соседей
//                                                exit = shrinkVertically(
//                                                    animationSpec = tween(250),
//                                                    shrinkTowards = Alignment.Top
//                                                ) + fadeOut(tween(180))
//                                            ) {
//                                                Box(
//                                                    modifier = Modifier
//                                                        .onGloballyPositioned {
//                                                            // Сохраняем coords в map
//                                                            coordsMap[key] = it
//                                                            coords = it
//                                                        }
//                                                        // Долгий тап -> «призрак» для перетаскивания
//                                                        .pointerInput(Unit) {
//                                                            detectDragGesturesAfterLongPress(
//                                                                onDragStart = { _ ->
//                                                                    coords?.let { c ->
//                                                                        val pos = c.positionInRoot()
//                                                                        dragging = Dragging(
//                                                                            item = item,
//                                                                            size = c.size,
//                                                                            offset = mutableStateOf(
//                                                                                Offset(
//                                                                                    pos.x,
//                                                                                    pos.y
//                                                                                )
//                                                                            )
//                                                                        )
//                                                                        // лёгкая вибрация на старте
//                                                                        haptics.performHapticFeedback(
//                                                                            androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
//                                                                        )
//                                                                    }
//                                                                },
//                                                                onDrag = { change, dragAmount ->
//                                                                    change.consume() // блокируем скролл списка во время перетаскивания
//                                                                    dragging?.offset?.let { it.value += dragAmount }
//                                                                },
//                                                                onDragEnd = {
//                                                                    dragging?.let { d ->
//                                                                        shrinking = Shrinking(
//                                                                            item = d.item,
//                                                                            startOffset = IntOffset(
//                                                                                d.offset.value.x.roundToInt(),
//                                                                                d.offset.value.y.roundToInt()
//                                                                            ),
//                                                                            size = d.size
//                                                                        )
//                                                                    }
//                                                                    dragging = null
//                                                                },
//                                                                onDragCancel = {
//                                                                    // Отменили — тоже «сожмём и скроем» из текущей позиции
//                                                                    dragging?.let { d ->
//                                                                        shrinking = Shrinking(
//                                                                            item = d.item,
//                                                                            startOffset = IntOffset(
//                                                                                d.offset.value.x.roundToInt(),
//                                                                                d.offset.value.y.roundToInt()
//                                                                            ),
//                                                                            size = d.size
//                                                                        )
//                                                                    }
//                                                                    dragging = null
//                                                                }
//                                                            )
//                                                        }
//                                                ) {
//                                                    ItemUI(
//                                                        item = item,
//                                                        visibilityColumName = visibilityColumName,
//                                                        settingsItemUI = uiState.settingsItems,
//                                                        contextUI = viewModel.modeUI,
//                                                        onClickItem = {
//                                                            viewModel.onClickItem(it, context)
//                                                        },
//                                                        onClickItemImage = {
//                                                            viewModel.onClickItemImage(
//                                                                it,
//                                                                context
//                                                            )
//                                                        },
//                                                        onMultipleClickItemImage = { dataItem, indexImg ->
//                                                            viewModel.onClickItemImage(dataItem, context, indexImg)
//                                                        },
//                                                        onCheckItem = { checked, it3 ->
//                                                            viewModel.updateItemSelect(
//                                                                checked,
//                                                                it3
//                                                            )
//                                                        }
//                                                    )
//                                                }
//                                            }
//                                        }
//                                    }
//                                }
//                            }
//                        }
//                    }
//
//                    // --- НИЖНИЙ ROW ОСТАВЛЯЕМ КАК БЫЛ ---
//                    Row {
//                        Tooltip(
//                            text = viewModel.getTranslateString(
//                                stringResource(
//                                    id = R.string.total_number_selected,
//                                    dataItemsUI.size
//                                )
//                            )
//                        ) {
//                            Text(
//                                text = "\u2211 ${dataItemsUI.size}",
//                                fontSize = 16.sp,
//                                textDecoration = TextDecoration.Underline,
//                                modifier = Modifier
//                                    .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
//                            )
//                        }
//
//                        Tooltip(
//                            text = viewModel.getTranslateString(
//                                stringResource(
//                                    id = R.string.total_number_selected,
//                                    0
//                                )
//                            )
//                        ) {
//                            Text(
//                                text = "⚲ ${0}",
//                                fontSize = 16.sp,
//                                textDecoration = TextDecoration.Underline,
//                                modifier = Modifier
//                                    .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
//                            )
//                        }
//
//                        Tooltip(
//                            text = viewModel.getTranslateString(
//                                stringResource(
//                                    id = R.string.total_number_selected,
//                                    0
//                                )
//                            )
//                        ) {
//                            Text(
//                                text = "\u2207 ${0}",
//                                fontSize = 16.sp,
//                                textDecoration = TextDecoration.Underline,
//                                modifier = Modifier
//                                    .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
//                            )
//                        }
//
//                        Spacer(modifier = Modifier.weight(1f))
//
//                        if (viewModel.modeUI == ModeUI.ONE_SELECT || viewModel.modeUI == ModeUI.MULTI_SELECT) {
//                            val selectedCount = dataItemsUI.count { it.selected }
//                            Tooltip(
//                                text = viewModel.getTranslateString(
//                                    stringResource(
//                                        id = R.string.total_number_marked,
//                                        selectedCount
//                                    )
//                                )
//                            ) {
//                                Text(
//                                    text = "\u2713 $selectedCount",
//                                    fontSize = 16.sp,
//                                    textDecoration = TextDecoration.Underline,
//                                    modifier = Modifier
//                                        .padding(start = 10.dp, bottom = 10.dp, end = 10.dp),
//                                )
//                            }
//                        }
//                    }
//                }

                if (optionsViewModel != null) {
                    OptionsReportButton(
                        viewModel = optionsViewModel,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                    )
                } else if (viewModel.modeUI == ModeUI.ONE_SELECT || viewModel.modeUI == ModeUI.MULTI_SELECT ||
                    viewModel.modeUI == ModeUI.FILTER_SELECT
                ) {
//                    if (viewModel.contextUI != ContextUI.WP_DATA_IN_CONTAINER) // вернулся к старому функционалу, убрать
                    Row {
                        if (
//                                viewModel.contextUI != ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER &&
//                                viewModel.contextUI != ContextUI.WP_DATA_IN_CONTAINER
                            viewModel.typeWindow != "container"
                        )
                            Button(
                                onClick = {
                                    (context as? Activity)?.finish()
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorResource(
                                        id = R.color.blue
                                    )
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                            ) {
                                Text(
                                    viewModel.getTranslateString(
                                        stringResource(id = R.string.ui_cancel),
                                        5994
                                    )
                                )
                            }

                        val selectedItems = dataItemsUI.filter { it.selected }
                        Button(
                            onClick = {
                                if (selectedItems.isNotEmpty()) {
                                    viewModel.onSelectedItemsUI(selectedItems)
                                    val waitForAdditionalEarningsDialog =
                                        viewModel.additionalEarningsDialogState.value != null
                                    if (viewModel.typeWindow != "container" && !waitForAdditionalEarningsDialog &&
                                        viewModel.contextUI != ContextUI.SHOWCASE_MAKE_PHOTO &&
                                        viewModel.contextUI != ContextUI.PLANOGRAM_MAKE_PHOTO &&
                                        viewModel !is SamplePhotoSDBViewModel
                                    ) {
                                        if (viewModel.contextUI == ContextUI.ADD_THEME_QUESTION_ANSWER ||
                                            viewModel.contextUI == ContextUI.ADD_THEME_PREMIUM_QUESTION_ANSWER
                                        ) {
                                            val theme =
                                                selectedItems.first().rawObj.firstOrNull { it is ThemeDB } as? ThemeDB
                                            if (viewModel.contextUI == ContextUI.ADD_THEME_QUESTION_ANSWER &&
                                                theme != null &&
                                                theme.id == "610"
                                            )
                                                showQuestionAnswerDialog = true
                                            else
                                                showQuestionAnswerThemeDialog(
                                                    viewModel = viewModel,
                                                    context = context,
                                                    itemsUI = selectedItems.first().rawObj,
                                                    onValidationError = { message ->
                                                        validationErrorMessage = message
                                                    },
                                                    onSavedSuccess = {
                                                        showSavedMessage = true
                                                    },
                                                    onRepeatComplaint = { themeName, createdAtSeconds, onConfirm ->
                                                        repeatComplaintDialogState =
                                                            RepeatComplaintDialogState(
                                                                themeName = themeName,
                                                                createdAtSeconds = createdAtSeconds,
                                                                onConfirm = onConfirm
                                                            )
                                                    }
                                                )//                                                showQuestionAnswerThemeDialog(
//                                                    context = context,
//                                                    itemsUI = selectedItems.first().rawObj
//                                                )
                                        } else {
                                            (context as? Activity)?.setResult(Activity.RESULT_OK)
                                            (context as? Activity)?.finish()
                                        }
                                    }
                                } else {
                                    showAditionalWorkDialog = true
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors =
                                if (selectedItems.isNotEmpty())
                                    ButtonDefaults.buttonColors(
                                        containerColor = colorResource(
                                            id = R.color.orange
                                        )
                                    )
                                else
                                    ButtonDefaults.buttonColors(
                                        containerColor =
                                            if (viewModel.contextUI != ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER) Color.Gray
                                            else
                                                colorResource(
                                                    id = R.color.blue
                                                )
                                    ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                        ) {
                            val titleText = if (
                                viewModel.contextUI != ContextUI.WP_DATA &&
                                viewModel.contextUI != ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER
                            ) {
                                val textRes =
                                    if (viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER ||
                                        viewModel.contextUI == ContextUI.TOVAR_FROM_TOVAR_TABS
                                    ) {
                                        "${stringResource(id = R.string.ui_choice_action)} "
                                    } else {
                                        "${stringResource(id = R.string.ui_choice)} "
                                    }
                                textRes + if (selectedItems.isNotEmpty()) "(${selectedItems.size})" else ""
                            } else {
                                "${stringResource(id = R.string.ui_add_job)} " +
                                        if (selectedItems.isNotEmpty()) "(${selectedItems.size})" else ""
                            }

                            Text(text = titleText)
                        }
                    }

                }

                if (viewModel.contextUI == ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER)
                    LaunchedEffect(dataItemsUI.size) {
                        cronchikViewModel.updateBadge(1, dataItemsUI.size)
                    }

                if (viewModel.modeUI == ModeUI.FILTER_SELECT && viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER) {
                    LaunchedEffect(dataItemsUI) {
                        val selectedCount = dataItemsUI.count { it.selected }
                        if (selectedCount == 0)
                            cronchikViewModel.updateBadge(0, selectedCount)

                        val confirmedList: List<Long> =
                            dataItemsUI
                                .asSequence()
                                .filter { it.selected }
                                .flatMap { it.rawObj.asSequence() }
                                .mapNotNull { it as? WpDataDB }
                                .map { wp -> wp.id }
                                .distinct()
                                .toList()

                        ScrollDataHolder.instance().addIdsWithClear(confirmedList)
                    }
                }

                // Как только пришёл pendingId И список обновился — скроллим к индексу
                LaunchedEffect(pendingId, dataItemsUI) {
                    val target = pendingId ?: return@LaunchedEffect

                    val indexInData = dataItemsUI.indexOfFirst { it.stableId == target }
                    if (indexInData < 0) return@LaunchedEffect

//                    val item = dataItemsUI[indexInData]
//
//                    // достаём WpData из rawObj (если он там есть)
//                    val wpData: WpDataDB? = item.rawObj
//                        .firstNotNullOfOrNull { (it as? WpDataDB) }
//
//                    wpData?.let {
//                        val current = uiState.filters
//                        if (current != null) {
//                            viewModel.updateFilters(current.copy(searchText = it.addr_txt))
//                            FilteringDialogDataHolder.instance().filters = current
//                        }
//                    }
                    // тут wpData уже есть (или null)
                    // например:
                    // wpData?.let { ... }
                    withFrameNanos { }
                    val indexToScroll = headerCount + indexInData
                    listState.animateScrollToItem(indexToScroll, scrollOffset = topOffsetPx)

                    pendingId = null
                }

//                LaunchedEffect(pendingId, dataItemsUI) {
//                    val target = pendingId ?: return@LaunchedEffect
//                    // Находим индекс по stableId
//                    val indexInData = dataItemsUI.indexOfFirst { it.stableId == target }
//
//                    if (indexInData >= 0) {
//                        // ждём один кадр, чтобы LazyColumn промерилась
//                        withFrameNanos { }
//                        val indexToScroll = headerCount + indexInData
//                        // Анимируем скролл
//                        listState.animateScrollToItem(indexToScroll, scrollOffset = topOffsetPx)
//                        // сбрасываем ожидание
//                        pendingId = null
//                    }
//                }

            }
// Оверлейная «летающая» копия
            flying?.let { f ->
                // animatables в пикселях
                val y = remember { Animatable(f.startOffset.y.toFloat()) }
                val x = remember { Animatable(f.startOffset.x.toFloat()) }
                val alpha = remember { Animatable(1f) }
                val scale = remember { Animatable(1f) }

                LaunchedEffect(f.item, f.startOffset) {
                    // цель по Y — улететь за верх экрана (в пикселях)
                    val targetY = -(f.startOffset.y + f.size.height).toFloat()

                    // Вариант A: фиксированное смещение влево, например 80.dp
                    val deltaPxA = with(density) { 180.dp.toPx() }

                    // Вариант B: относительное смещение, например 20% от начальной позиции X
                    val deltaPxB = (f.startOffset.x * 0.2f)

                    // Выбери delta (A или B)
                    val deltaX = with(density) { 180.dp.toPx() }

                    // Если хочешь, чтобы объект мог улететь полностью за экран влево, можно убрать coerceAtLeast:
                    val targetX =
                        (f.startOffset.x - deltaX) // .coerceAtLeast(0f) // убери coerceAtLeast если нужно уход за левый край

                    // Параллельная анимация
                    coroutineScope {
                        launch {
                            y.animateTo(
                                targetValue = targetY,
                                animationSpec = tween(
                                    durationMillis = 2600,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                        launch {
                            x.animateTo(
                                targetValue = targetX,
                                animationSpec = tween(
                                    durationMillis = 2600,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                        launch {
                            alpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 1900, delayMillis = 1200)
                            )
                        }
                        launch {
                            scale.animateTo(0.01f, tween(1500))
                        }
                    }

                    // после завершения анимации — убрать копию
                    flying = null
                }

                Box(
                    modifier = Modifier
                        .zIndex(100f)
                        // <- здесь нужно использовать текущие значения animatable (x.value и y.value)
                        .offset { IntOffset(x.value.roundToInt(), y.value.roundToInt()) }
                        .requiredSize(
                            with(density) { f.size.width.toDp() },
                            with(density) { f.size.height.toDp() }
                        )
                        .alpha(alpha.value)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }
                ) {
                    ItemUI(
                        item = f.item,
                        visibilityColumName = visibilityColumName,
                        settingsItemUI = uiState.settingsItems,
                        contextUI = viewModel.modeUI,
                        onClickItem = {},
                        onLongClickItem = {},
                        onClickItemImage = {},
                        onMultipleClickItemImage = { _, _ -> },
                        onCheckItem = { _, _ -> },
                        onClickProductCode = { clickedItem, fieldValue, action ->
                            viewModel.onClickProductCode(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                action = action,
                                context = context
                            )
                        },
                        onLongClickProductCode = { clickedItem, fieldValue, action ->
                            viewModel.onLongClickProductCode(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                action = action,
                                context = context
                            )
                        },
                        onProductCodeTakePhoto = { clickedItem ->
                            viewModel.onProductCodeTakePhoto(clickedItem, context)
                        },
                        onClickImageComment = { clickedItem, fieldValue ->
                            viewModel.onClickImageComment(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                context = context
                            )
                        }
                    )
                }
                disappearingKey = f.item.stableId
            }

            // === Оверлей «призрак», который двигаем пальцем ===
            dragging?.let { d ->
                Box(
                    modifier = Modifier
                        .zIndex(100f)
                        .offset {
                            IntOffset(
                                d.offset.value.x.roundToInt(),
                                d.offset.value.y.roundToInt()
                            )
                        }
                        .requiredSize(
                            with(density) { d.size.width.toDp() },
                            with(density) { d.size.height.toDp() }
                        )
                        .graphicsLayer {
                            // лёгкое «поднятие» в воздух
                            scaleX = 1.03f
                            scaleY = 1.03f
                            shadowElevation = 10f
                        }
                ) {
                    ItemUI(
                        item = d.item,
                        visibilityColumName = visibilityColumName,
                        settingsItemUI = uiState.settingsItems,
                        contextUI = viewModel.modeUI,
                        onClickItem = {},
                        onLongClickItem = {},
                        onClickItemImage = {},
                        onMultipleClickItemImage = { _, _ -> },
                        onCheckItem = { _, _ -> },
                        onClickProductCode = { clickedItem, fieldValue, action ->
                            viewModel.onClickProductCode(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                action = action,
                                context = context
                            )
                        },
                        onLongClickProductCode = { clickedItem, fieldValue, action ->
                            viewModel.onLongClickProductCode(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                action = action,
                                context = context
                            )
                        },
                        onProductCodeTakePhoto = { clickedItem ->
                            viewModel.onProductCodeTakePhoto(clickedItem, context)
                        }
                    )
                }
            }

            // === Оверлей «сжатие и исчезновение» после отпускания ===
            shrinking?.let { s ->
                val scale = remember { Animatable(1f) }
                val alpha = remember { Animatable(1f) }

                LaunchedEffect(s.item, s.startOffset) {
                    coroutineScope {
                        launch { scale.animateTo(0.1f, tween(550)) }
                        launch { alpha.animateTo(0f, tween(550)) }
                    }
                    shrinking = null
                }

                Box(
                    modifier = Modifier
                        .zIndex(199f)
                        .offset { IntOffset(s.startOffset.x, s.startOffset.y) }
                        .requiredSize(
                            with(density) { s.size.width.toDp() },
                            with(density) { s.size.height.toDp() }
                        )
                        .graphicsLayer {
                            this.alpha = alpha.value
                            scaleX = scale.value
                            scaleY = scale.value
                        }
                ) {
                    ItemUI(
                        item = s.item,
                        visibilityColumName = visibilityColumName,
                        settingsItemUI = uiState.settingsItems,
                        contextUI = viewModel.modeUI,
                        onClickItem = {},
                        onLongClickItem = {},
                        onClickItemImage = {},
                        onMultipleClickItemImage = { _, _ -> },
                        onCheckItem = { _, _ -> },
                        onClickProductCode = { clickedItem, fieldValue, action ->
                            viewModel.onClickProductCode(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                action = action,
                                context = context
                            )
                        },
                        onLongClickProductCode = { clickedItem, fieldValue, action ->
                            viewModel.onLongClickProductCode(
                                itemUI = clickedItem,
                                fieldValue = fieldValue,
                                action = action,
                                context = context
                            )
                        },
                        onProductCodeTakePhoto = { clickedItem ->
                            viewModel.onProductCodeTakePhoto(clickedItem, context)
                        }
                    )
                }
            }
        }
    }



    if (showAdditionalContent) {
        Log.e("showAdditionalContent", "+")
        Log.e("showAdditionalContent", "showAdditionalContent: ${uiState.items.size}")
        viewModel.onClickAdditionalContent()
        showAdditionalContent = false

        viewModel.requestFlyByStableId(4060381953L)

        if ((viewModel.typeWindow ?: "").equals("full", true))
            MessageDialog(
                title = "Недоступно",
                status = DialogStatus.ALERT,
                message = "Цей розділ перебуває у стадії розробки",
                onDismiss = {
                    showMapsDialog = false
                },
                onConfirmAction = {
                    showMapsDialog = false
                }
            )
    }

    // settings
    AnchoredAnimatedDialog(
        visible = showSettingsDialog,
        anchorRect = settingsBtnRect,
        onClosed = { settingPulse.pulse() },
        onDismissRequest = { showSettingsDialog = false }
    ) { requestClose ->
        SettingsDialog(
            viewModel = viewModel,
            onDismiss = requestClose
        )
    }

    // sorting
    AnchoredAnimatedDialog(
        visible = showSortingDialog,
        anchorRect = sortingBtnRect,
        onClosed = { sortingPulse.pulse() },
        onDismissRequest = { showSortingDialog = false }
    ) { requestClose ->
        SortingDialog(
            viewModel = viewModel,
            onDismiss = requestClose
        )
    }

    // filter
    AnchoredAnimatedDialog(
        visible = showFilteringDialog,
        anchorRect = filterBtnRect,
        onClosed = { filterPulse.pulse() },
        onDismissRequest = {
            showFilteringDialog = false
            filtredElementAnimation = false
        }
    ) { requestClose ->
        FilteringDialog(
            viewModel,
            onDismiss = requestClose,
            onChanged = {
                viewModel.updateFilters(it)
                showFilteringDialog = false
                filtredElementAnimation = false
            },
            filtredElementAnimation = filtredElementAnimation
        )
    }

    // maps
    AnchoredAnimatedDialog(
        visible = showMapsDialog,
        anchorRect = mapsBtnRect,
        onDismissRequest = { showMapsDialog = false },
        onClosed = {
            mapsPulse.pulse()
            if (viewModel.finishOnMapsDismiss) {
                viewModel.finishOnMapsDismiss = false
                (context as? Activity)?.finish()
            }
        }
    ) { requestClose ->
        // биндим текущий requestClose
        DisposableEffect(requestClose) {
            mapsCloseController.bind(requestClose)
            onDispose { mapsCloseController.unbind() }
        }

        MapsDialog(
            mainViewModel = viewModel,
            onDismiss = requestClose,
            onOpenContextMenu = { wp, ctxUI, option ->
                viewModel.openUFMDSelector(wp.addr_id.toString(), option)
            }
        )
    }

    if (viewModel.contextUI == ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER) {
        var oneTimeShow by remember { mutableStateOf(true) }
        LaunchedEffect(oneTimeShow) {
            oneTimeShow = false
            delay(50)
            if (!viewModel.blockMapsForAdditionalWork.value)
                showMapsDialog = true
        }
    }

    if (viewModel is SamplePhotoSDBViewModel) {
        val warehouseProductAvailable by viewModel.warehouseProductAvailable.collectAsState()
        val sampleSelectionHintVisible by viewModel.sampleSelectionHintVisible.collectAsState()
        val isWarehouseSample = viewModel.requiresWarehouseAvailability
        if (isWarehouseSample && warehouseProductAvailable == null) {
            var pendingWarehouseChoice by rememberSaveable(viewModel.dataJson) {
                mutableStateOf<String?>(null)
            }
            val question = remember(viewModel, viewModel.dataJson) {
                viewModel.getWarehouseAvailabilityQuestion()
            }
            MessageDialog(
                title = "Наявність товару на складі",
                message = question,
                status = DialogStatus.EMPTY,
                fontSizeOffsetSp = 2f,
                onDismiss = {
                    // Без відповіді не відкриваємо вибір зразків без потрібного фільтра.
                    if (viewModel.warehouseProductAvailable.value == null) {
                        (context as? Activity)?.finish()
                    }
                },
                okButtonName = "ОК",
                onConfirmAction = {
                    when (pendingWarehouseChoice) {
                        "available" -> viewModel.setWarehouseProductAvailable(true)
                        "unavailable" -> viewModel.setWarehouseProductAvailable(false)
                    }
                },
                singleChoice = MessageDialogSingleChoice(
                    options = listOf(
                        MessageDialogChoice("available", "Так, товар є в наявності"),
                        MessageDialogChoice("unavailable", "Ні, товару на складі немає")
                    ),
                    selectedKey = pendingWarehouseChoice,
                    onSelected = { pendingWarehouseChoice = it }
                )
            )
        } else if (sampleSelectionHintVisible) {
            MessageDialog(
                title = "Інформація",
                subTitle = if (isWarehouseSample) "Образец фото товара на складе"
                    else "Образец фотоотчета",
                message = "Выберите образец на основании которого будете делать свой фотоотчет",
                status = DialogStatus.NORMAL,
                onDismiss = { viewModel.dismissSampleSelectionHint() },
                okButtonName = "ОК",
                onConfirmAction = {},
                showCheckbox = true,
                onCheckboxChanged = { viewModel.setSampleSelectionHintHidden(it) }
            )
        }
    }

    if (showKostilDialog) {

        val selectedCount = dataItemsUI_.size

        MessageDialog(
            title = "Додатковий заробіток",
            status = DialogStatus.NORMAL,
            subTitle = "Базовий мерчендайзинг",
            message = "Отобрано $selectedCount посещений. Кликнув на любом из них, вы сможете получить развернутую информацию о нем и подать заявку на выполнение этой работы.",     // ← тело подсказки по сценарию
            onDismiss = { viewModel.hideKostilDialog() },
            okButtonName = "Ok",
            onConfirmAction = { viewModel.hideKostilDialog() }
        )

    }

//    if (showEmptyDataDialog || showEmptyDataDialogLocal) {
//        if (viewModel.contextUI == ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER
//            || viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER
//            || viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER_MULT
//            || viewModel.contextUI == ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER_MULT
//        ) {
//            var clickEmulator = true
//            MessageDialog(
//                title = "Відсутні дані",
//                status = DialogStatus.NORMAL,
//                subTitle = "Cповіщення системи",
//                message = "На жаль нема даних (елементів) котрі б задовільнили поточним налаштуванням фільтрів. Спробуйте змінити такі обмеження (у формі 'фільтри'), або зверніться до свого <a href=\"app://click\">керівника</a>, чи оператора <a href=\"app://click\">служби підтримки</a>",
//                onDismiss = {
//                    viewModel.hideShowEmptyDataDialog()
//                    showEmptyDataDialogLocal = false
//                },
//                okButtonName = "Ok",
//                onTextLinkClick = {
////                val intent = Intent(Intent.ACTION_DIAL).apply {
//                    val tel = if (clickEmulator)
//                        "0674492161" else "0672261895"
//                    clickEmulator = !clickEmulator
//                    Globals.telephoneCall(context, tel)
////                    data = Uri.parse("tel:${Globals.HELPDESK_PHONE_NUMBER}")
////                    data = Uri.parse("tel:${Globals.HELPDESK_PHONE_NUMBER}")
////                }
////                activity.startActivity(intent)
//                },
//                onConfirmAction = {
//                    viewModel.hideShowEmptyDataDialog()
//                    showEmptyDataDialogLocal = false
//                }
//            )
//        }
//    }


    if (showSortingDataDialogLocal) {
        viewModel.setShowActivityFilter()
        val sharedPref = context.getSharedPreferences(context.packageName, Context.MODE_PRIVATE)
        val isChecked = sharedPref.getBoolean("checkboxPrefKey", false);
        if (!isChecked)
            MessageDialog(
                title = stringResource(R.string.title_0),
                status = DialogStatus.NORMAL,
                subTitle = "Новые работы",
                message = "Сейчас в плане работ Вы видите (отмечены желтым) те новые работы, которые Вам переданы после обработки Вашей заявки. Для того, чтобы посмотреть все работы, установите <a href=\"app://click\">фильтр</a> \"отмеченные\" в положение \"<a href=\"app://click\">все</a>\".",
                onDismiss = { showSortingDataDialogLocal = false },
                okButtonName = "Ok",
                showCheckbox = true,
                onCheckboxChanged = { checked ->
                    sharedPref.edit().putBoolean("checkboxPrefKey", checked).apply()
                },
                onTextLinkClick = {
                    showFilteringDialog = true
                    filtredElementAnimation = true
                    showSortingDataDialogLocal = false
                },
                onConfirmAction = { showSortingDataDialogLocal = false }
            )
    }
    if (showToolTipDialog) {
        if (viewModel is SamplePhotoSDBViewModel) {
            val lessonId = when (viewModel.contextUI){
                ContextUI.SAMPLE_PHOTO_FROM_OPTION_141360 -> 10395
                ContextUI.SAMPLE_PHOTO_FROM_OPTION_135158,
                ContextUI.SAMPLE_PHOTO_FOR_PRODUCT_GALLERY -> 10394
                else -> 0
            }
            val data = RealmManager.getLesson(lessonId)
            if (data != null) {
                val dialogLesson = DialogData(context)
                dialogLesson.setTitle("Підказка")
                dialogLesson.setText(data.comments)
                dialogLesson.show()
            } else {
                Toast.makeText(context, "Для цієї сторінки урок ще не створено.", Toast.LENGTH_LONG)
                    .show()
            }

        } else
            MessageDialog(
                title = "Довідка",
                status = DialogStatus.NORMAL,
                subTitle = "Додатковий заробіток",
                message = "У цьому розділі, ви можете обрати (позначити) ті візити, роботу з котрими ви хочете виконати. За замовчуванням позначені усі візити. Натиснувши кнопку 'Подати замовлення' ви ініціюєте процес передачі цих робіт з розділу 'Додатковий заробіток' до розділу 'План робіт'. Потім, у родiлi розділу 'План робіт', Ви зможете почати їх виконувати, і отримати за це гроші.",
                onDismiss = { showToolTipDialog = false },
                okButtonName = "Ok",
                onConfirmAction = { showToolTipDialog = false }
            )
    }

    if (showAditionalWorkDialog) {
        val isAdditional = (viewModel.contextUI == ContextUI.TOVAR_FROM_TOVAR_TABS)
        val textAdd =
            if (isAdditional) "роботи по котрим хочете виконати" else
                "дію з якими хочете виконати"
        MessageDialog(
            title = if (isAdditional) "Додатковий заробіток" else "План робiт",
            status = DialogStatus.NORMAL,
            subTitle = "Оберіть візити",
            message = "Спочатку встановіть позначки на тих відвідуваннях, $textAdd. Для цього клікніть у кружечках розташованих у правому верхньому куті кожного відвідування",
            onDismiss = { showAditionalWorkDialog = false },
            okButtonName = "Ok",
            onConfirmAction = { showAditionalWorkDialog = false }
        )
    }

    if (showCustomAditionalConfirmDialog) {
        val dossierSotrSDBList =
            RoomManager.SQL_DB.dossierSotrDao().getData(null, 1367L, null)
        val sotrudnikDistance = (dossierSotrSDBList.maxOfOrNull { it.examId }?.toFloat() ?: 3000f)
        fun formatDistance(m: Float): String {
            val mm = m.toInt()
            return if (mm < 1000) {
                "$mm м"
            } else {
                val km = mm / 1000f
                // 10.0 км, 3.5 км и т.п.
                val text = if (km % 1f == 0f) km.toInt().toString() else String.format("%.1f", km)
                "$text км"
            }
        }

        MessageDialog(
            title = "План работ",
            status = DialogStatus.NORMAL,
            subTitle = "Добавить новую работу",
            message = "Используя этот инструмент, вы можете создать новый визит и выполнить по нему работы. <br>" +
                    "Внимание! Список адресов будет предложен в радиусе " +
                    "3км " +
//                    "${formatDistance(sotrudnikDistance)} " +
                    "от вашего текущего место положения.<br>" +
                    "Если нужного адреса в списке нет, обратитесь за помощью к своему руководителю или <a href=\"app://click\">службу поддержки</a>.",
            okButtonName = "Добавить",
            cancelButtonName = "Отмена",
            onDismiss = {
                showCustomAditionalConfirmDialog = false
            },
            onTextLinkClick = {
                Globals.telephoneCall(context, "+380674491265")
            },
            onCancelAction = {
                showCustomAditionalConfirmDialog = false
            },
            onConfirmAction = {
                showCustomAditionalConfirmDialog = false
                openCustomAditionalDialogAfterLoading()
            }
        )
    }

    if (showCustomAditionalDialog) {
        CustomAditionalDialog(
            title = "Добавить новую работу",
            subTitle = "Шаблон формы для создания новой работы.\n" +
                    "Укажите дату, адрес и заказ (шаблон) по которым вы хотите сформировать и выполнить новый визит.",
            onDismiss = {
                closeCustomAditionalDialog()
            },
            actions = {
                CustomAditionalDialogButton(
                    text = "Закрыть",
                    onClick = {
                        closeCustomAditionalDialog()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                )

                CustomAditionalDialogButton(
                    text = "Сохранить",
                    onClick = {
                        submitCustomAditionalVisit()
                    },
                    colorResId = R.color.orange,
                    enabled = !customAditionalSubmitInProgress,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp)
                )
            }
        ) {
            CustomAditionalWorkForm(
                executorFirm = customAditionalExecutorFirm,
                customer = customAditionalCustomer,
                date = customAditionalDate,
                address = customAditionalAddress,
                order = customAditionalOrder,
                onDateSelected = { selectedDate, selectedDateYmd ->
                    customAditionalDate = selectedDate
                    customAditionalDateYmd = selectedDateYmd
                },
                onAddressClick = {
                    val addressSubtitle =
                        "Адреса по которым вы можете создать новый визит. Если нужного адреса в списке нет, обратитесь за помощью к своему руководителю или службу поддержки."
                    CustomAditionalAddressSelectionHolder.set(
                        id = customAditionalAddressId.takeIf { it.isNotBlank() },
                        name = customAditionalAddress.takeIf { it.isNotBlank() }
                    )
                    CustomAditionalAddressSelectionHolder.configureMapSelection(
                        subtitle = addressSubtitle,
                        distanceMeters = CUSTOM_ADITIONAL_ADDRESS_MAP_DISTANCE_METERS
                    )
                    launchFeaturesActivity(
                        launcher = launcher,
                        context = context,
                        viewModelClass = AddressSDBViewModel::class,
                        modeUI = ModeUI.ONE_SELECT,
                        contextUI = ContextUI.DEFAULT,
                        title = "Адрес",
                        subTitle = addressSubtitle,
                        origin = null
                    )
                },
                onOrderClick = {
                    CustomAditionalOrderSelectionHolder.set(
                        id = customAditionalOrderId.takeIf { it.isNotBlank() },
                        name = customAditionalOrder.takeIf { it.isNotBlank() }
                    )
                    launchFeaturesActivity(
                        launcher = launcher,
                        context = context,
                        viewModelClass = OrderDataSDBViewModel::class,
                        modeUI = ModeUI.ONE_SELECT,
                        contextUI = ContextUI.DEFAULT,
                        title = "Заказ",
                        subTitle = "Выберите заказ для новой работы",
                        origin = null
                    )
                }
            )
        }
    }

    customAditionalSubmitDialogState?.let { dialogState ->
        MessageDialog(
            title = dialogState.title,
            status = dialogState.status,
            subTitle = dialogState.subTitle,
            message = dialogState.message,
            okButtonName = "Ok",
            onDismiss = { customAditionalSubmitDialogState = null },
            onTextLinkClick = dialogState.onTextLinkClick,
            onConfirmAction = { customAditionalSubmitDialogState = null }
        )
    }

    additionalEarningsDialogState?.let { dialogState ->
        val wpList = dialogState.wpList
        val single = wpList.size == 1
        val wp = wpList.firstOrNull()
        fun htmlText(value: Any?): String =
            android.text.Html.escapeHtml(value?.toString().orEmpty())

        val dialogSubTitle =
            if (single) wp?.addr_txt.orEmpty() else wpList.firstOrNull()?.addr_txt.orEmpty()
        Log.e("additionalEarningsDialogData", "start")
        MessageDialog(
            title = "Додатковий заробіток",
            status = DialogStatus.NORMAL,
            subTitle = dialogSubTitle,
            message = if (single && wp != null) {
                String.format(
                    "Подати заявку на виконання цієї роботи<br>" +
                            "Відвідування від %s<br>" +
                            "Клієнт: %s<br>" +
                            "Адреса: %s<br>" +
                            "Премія (план): %s грн.<br>" +
                            "СКЮ (кількість товарних позицій): %s<br>" +
                            "Середній час роботи: %s хв",
                    htmlText(wp.dt?.time?.let { Clock.getHumanTime_dd_MMMM(it) } ?: "-"),
                    htmlText(wp.client_txt),
                    htmlText(wp.addr_txt),
                    htmlText(wp.cash_ispolnitel),
                    htmlText(wp.sku),
                    htmlText(wp.duration)
                )
            } else {
                "Подати заявку на виконання обранних ${wpList.size} робiт за цією адресою?"
            },
            okButtonName = "Выполнять всегда",
            cancelButtonName = "Выполнить один раз",
            onDismiss = {
                viewModel.clearAdditionalEarningsDialog()
            },
            onConfirmAction = {
                viewModel.clearAdditionalEarningsDialog()
                if (!hasInternet) {
                    pendingMainDialog = true
                    viewModel.showServerIssueDialog(
                        wpDataList,
                        ServerIssueScenario.INTERNET_DISABLED
                    )
                } else {
                    if (single && wp != null) {
                        viewModel.doAcceptOneTime(wp = wp, true)
                    } else {
                        viewModel.doAcceptOneTime(wpList = wpList, true)
                    }
                }
            },
            onCancelAction = {
                viewModel.clearAdditionalEarningsDialog()
                if (!hasInternet) {
                    pendingMainDialog = true
                    viewModel.showServerIssueDialog(
                        wpDataList,
                        ServerIssueScenario.INTERNET_DISABLED
                    )
                } else {
                    if (single && wp != null) {
                        viewModel.doAcceptOneTime(wp = wp)
                    } else {
                        viewModel.doAcceptOneTime(wpList = wpList)
                    }
                }
            }
        )
        Log.e("additionalEarningsDialogData", "final")
    }

    if (viewModel is AchievementsSDBViewModel &&
        (context as? Activity)?.intent?.getBooleanExtra(EXTRA_ONE_TIME_PAYMENT_INCREASE, false) == true
    ) {
        OneTimePaymentIncreaseDialogs(viewModel)
    }

    if (showQuestionAnswerDialog) {
        val theme = ThemeRealm.getThemeById("610")
        var pendingPaymentIncreaseChoice by rememberSaveable(viewModel.dataJson) {
            mutableStateOf<String?>(null)
        }
        var isOneTimePaymentIncrease by rememberSaveable(viewModel.dataJson) {
            mutableStateOf<Boolean?>(null)
        }
        theme?.let {
            if (isOneTimePaymentIncrease == null) {
                val choiceTitle = remember {
                    ThemeRealm.getThemeById("610")?.nm?.takeIf { name -> name.isNotBlank() } ?: it.nm
                }
                MessageDialog(
                    title = choiceTitle,
                    status = DialogStatus.NORMAL,
                    message = "Вы хотите повышение оплаты РАЗОВОЕ (переработка) или на ПОСТОЯННОЙ основе?",
                    okButtonName = "ОК",
                    onDismiss = {
                        // MessageDialog also dismisses after confirmation; keep the next step open.
                        if (isOneTimePaymentIncrease == null) showQuestionAnswerDialog = false
                    },
                    onConfirmAction = {
                        isOneTimePaymentIncrease = when (pendingPaymentIncreaseChoice) {
                            "one_time" -> true
                            "permanent" -> false
                            else -> null
                        }
                    },
                    singleChoice = MessageDialogSingleChoice(
                        options = listOf(
                            MessageDialogChoice("one_time", "Разовое (переработка)"),
                            MessageDialogChoice("permanent", "На постоянной основе")
                        ),
                        selectedKey = pendingPaymentIncreaseChoice,
                        onSelected = { choice -> pendingPaymentIncreaseChoice = choice }
                    )
                )
            } else if (isOneTimePaymentIncrease == true) {
                OneTimePaymentIncreaseEntry(viewModel, it.nm, it.comment) {
                    showQuestionAnswerDialog = false
                }
            } else QuestionAnswerDialog(
                viewModel = viewModel,
                state = QuestionAnswerDialogUiState(
                    address = "повна адреса",
                    client = "РОга и Копыта",
                    dad2 = "только для отладки",
                    isOneTimePaymentIncrease = isOneTimePaymentIncrease == true
                ),
                themeTitle = it.nm,
                themeComment = it.comment,
                hint = "Введіть значення",
                onDismiss = {
                    showQuestionAnswerDialog = false
                },
                onSave = { _: String ->
                    showQuestionAnswerDialog = false
                },
                preparedSnapshot = null
            )
        }
    }

    repeatComplaintDialogState?.let { dialogState ->
        MessageDialog(
            title = "Повторне звернення",
            status = DialogStatus.ALERT,
            message =
                "За темою ${dialogState.themeName.ifBlank { "Без назви" }} " +
                        "по цій ТТ звернення вже було створено " +
                        "${formatComplaintDate(dialogState.createdAtSeconds)}. " +
                        "Створити нову скаргу?",
            okButtonName = "Так",
            cancelButtonName = "Ні",
            onDismiss = {
                repeatComplaintDialogState = null
            },
            onCancelAction = {
                repeatComplaintDialogState = null
            },
            onConfirmAction = {
                val confirmAction = dialogState.onConfirm

                repeatComplaintDialogState = null
                confirmAction()
            }
        )
    }

    validationErrorMessage?.let { message ->
        MessageDialog(
            title = "Данные не сохранены",
            subTitle = "Перевірте дані",
            status = DialogStatus.ALERT,
            message = message,
            okButtonName = "Ок",
            onDismiss = {
                validationErrorMessage = null
            },
            onConfirmAction = {
                validationErrorMessage = null
            }
        )
    }

    if (showSavedMessage) {
        MessageDialog(
            title = "Отзыв подан",
            subTitle = "Спасибо!",
            status = DialogStatus.NORMAL,
            message = "Благодаря анализу вашего мнения мы сможем улучшить работу нашего предприятия и тем самым увеличить ваши доходы!",
            okButtonName = "Ок",
            onDismiss = {
                showSavedMessage = false
                (context as? Activity)?.setResult(Activity.RESULT_OK)
                (context as? Activity)?.finish()
            },
            onConfirmAction = {
                showSavedMessage = false
                (context as? Activity)?.setResult(Activity.RESULT_OK)
                (context as? Activity)?.finish()
            }
        )
    }
}

//var index = 0


@Stable
@Composable
fun ItemUI(
    item: DataItemUI,
    settingsItemUI: List<SettingsItemUI>,
    visibilityColumName: Int,
    contextUI: ModeUI,
    showRoundCheckbox: Boolean = true,
    onClickItem: (DataItemUI) -> Unit,
    onLongClickItem: (DataItemUI) -> Unit,
    onClickItemImage: (DataItemUI) -> Unit,
    onMultipleClickItemImage: (DataItemUI, Int) -> Unit,
    onCheckItem: (Boolean, DataItemUI) -> Unit,
    onClickProductCode: (DataItemUI, FieldValue, ClickTextAction) -> Unit,
    onLongClickProductCode: (DataItemUI, FieldValue, ClickTextAction) -> Unit,
    productCodeExpanded: Boolean = false,
    productCodeRows: List<ProductCodeEditorRowUi> = emptyList(),
    onProductCodeMinus: ((String) -> Unit)? = null,
    onProductCodePlus: ((String) -> Unit)? = null,
    onProductCodeValueChange: ((String, String) -> Unit)? = null,
    onProductCodeValue2Change: ((String, String) -> Unit)? = null,
    onProductCodeTakePhoto: ((DataItemUI) -> Unit)? = null,
    onClickImageComment: (DataItemUI, FieldValue) -> Unit = { _, _ -> },
    loadingImageIndexes: Set<Int> = emptySet(),
    imageDisplayMode: ImageDisplayMode = ImageDisplayMode.DEFAULT,
    imageOverlayTextKeys: List<String> = DEFAULT_IMAGE_OVERLAY_TEXT_KEYS
) {
//    index++
//    Globals.writeToMLOG("INFO", "MainUI.ItemUI", "index: $index")

    // ✅ всегда считаем актуальный список видимых полей
//    val visibleFields = item.fields.filter { field ->
//        if (field.key == "image_comment") return@filter true
//        if (field.key == "option_code") return@filter true
//        if (field.key == "tovar_total_count") return@filter true
//        val setting = settingsItemUI.firstOrNull {
//            it.key.equals(field.key, ignoreCase = true)
//        }
//        setting?.isEnabled == true
//    }
    val rawObj = item.rawObj.firstOrNull()
    val reportPhotos = LocalReportPhotos.current
    val photoId = CatalogPhotoLoader.id(rawObj, reportPhotos)
    var inViewport by remember(photoId) { mutableStateOf(false) }
    val trackPhoto = if (photoId == null) Modifier else Modifier.onGloballyPositioned {
        inViewport = !it.boundsInWindow().isEmpty
    }
    val visiblePhoto = photoId != null && inViewport && LocalWindowInfo.current.isWindowFocused
    val photoPath = (if (reportPhotos) (rawObj as? StackPhotoDB)?.photo_num else null)
        ?: item.images?.firstOrNull()
    val imageCommentKeys = rawObj?.getCommentsForImageKeys().orEmpty()

    val visibleFields = item.fields.filter { field ->
        if (imageCommentKeys.any { it.equals(field.key, ignoreCase = true) }) {
            return@filter false
        }

        if (field.key == "option_code") return@filter true
        if (field.key == "tovar_total_count") return@filter true

        val setting = settingsItemUI.firstOrNull {
            it.key.equals(field.key, ignoreCase = true)
        }

        setting?.isEnabled == true
    }

    val imageCommentFields = imageCommentKeys.mapNotNull { key ->
        item.fields.firstOrNull { field ->
            field.key.equals(key, ignoreCase = true)
        }
    }
    val hasImageField = item.fields.any {
        it.key.equals("id_res_image", ignoreCase = true)
    }
    val appliedImageDisplayMode = if (
        hasImageField &&
        item.images.orEmpty().size <= 1
    ) {
        imageDisplayMode
    } else {
        ImageDisplayMode.DEFAULT
    }
    val checkboxVisible = showRoundCheckbox && (
            contextUI == ModeUI.ONE_SELECT ||
                    contextUI == ModeUI.MULTI_SELECT ||
                    contextUI == ModeUI.FILTER_SELECT
            )

    Box(
        modifier = trackPhoto
            .combinedClickable(
                onClick = { onClickItem(item) },
                onLongClick = { onLongClickItem(item) }
            )
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
            .then(
                Modifier.background(
                    if (item.selected) colorResource(id = R.color.selected_item)
                    else item.modifierContainer?.background ?: Color.White
                )
            )
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            if (item.images?.size == 3) {
                // Новый блок для трех изображений в ряд
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(7.dp)
                ) {
                    item.fields.firstOrNull { it.key.equals("id_res_image", true) }?.let {
                        val images = item.images.take(3)
                        val defaultImage = painterResource(R.drawable.merchik)

                        Row(
                            modifier = Modifier
//                            .padding(end = 5.dp)
                        ) {
                            repeat(3) { index ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(2.dp)
                                        .aspectRatio(1f)
                                        .border(1.dp, Color.LightGray)
                                        .background(Color.White)
                                ) {
                                    val painter = when {
                                        index < images.size -> {
                                            val file = File(images[index])
                                            if (file.exists()) {
                                                rememberAsyncImagePainter(model = file)
                                            } else {
                                                defaultImage
                                            }
                                        }

                                        else -> defaultImage
                                    }

                                    val fields = item.rawObj.firstOrNull()?.getFieldsForOrderOnUI()
                                    when {
                                        fields.isNullOrEmpty() || index >= fields.size || fields[index].isNullOrEmpty() -> {
                                            Image(
                                                painter = painter,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .catalogImageClick(item, index) {
                                                        onMultipleClickItemImage(
                                                            item,
                                                            index
                                                        )
                                                    },
                                                contentScale = ContentScale.Crop
                                            )
                                        }

                                        else -> {
                                            // Получаем базовый текст
                                            val baseText = fields[index].orEmpty()
                                            val modifiedText = if (baseText == "Планограма") {
                                                item.rawObj
                                                    .filterIsInstance<PlanogrammVizitShowcaseSDB>()
                                                    .firstOrNull()
                                                    ?.planogram_id
                                                    ?.let { "$baseText $it" }
                                                    ?: baseText
                                            } else {
                                                baseText
                                            }

                                            ImageWithText(
                                                item = item,
                                                index = index,
                                                painter = painter,
                                                imageText = modifiedText
                                            )
                                            { clickedItem, clickedIndex ->
                                                onMultipleClickItemImage(clickedItem, clickedIndex)
                                            }

                                        }
                                    }
                                    if (index == 0) {
                                        item.rawObj.firstOrNull { it is PlanogrammVizitShowcaseSDB }
                                            ?.let {
                                                it as PlanogrammVizitShowcaseSDB
                                                val text = it.score
                                                Box(
                                                    modifier = Modifier.align(Alignment.TopEnd)
                                                )
                                                {
                                                    TextInStrokeCircle(
                                                        modifier = Modifier
                                                            .clickable { onClickItem(item) }
                                                            .align(Alignment.Center),
                                                        text = text,
                                                        circleColor = Color.Gray,
                                                        textColor = Color.Gray,
                                                        aroundColor =
                                                            if (item.selected) colorResource(id = R.color.selected_item)
                                                            else item.modifierContainer?.background
                                                                ?: Color.White.copy(alpha = 0.5f),
                                                        circleSize = 30.dp,
                                                        textSize = 20f.toPx(),
                                                    )
                                                }
                                            }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (item.images?.size == 2) {
                TwoImagesItemContent(
                    item = item,
                    visibleFields = visibleFields,
                    settingsItemUI = settingsItemUI,
                    visibilityColumName = visibilityColumName,
                    contextUI = contextUI,
                    imageCommentFields = imageCommentFields,
                    loadingImageIndexes = loadingImageIndexes,
                    onMultipleClickItemImage = onMultipleClickItemImage,
                    onClickImageComment = onClickImageComment,
                    onClickProductCode = onClickProductCode,
                    onLongClickProductCode = onLongClickProductCode
                )
            } else if (appliedImageDisplayMode != ImageDisplayMode.DEFAULT) {
                val (path, fetching) = catalogThumbnail(photoId, photoPath, visiblePhoto)
                ImageOnlyItemContent(
                    item = item,
                    path = path,
                    loadingImageIndexes = if (fetching) setOf(0) else loadingImageIndexes,
                    imageOverlayTextKeys = imageOverlayTextKeys,
                    checkboxVisible = checkboxVisible,
                    onClickItemImage = onClickItemImage
                )
            } else
                Row(Modifier.padding(7.dp)) {
                    item.fields.firstOrNull {
                        it.key.equals(
                            "id_res_image",
                            true
                        )
                    }?.let {
                        val idResImage = (it.value.rawValue as? Int)
                            ?: R.drawable.merchik
                        Column(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .width(105.dp)
                                .align(Alignment.Top),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .border(1.dp, Color.LightGray, RoundedCornerShape(4.dp))
                                    .background(Color.White)
                                    .clipToBounds(),
                                contentAlignment = Alignment.Center
                            ) {
                                val (catalogPath, fetching) = catalogThumbnail(photoId, photoPath, visiblePhoto)
                                val images = mutableListOf<Painter>()
                                val paths = if (catalogPath != null) listOf(catalogPath) else item.images
                                if (paths.isNullOrEmpty()) {
                                    images.add(painterResource(idResImage))
                                } else {
                                    paths.forEach { pathImage ->
                                        val file = File(pathImage)
                                        if (file.exists()) {
                                            images.add(
                                                rememberAsyncImagePainter(model = file)
                                            )
                                        } else
                                            images.add(painterResource(idResImage))
                                    }
                                }

                                if (images.size <= 1) {
                                    Image(
                                        painter = images[0],
                                        modifier = Modifier
                                            .padding(2.dp)
                                            .size(100.dp)
                                            .catalogImageClick(item, 0) { onClickItemImage(item) },
                                        contentScale = ContentScale.FillWidth,
                                        contentDescription = null
                                    )
                                    if (fetching || 0 in loadingImageIndexes) {
                                        PhotoLoadingOverlay(
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(100.dp)
                                        )
                                    }
                                } else {
                                    LazyRow {
                                        items(images) { image ->
                                            Image(
                                                painter = image,
                                                modifier = Modifier
                                                    .padding(2.dp)
                                                    .size(100.dp)
                                                    .clickable { onClickItemImage(item) },
                                                contentScale = ContentScale.Fit,
                                                contentDescription = null
                                            )
                                        }
                                    }
                                }
                            }
                            ImageCommentFieldsBlock(
                                item = item,
                                fields = imageCommentFields,
                                onClick = onClickImageComment
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .weight(if (item.images?.size == 3) 1f else 2f)
                    ) {
                        ItemFieldsColumn(
                            item = item,
                            visibleFields = visibleFields,
                            settingsItemUI = settingsItemUI,
                            visibilityColumName = visibilityColumName,
                            contextUI = contextUI,
                            onClickProductCode = onClickProductCode,
                            onLongClickProductCode = onLongClickProductCode
                        )
                    }
                }

            AnimatedVisibility(
                visible = productCodeExpanded && productCodeRows.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                ProductCodeInlineEditor(
                    itemId = item.stableId,
                    rows = productCodeRows,
                    onMinus = { rowId -> onProductCodeMinus?.invoke(rowId) },
                    onPlus = { rowId -> onProductCodePlus?.invoke(rowId) },
                    onValueChange = { rowId, value ->
                        onProductCodeValueChange?.invoke(
                            rowId,
                            value
                        )
                    },
                    onValue2Change = { rowId, value ->
                        onProductCodeValue2Change?.invoke(
                            rowId,
                            value
                        )
                    },
                    onTakePhoto = { onProductCodeTakePhoto?.invoke(item) },
                    photoCount = LocalProductCodePhotoCounts.current[item.rawAs<TovarDB>()?.getiD()] ?: 0
                )
            }
        }
        Column(modifier = Modifier.align(Alignment.TopEnd)) {

            if (checkboxVisible) {
                RoundCheckbox(
                    modifier = Modifier.padding(
                        top = 3.dp,
                        end = 3.dp
                    ),
                    checked = item.selected,
                    aroundColor =
                        if (item.selected) colorResource(id = R.color.selected_item)
                        else item.modifierContainer?.background ?: Color.White,
                    onCheckedChange = { onCheckItem(it, item) }
                )
            }

            item.rawObj.firstOrNull { it is AdditionalRequirementsMarkDB }
                ?.let {
                    it as AdditionalRequirementsMarkDB
                    val text = it.score ?: "0"
                    TextInStrokeCircle(
                        modifier = Modifier.padding(
                            top = 3.dp,
                            end = 3.dp
                        ),
                        text = text,
                        circleColor = if (text == "0") Color.Red else Color.Gray,
                        textColor = if (text == "0") Color.Red else Color.Gray,
                        aroundColor =
                            if (item.selected) colorResource(id = R.color.selected_item)
                            else item.modifierContainer?.background ?: Color.White,
                        circleSize = 30.dp,
                        textSize = 20f.toPx(),
                    )
                }

        }
    }
}

@Composable
private fun catalogThumbnail(id: String?, path: String?, visible: Boolean): Pair<String?, Boolean> {
    if (id == null) return null to false
    return androidx.compose.runtime.key(id, path) {
        var preview by remember { mutableStateOf(path?.takeIf(CatalogPhotoLoader::usable)) }
        var fetching by remember { mutableStateOf(false) }
        LaunchedEffect(visible) {
            if (visible && preview == null) {
                try {
                    delay(150) // Ignore rows that merely pass through during a fling.
                    fetching = true
                    preview = CatalogPhotoLoader.load(id, false).photo_num
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.w("CatalogPhoto", "Preview $id: ${e.message}")
                } finally {
                    fetching = false
                }
            }
        }
        preview to fetching
    }
}

@Composable
private fun ImageOnlyItemContent(
    item: DataItemUI,
    path: String?,
    loadingImageIndexes: Set<Int>,
    imageOverlayTextKeys: List<String>,
    checkboxVisible: Boolean,
    onClickItemImage: (DataItemUI) -> Unit
) {
    val idResImage = (item.fields.firstOrNull {
        it.key.equals("id_res_image", ignoreCase = true)
    }?.value?.rawValue as? Int) ?: R.drawable.merchik
    val painter = imagePainterForPath(
        pathImage = path ?: item.images?.firstOrNull(),
        idResImage = idResImage
    )
    val overlayText = item.primaryImageOverlayText(imageOverlayTextKeys)
    val imagePadding = 7.dp
    val titleEndInset = if (checkboxVisible && item.rawObj.any { it is SamplePhotoSDB }) {
        ROUND_CHECKBOX_SIZE - imagePadding
    } else {
        0.dp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(imagePadding)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(1.dp, Color.LightGray)
                .background(Color.White)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .catalogImageClick(item, 0) { onClickItemImage(item) },
                contentScale = ContentScale.Crop
            )

            overlayText?.let {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.4f),
                                    Color.Transparent
                                )
                            )
                        )
                ) {
                    Text(
                        text = it,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            shadow = Shadow(
                                color = Color.Black,
                                offset = Offset(0f, 0f),
                                blurRadius = 1f
                            )
                        ),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(end = titleEndInset)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (0 in loadingImageIndexes) {
                PhotoLoadingOverlay()
            }
        }
    }
}

@Composable
private fun TwoImagesItemContent(
    item: DataItemUI,
    visibleFields: List<FieldValue>,
    settingsItemUI: List<SettingsItemUI>,
    visibilityColumName: Int,
    contextUI: ModeUI,
    imageCommentFields: List<FieldValue>,
    loadingImageIndexes: Set<Int>,
    onMultipleClickItemImage: (DataItemUI, Int) -> Unit,
    onClickImageComment: (DataItemUI, FieldValue) -> Unit,
    onClickProductCode: (DataItemUI, FieldValue, ClickTextAction) -> Unit,
    onLongClickProductCode: (DataItemUI, FieldValue, ClickTextAction) -> Unit
) {
    val idResImage = (item.fields.firstOrNull {
        it.key.equals("id_res_image", ignoreCase = true)
    }?.value?.rawValue as? Int) ?: R.drawable.merchik

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(2) { index ->
                val painter = imagePainterForPath(
                    pathImage = item.images?.getOrNull(index),
                    idResImage = idResImage
                )
                val isLoading = index in loadingImageIndexes

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(2.dp)
                        .aspectRatio(1f)
                        .border(1.dp, Color.LightGray)
                        .background(Color.White)
                ) {
                    ImageWithText(
                        item = item,
                        index = index,
                        painter = painter,
                        imageText = TWO_IMAGE_LABELS[index]
                    ) { clickedItem, clickedIndex ->
                        onMultipleClickItemImage(clickedItem, clickedIndex)
                    }

                    if (isLoading) {
                        PhotoLoadingOverlay()
                    }
                }
            }
        }

        ImageCommentFieldsBlock(
            item = item,
            fields = imageCommentFields,
            onClick = onClickImageComment
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 5.dp)
        ) {
            ItemFieldsColumn(
                item = item,
                visibleFields = visibleFields,
                settingsItemUI = settingsItemUI,
                visibilityColumName = visibilityColumName,
                contextUI = contextUI,
                onClickProductCode = onClickProductCode,
                onLongClickProductCode = onLongClickProductCode
            )
        }
    }
}

@Composable
private fun PhotoLoadingOverlay(
    modifier: Modifier = Modifier.fillMaxSize()
) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        LineSpinFadeLoaderIndicator(
            penThickness = 10f,
            radius = 22f,
            elementHeight = 15f,
            color = Color.Green,
            modifier = Modifier.size(68.dp)
        )
    }
}

@Composable
private fun imagePainterForPath(
    pathImage: String?,
    idResImage: Int
): Painter {
    val defaultImage = painterResource(idResImage)
    val file = pathImage
        ?.takeIf { it.isNotBlank() }
        ?.let { File(it) }

    return if (file?.exists() == true) {
        rememberAsyncImagePainter(model = file)
    } else {
        defaultImage
    }
}

@Composable
private fun ItemFieldsColumn(
    item: DataItemUI,
    visibleFields: List<FieldValue>,
    settingsItemUI: List<SettingsItemUI>,
    visibilityColumName: Int,
    contextUI: ModeUI,
    onClickProductCode: (DataItemUI, FieldValue, ClickTextAction) -> Unit,
    onLongClickProductCode: (DataItemUI, FieldValue, ClickTextAction) -> Unit
) {
    if (contextUI == ModeUI.ONE_SELECT || contextUI == ModeUI.MULTI_SELECT) {
        item.fields.forEachIndexed { index, field ->
            if (settingsItemUI.firstOrNull {
                    it.key.equals(
                        field.key,
                        true
                    )
                }?.isEnabled == false) {
            } else {
                if (!field.key.equals("id_res_image", true)) {
                    ItemFieldValue(
                        item = item,
                        fieldValue = field,
                        visibilityField = visibilityColumName,
                        onClickProductCode = onClickProductCode,
                        onLongClickProductCode = onLongClickProductCode
                    )
                    if (index < visibleFields.size - 1) {
                        ItemFieldDivider(item)
                    }
                }
            }
        }
    } else {
        visibleFields.forEachIndexed { index, field ->
            if (!field.key.equals("id_res_image", true)) {
                ItemFieldValue(
                    item = item,
                    fieldValue = field,
                    visibilityField = visibilityColumName,
                    onClickProductCode = onClickProductCode,
                    onLongClickProductCode = onLongClickProductCode
                )
                if (index < visibleFields.lastIndex) {
                    ItemFieldDivider(item)
                }
            }
        }
    }
}

@Composable
private fun ItemFieldDivider(item: DataItemUI) {
    val bg = item.modifierContainer?.background
    val color = when {
        bg == null -> Color.LightGray
        bg.isLighterThan(Color.LightGray) -> Color.LightGray
        else -> Color.White
    }
    HorizontalDivider(color = color)
}

private fun DataItemUI.primaryImageOverlayText(keys: List<String>): String? {
    val sample = rawObj.firstOrNull { it is SamplePhotoSDB } as? SamplePhotoSDB
    if (sample != null) return sample.id?.let { "Зразок ($it)" } ?: "Зразок"
    return keys
        .firstNotNullOfOrNull { key ->
            rawFields.firstOrNull { it.key.equals(key, ignoreCase = true) }
                ?.value
                ?.value
                ?.takeIf { value -> value.isValidImageOverlayText() }
        }
}

@Composable
private fun ImageDisplayModeToolbarButton(
    imageDisplayMode: ImageDisplayMode,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(4.dp)

    Button(
        onClick = onClick,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .size(40.dp)
            .shadow(4.dp, shape = shape)
            .clip(shape)
    ) {
        ImageDisplayModeIcon(
            mode = imageDisplayMode,
            iconSize = 30.dp,
            showFrame = false,
            strokeColor = Color.Black,
            lineColor = Color.Black
        )
    }
}

private fun ContextUI.isImageDisplayModeToolbarContext(): Boolean = when (this) {
    ContextUI.SHOWCASE_FROM_ACHIEVEMENT,
    ContextUI.SHOWCASE,
    ContextUI.SHOWCASE_COMPLETED_CHECK,
    ContextUI.SHOWCASE_MAKE_PHOTO,
    ContextUI.PLANOGRAM_MAKE_PHOTO,
    ContextUI.STACK_PHOTO_DYNAMIC_ACHIEVEMENT,
    ContextUI.STACK_PHOTO_TO_FROM_PLANOGRAMM_VIZIT,
    ContextUI.STACK_PHOTO_TO_FROM_ACHIEVEMENT,
    ContextUI.STACK_PHOTO_TO_FROM_ACHIEVEMENT_YDERZHANIE,
    ContextUI.STACK_PHOTO_AFTER_FROM_ACHIEVEMENT,
    ContextUI.STACK_PHOTO_FROM_OPTION_158605,
    ContextUI.STACK_PHOTO_FROM_OPTION_164351,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_135158,
    ContextUI.SAMPLE_PHOTO_FOR_PRODUCT_GALLERY,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_158309,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_141360,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_132969,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_158604,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_157277,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_157354,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_164355,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_169108,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_174213,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_172100,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_174878,
    ContextUI.SAMPLE_PHOTO_FROM_OPTION_175015 -> true

    else -> false
}

fun ContextUI.imageOverlayTextKeys(): List<String> = when (this) {
    ContextUI.SHOWCASE_FROM_ACHIEVEMENT,
    ContextUI.SHOWCASE,
    ContextUI.SHOWCASE_COMPLETED_CHECK,
    ContextUI.SHOWCASE_MAKE_PHOTO -> SHOWCASE_IMAGE_OVERLAY_TEXT_KEYS
    ContextUI.PLANOGRAM_MAKE_PHOTO -> listOf("nm")

    else -> DEFAULT_IMAGE_OVERLAY_TEXT_KEYS
}

private fun String.isValidImageOverlayText(): Boolean {
    val prepared = trim()
    return prepared.isNotEmpty() &&
            prepared != "0" &&
            prepared != "-" &&
            !prepared.equals("null", ignoreCase = true)
}

private fun List<SettingsItemUI>.canUseImageDisplayMode(): Boolean {
    val hasDisplayModeSetting = any {
        it.key.equals(IMAGE_DISPLAY_MODE_SETTINGS_KEY, ignoreCase = true)
    }
    val imageEnabled = firstOrNull {
        it.key.equals("id_res_image", ignoreCase = true)
    }?.isEnabled != false

    return hasDisplayModeSetting && imageEnabled
}

private val TWO_IMAGE_LABELS = listOf("Фото до", "Фото після")
private val DEFAULT_IMAGE_OVERLAY_TEXT_KEYS = listOf("dt", "create_time")
private val SHOWCASE_IMAGE_OVERLAY_TEXT_KEYS = listOf("showcaseName", "showcase_name")

fun Color.isLighterThan(other: Color): Boolean =
    this.luminance() < other.luminance()

@Composable
fun TopButton(
    modifier: Modifier,
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
    onSettingsBounds: (Rect) -> Unit,
    onShowToolTipDialog: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
    ) {
        onShowToolTipDialog?.let {
            ImageButton(
                id = R.drawable.ic_question_1,
                shape = CircleShape,
                colorImage = ColorFilter.tint(Color.Gray),
                sizeButton = 40.dp,
                sizeImage = 23.dp,
                modifier = Modifier.padding(start = 15.dp, bottom = 10.dp),
                onClick = { onShowToolTipDialog.invoke() }
            )
        }
        ImageButton(
            id = R.drawable.ic_settings,
            shape = CircleShape,
            colorImage = ColorFilter.tint(color = Color.Gray),
            sizeButton = 40.dp,
            sizeImage = 25.dp,
            modifier = Modifier
                .padding(start = 15.dp, bottom = 10.dp)
                .captureBoundsInWindow(onSettingsBounds), // ✅ ВОТ ТУТ
            onClick = { onSettings.invoke() }
        )

        ImageButton(
            id = R.drawable.ic_refresh,
            shape = CircleShape,
            colorImage = ColorFilter.tint(color = Color.Gray),
            sizeButton = 40.dp,
            sizeImage = 25.dp,
            modifier = Modifier
                .padding(start = 15.dp, bottom = 10.dp),
            onClick = { onRefresh.invoke() }
        )

        ImageButton(
            id = R.drawable.ic_letter_x,
            shape = CircleShape,
            colorImage = ColorFilter.tint(color = Color.Gray),
            sizeButton = 40.dp,
            sizeImage = 25.dp,
            modifier = Modifier
                .padding(start = 15.dp, bottom = 10.dp),
            onClick = { onClose.invoke() }
        )
    }
}

@Composable
fun ProductCodeInlineEditor(
    itemId: Long,
    rows: List<ProductCodeEditorRowUi>,
    onMinus: (String) -> Unit,
    onPlus: (String) -> Unit,
    onValueChange: (String, String) -> Unit,
    onValue2Change: (String, String) -> Unit,
    onTakePhoto: () -> Unit,
    photoCount: Int = 0
) {
    val oddRowColor = Color(0xFFF3F3F3)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
    ) {
        HorizontalDivider(
            modifier = Modifier.padding(bottom = 4.dp),
            color = Color(0xFFE3E3E3)
        )

        rows.forEachIndexed { index, row ->
            key(itemId, row.rowId) {
                val rowBackground = if (index % 2 == 0) Color.Transparent else oddRowColor
                val typing = when (row.kind) {
                    InlineEditorKind.NUMBER, InlineEditorKind.TEXT, InlineEditorKind.TEXT_AND_SELECT ->
                        productTypingModifier(itemId, row.rowId)
                    else -> Modifier
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBackground).then(typing)
                ) {
                    when (row.kind) {
                        InlineEditorKind.NUMBER -> {
                            NumberEditorRow(
                                title = row.title,
                                value = row.value,
                                onMinus = { onMinus(row.rowId) },
                                onPlus = { onPlus(row.rowId) },
                                onValueChange = { onValueChange(row.rowId, it) },
                                roundFace = row.option.getOptionControlName() == Globals.OptionControlName.FACE,
                                faceInputLimit = row.faceInputLimit
                            )
                        }

                        InlineEditorKind.DECIMAL_NUMBER -> {
                            ProductPriceEditorRow(
                                itemId = itemId,
                                row = row,
                                onValueChange = { onValueChange(row.rowId, it) }
                            )
                        }

                        InlineEditorKind.TEXT -> {
                            TextEditorRow(
                                title = row.title,
                                value = row.value,
                                onValueChange = { onValueChange(row.rowId, it) }
                            )
                        }

                        InlineEditorKind.DATE -> {
                            DateEditorRow(
                                title = row.title,
                                value = row.value,
                                onDateSelected = { onValueChange(row.rowId, it) }
                            )
                        }

                        InlineEditorKind.SINGLE_SELECT -> {
                            SelectEditorRow(
                                title = row.title,
                                selectedValue = row.value,
                                choices = row.choices,
                                onSelected = { onValueChange(row.rowId, it) }
                            )
                        }

                        InlineEditorKind.DOUBLE_SELECT -> {
                            val presence = when (row.value2) {
                                "1" -> AkciyaPresence.HAS
                                "2" -> AkciyaPresence.NONE
                                else -> AkciyaPresence.UNSET
                            }

                            val selectedAkciyaId = row.value.takeIf { it.isNotBlank() }
                            val selectedAkciyaName = row.choices
                                .firstOrNull { it.id == row.value }
                                ?.title
                                .orEmpty()

                            AkciyaSelectorRow(
                                presence = presence,
                                selectedAkciyaId = selectedAkciyaId,
                                selectedAkciyaName = selectedAkciyaName,
                                onPresenceChanged = { newPresence ->
                                    val savedValue2 = when (newPresence) {
                                        AkciyaPresence.HAS -> "1"
                                        AkciyaPresence.NONE -> "2"
                                        AkciyaPresence.UNSET -> "0"
                                    }

                                    // Только одно событие.
                                    // Очистку row.value для "немає" делает updateProductCodeSecondValue()
                                    onValue2Change(row.rowId, savedValue2)
                                },
                                onSelected = { id, _ ->
                                    val selectedId = id.orEmpty()

                                    if (selectedId.isBlank()) {
                                        return@AkciyaSelectorRow
                                    }

                                    // Только одно событие.
                                    // value2 = "1" выставляет updateProductCodeValue()
                                    onValueChange(row.rowId, selectedId)
                                }
                            )
                        }

                        InlineEditorKind.TEXT_AND_SELECT -> {
                            Log.e(
                                "TEXT_AND_SELECT",
                                "value=${row.value}, value2=${row.value2}, choicesSize=${row.choices.size}"
                            )

                            row.choices.forEach {
                                Log.e("TEXT_AND_SELECT", "choice id=${it.id}, title=${it.title}")
                            }

                            val selectedErrorId = row.value.takeIf { it.isNotBlank() }
                            val selectedErrorName = row.choices
                                .firstOrNull { it.id == row.value }
                                ?.title
                                .orEmpty()

                            TextAndSelectEditorRow(
                                text = row.value2,
                                selectedId = selectedErrorId,
                                selectedValue = selectedErrorName,
                                emptySelectionText = "Оберіть помилку",
                                onTextChanged = { onValue2Change(row.rowId, it) },
                                onSelected = { id, _ ->
                                    onValueChange(row.rowId, id.orEmpty())
                                }
                            )
                        }
                    }
                }

                if (index < rows.lastIndex) {
                    HorizontalDivider(color = Color(0xFFEAEAEA))
                }
            }
        }

        if (LocalProductCodePhotoVisible.current) {
            val photoRowIndex = rows.size
            val photoRowBackground =
                if (photoRowIndex % 2 == 0) Color.Transparent else oddRowColor

            if (rows.isNotEmpty()) {
                HorizontalDivider(color = Color(0xFFEAEAEA))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(photoRowBackground)
            ) {
                val photoTitle = LocalProductCodePhotoTitle.current
                PhotoEditorRow(
                    title = if (photoCount > 0) "$photoTitle ($photoCount)" else photoTitle,
                    onTakePhoto = onTakePhoto
                )
            }
        }
    }
}

private fun showQuestionAnswerThemeDialog(
    viewModel: MainViewModel,
    context: Context,
    itemsUI: List<DataObjectUI>,
    onValidationError: (String) -> Unit,
    onSavedSuccess: () -> Unit,
    onRepeatComplaint: (
        themeName: String,
        createdAtSeconds: Long,
        onConfirm: () -> Unit
    ) -> Unit
) {
    val theme = itemsUI.firstOrNull { it is ThemeDB } as? ThemeDB

    if (theme == null) {
        onValidationError("Не вдалося визначити тему")
        return
    }


    val extraTextFor600 =
        "Вы можете использовать текущий вариант ответа некоторое время — до двух недель. " +
                "Но не может быть, чтобы вас абсолютно всё устраивало. " +
                "Всегда бывают какие-то неудобства. Выберите соответствующий вариант и опишите его."

    val themeTitle = theme.nm.orEmpty()

    val themeComment = when {
        theme.id == "600" -> {
            val base = theme.comment?.takeIf { it.isNotBlank() }
            if (base.isNullOrBlank()) {
                extraTextFor600
            } else {
                base
            }
        }

        else -> {
            theme.comment?.takeIf { it.isNotBlank() }
                ?: "Внесіть коментар до обраної теми"
        }
    }

    val dialog = DialogData(context)
    val hint = if (theme.id == "600") theme.nm else ""

    dialog.setTitle(themeTitle)
    dialog.setText(themeComment)
    dialog.setOperation(
        DialogData.Operations.TEXT,
        hint,
        null,
        null
    )

    fun saveAnswer(comment: String) {
        viewModel.viewModelScope.launch {
            runCatching {
                saveQuestionAnswerTheme(
                    viewModel = viewModel,
                    theme = theme,
                    comment = comment
                )
            }.onSuccess {
                dialog.dismiss()
                onSavedSuccess()
            }.onFailure { error ->
                onValidationError(
                    "Помилка збереження: ${error.message.orEmpty()}"
                )
            }
        }
    }

    dialog.setOk("Сохранить") {
        val comment = dialog.operationResult
            ?.trim()
            .orEmpty()

        if (comment.length <= 1) {
            onValidationError(
                "Комментарий НЕ сохранён. Заполните корректно поле для комментария!"
            )
            return@setOk
        }

        val complaintKey = createComplaintCheckKey(
            viewModel = viewModel,
            theme = theme
        )

        /*
         * Нет данных для проверки — сохраняем по обычному сценарию.
         */
        if (complaintKey == null) {
            saveAnswer(comment)
            return@setOk
        }

        viewModel.viewModelScope.launch {
            runCatching {
                findRecentComplaintDate(complaintKey)
            }.onSuccess { createdAtSeconds ->
                if (createdAtSeconds == null) {
                    saveAnswer(comment)
                    return@onSuccess
                }

                onRepeatComplaint(
                    themeTitle,
                    createdAtSeconds
                ) {
                    saveAnswer(comment)
                }
            }.onFailure { error ->
                onValidationError(
                    "Не вдалося перевірити попередні звернення: " +
                            error.message.orEmpty()
                )
            }
        }
    }

    dialog.setClose {
        dialog.dismiss()
    }

    dialog.show()
}

private fun saveQuestionAnswerTheme(
    viewModel: MainViewModel,
    theme: ThemeDB,
    comment: String
) {
    val nowSeconds = System.currentTimeMillis() / 1000L

    val themeId = theme.getID()
        ?.trim()
        .orEmpty()

    val themeName = theme.getNm()
        ?.trim()
        .orEmpty()

    val wpDataDB = runCatching {
        val codeDad2 = Gson().fromJson(viewModel.dataJson, Long::class.java)
        RealmManager.getWorkPlanRowByCodeDad2(codeDad2)
    }.getOrNull()

    val questionAnswer = QuestionAnswerDB().apply {
        id = System.currentTimeMillis()

        userId = Globals.getCurrentUserId().toLong()

        question = themeName
        answer = "1"
        this.comment = comment

        dt = nowSeconds

        idQuest = themeId.toIntOrNull()
        idQuestCom = themeId.toIntOrNull()

        if (wpDataDB != null) {
            objectId = wpDataDB.code_dad2.toString()
            objectStr = wpDataDB.doc_num_otchet.orEmpty()

            adrId = wpDataDB.addr_id.toString()
            kliId = wpDataDB.client_id.orEmpty()

            objectDate = wpDataDB.dt?.time?.div(1000L) ?: nowSeconds

            elementId = ""
        } else {
            objectId = ""
            objectStr = ""

            adrId = ""
            kliId = ""

            objectDate = 0L

            elementId = ""
        }

        optionId = ""
        mnenieId = ""
    }

    RoomManager.SQL_DB.questionAnswerDao().insert(questionAnswer)
}

private const val COMPLAINT_REPEAT_WINDOW_SECONDS =
    7L * 24L * 60L * 60L

private data class ComplaintCheckKey(
    val themeId: Int,
    val themeName: String,
    val clientId: String,
    val addressId: String
)

private fun createComplaintCheckKey(
    viewModel: MainViewModel,
    theme: ThemeDB
): ComplaintCheckKey? {
    val themeId = theme.getID()
        ?.trim()
        ?.toIntOrNull()
        ?: return null

    val wpDataDB = runCatching {
        val codeDad2 = Gson().fromJson(viewModel.dataJson, Long::class.java)
        RealmManager.getWorkPlanRowByCodeDad2(codeDad2)
    }.getOrNull() ?: return null

    val clientId = wpDataDB.client_id.orEmpty()
    val addressId = wpDataDB.addr_id.toString()

    if (clientId.isBlank() || addressId.isBlank()) {
        return null
    }

    return ComplaintCheckKey(
        themeId = themeId,
        themeName = theme.getNm()?.trim().orEmpty(),
        clientId = clientId,
        addressId = addressId
    )
}

private suspend fun findRecentComplaintDate(
    key: ComplaintCheckKey
): Long? = withContext(Dispatchers.IO) {
    val nowSeconds = System.currentTimeMillis() / 1000L

    RoomManager.SQL_DB
        .questionAnswerDao()
        .findLastComplaintDate(
            key.themeId,
            key.clientId,
            key.addressId,
            nowSeconds - COMPLAINT_REPEAT_WINDOW_SECONDS
        )
}

private fun formatComplaintDate(createdAtSeconds: Long): String {
    return SimpleDateFormat(
        "dd.MM.yyyy",
        Locale.getDefault()
    ).format(Date(createdAtSeconds * 1000L))
}

private data class RepeatComplaintDialogState(
    val themeName: String,
    val createdAtSeconds: Long,
    val onConfirm: () -> Unit
)

private const val CUSTOM_ADITIONAL_DEFAULT_TIME_START = "00:00"
private const val CUSTOM_ADITIONAL_DEFAULT_TIME_STOP = "00:00"
private const val CUSTOM_ADITIONAL_ADDRESS_MAP_DISTANCE_METERS = 2_000f
private const val CUSTOM_ADITIONAL_CREATED_VISITS_LINK = "app://custom_additional_created_visits"

private data class CustomAditionalSubmitDialogState(
    val title: String,
    val status: DialogStatus,
    val message: String,
    val subTitle: String = "",
    val onTextLinkClick: ((String) -> Unit)? = null
)

private fun formatCustomAditionalDisplayDate(date: Date): String {
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
}

private fun formatCustomAditionalYmdDate(date: Date): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
}

private fun isCustomAditionalDateBeforeToday(dateYmd: String): Boolean {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
    }
    val selectedDate = runCatching { formatter.parse(dateYmd) }.getOrNull()
        ?: return true
    val today = runCatching { formatter.parse(formatter.format(Date())) }.getOrNull()
        ?: return false

    return selectedDate.before(today)
}

private fun ensureCustomAditionalDateVisible(viewModel: MainViewModel, dateYmd: String) {
    val selectedDate = runCatching { LocalDate.parse(dateYmd) }.getOrNull()
        ?: return
    val currentStart = viewModel.rangeDataStart.value
    val currentEnd = viewModel.rangeDataEnd.value

    if (currentStart == null || selectedDate.isBefore(currentStart)) {
        viewModel.setStartDate(selectedDate)
    }
    if (currentEnd == null || selectedDate.isAfter(currentEnd)) {
        viewModel.setEndDate(selectedDate)
    }
}

private fun formatCustomAditionalDuration(durationMs: Long): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    return if (safeMs < 1_000L) {
        "${safeMs} мс"
    } else {
        String.format(Locale.US, "%.1f сек", safeMs / 1_000.0)
    }
}

private fun OrderDataSDB.toCustomAditionalOrderId(): String {
    return orderId
        ?.takeIf { it.isNotBlank() }
        ?: id.takeIf { it.isNotBlank() }
        ?: ""
}

private fun OrderDataSDB.toCustomAditionalOrderTitle(): String {
    val number = toCustomAditionalOrderId()
        .takeIf { it.isNotBlank() }
        ?.let { "№$it" }
    val description = orderStatusTxt
        ?.takeIf { it.isNotBlank() }
        ?: orderType?.takeIf { it.isNotBlank() }

    return listOfNotNull(number, description)
        .joinToString(" - ")
        .ifBlank { "(нет данных)" }
}

private fun formatVisitAddOneTimeResponse(response: JsonObject): String {
    val rows = mutableListOf<String>()
    val serverRows = mutableListOf<String>()

    response.optString("notice")?.let { serverRows.add(it.toServerHtmlMessage()) }
    response.optString("message")?.let { serverRows.add(it.toServerHtmlMessage()) }
    response.optString("error")?.let { serverRows.add("Ошибка: ${it.toHtmlMessage()}") }

    response.get("result")
        ?.takeIf { !it.isJsonNull }
        ?.let { serverRows.add(it.toHtmlMessage()) }

    response.get("data")
        ?.takeIf { !it.isJsonNull }
        ?.let { serverRows.add(it.toHtmlMessage()) }

    if (serverRows.isNotEmpty()) {
        rows.add("Вiдповiть вiд сервера:<br>${serverRows.joinToString("<br><br>")}")
    }

    if (rows.isEmpty()) {
        rows.add(response.toString().toHtmlMessage())
    }

    return rows.joinToString("<br><br>")
}

private fun formatVisitAddOneTimeResponseSubTitle(response: JsonObject): String {
    return when (response.optBoolean("state")) {
        true -> "Сервер получил заявку на создание нового визита."
        false -> "Сервер не подтвердил создание нового визита."
        null -> "Сервер вернул ответ без явного статуса."
    }
}

private fun String.withCreatedVisitsSyncWarning(
    syncResult: OrderDataPreloadRepository.CreatedVisitsSyncResult?
): String {
    val missingDad2 = syncResult
        ?.missingDad2
        ?.takeIf { it.isNotEmpty() }
        ?: return this

    return this + "<br><br>" +
            "Новий візит створено на сервері, але поки не отримано в план робіт. " +
            "Повторіть синхронізацію трохи пізніше.<br>" +
            "code_dad2: ${missingDad2.joinToString(", ").toHtmlMessage()}"
}

private fun String.withCreatedVisitsLink(foundVisitCount: Int): String {
    if (foundVisitCount <= 0) return this

    val label = if (foundVisitCount == 1) {
        "Отобразить посещение в Плане Работ"
    } else {
        "Отобразить посещения в Плане Работ"
    }

    return this + "<br><br><a href=\"$CUSTOM_ADITIONAL_CREATED_VISITS_LINK\">$label</a>"
}

private fun JsonObject.optString(key: String): String? {
    val element = get(key) ?: return null
    if (element.isJsonNull) return null
    return runCatching {
        if (element.isJsonPrimitive) {
            element.asString
        } else {
            element.toString()
        }
    }.getOrNull()
        ?.takeIf { it.isNotBlank() }
}

private fun JsonObject.optBoolean(key: String): Boolean? {
    val element = get(key) ?: return null
    if (element.isJsonNull) return null
    return runCatching { element.asBoolean }.getOrNull()
}

private fun JsonObject.extractCodeDad2List(): List<Long> {
    val element = get("code_dad2") ?: return emptyList()
    if (element.isJsonNull) return emptyList()

    return when {
        element.isJsonArray -> {
            element.asJsonArray
                .flatMap { it.asCodeDad2LongList() }
        }

        else -> element.asCodeDad2LongList()
    }.filter { it > 0L }
        .distinct()
}

private fun JsonElement.asCodeDad2LongList(): List<Long> {
    if (isJsonNull) return emptyList()

    return runCatching {
        if (isJsonPrimitive) {
            asString
        } else {
            toString()
        }
    }.getOrNull()
        ?.split(',', ';', ' ', '\n', '\t', '[', ']', '"')
        ?.mapNotNull { part ->
            part.trim().takeIf { it.isNotBlank() }?.toLongOrNull()
        }
        .orEmpty()
}

private fun JsonElement.toHtmlMessage(): String {
    return runCatching {
        if (isJsonPrimitive) {
            asString
        } else {
            toString()
        }
    }.getOrDefault(toString()).toHtmlMessage()
}

private fun String.toHtmlMessage(): String {
    return android.text.Html
        .escapeHtml(this)
        .replace(Regex("\\s*\n\\s*"), "<br>")
}

private fun String.toServerHtmlMessage(): String {
    return replace(Regex("\\s*\n\\s*"), "<br>")
}


@Composable
fun ComposableLifecycle(
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
    onEvent: (LifecycleOwner, Lifecycle.Event) -> Unit
) {

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { source, event ->
            onEvent(source, event)
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

private fun Activity.isAlive(): Boolean {
    return !isFinishing && !isDestroyed
}
