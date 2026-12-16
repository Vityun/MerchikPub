package ua.com.merchik.merchik.features.main.Main

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import my.nanihadesuka.compose.LazyColumnScrollbar
import my.nanihadesuka.compose.ScrollbarSettings
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Utils.AppDiagnostics
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.SelectedMode
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.DialogAchievement.FilteringDialogDataHolder
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog
import ua.com.merchik.merchik.features.main.DBViewModels.WpDataDBViewModel
import ua.com.merchik.merchik.features.main.componentsUI.ContextMenu
import ua.com.merchik.merchik.features.main.componentsUI.DatePicker
import ua.com.merchik.merchik.features.main.componentsUI.ImageButton
import ua.com.merchik.merchik.features.main.componentsUI.SearchFieldSpacing
import ua.com.merchik.merchik.features.main.componentsUI.TextFieldInputRounded
import ua.com.merchik.merchik.features.main.componentsUI.Tooltip
import java.time.LocalDate

@Composable
fun FilteringDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onChanged: (Filters) -> Unit,
    filtredElementAnimation: Boolean = false
) {

    val selectedFilterDateStart by viewModel.rangeDataStart.collectAsState()
    val selectedFilterDateEnd by viewModel.rangeDataEnd.collectAsState()
    val plan = (viewModel as? WpDataDBViewModel)?.takeIf { it.contextUI == ContextUI.WP_DATA_IN_CONTAINER }

    var showToolTip by remember { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsState()

    val initialSelectedMode = remember(uiState.filters?.selectedMode) {
        uiState.filters?.selectedMode ?: SelectedMode.ALL
    }
    var localSelectedMode by remember(initialSelectedMode) {
        mutableStateOf(initialSelectedMode)
    }
    val listState = rememberLazyListState()

    val savedDistance = viewModel.offsetDistanceMeters.collectAsState().value
    var localDistance by remember { mutableStateOf(savedDistance) }

    ComposableLifecycle { source, event ->
        when (event) {
            Lifecycle.Event.ON_CREATE -> {
                FilteringDialogDataHolder.instance().filters = uiState.filters?.copy()
                localSelectedMode = uiState.filters?.selectedMode ?: SelectedMode.ALL
            }

            else -> {}
        }
    }

    val pulseScale = remember { Animatable(1f) }

    LaunchedEffect(filtredElementAnimation) {
        if (filtredElementAnimation) {
            val endTime = System.currentTimeMillis() + 5_000L

            while (System.currentTimeMillis() < endTime) {
                pulseScale.animateTo(1.06f, tween(500))
                pulseScale.animateTo(1f, tween(500))
            }

            pulseScale.snapTo(1f)
        } else {
            pulseScale.snapTo(1f)
        }
    }
//    Dialog(onDismissRequest = onDismiss) {
    Column(
        modifier = Modifier
            .statusBarsPadding()
            .background(color = Color.Transparent)
    ) {
        Row(modifier = Modifier.align(Alignment.End)) {
            ImageButton(
                id = R.drawable.ic_question_1,
                shape = CircleShape,
                colorImage = ColorFilter.tint(Color.Gray),
                sizeButton = 40.dp,
                sizeImage = 22.dp,
                modifier = Modifier.padding(start = 15.dp, bottom = 10.dp),
                onClick = { showToolTip = true }
            )

            ImageButton(
                id = R.drawable.ic_letter_x,
                shape = CircleShape,
                colorImage = ColorFilter.tint(color = Color.Gray),
                sizeButton = 40.dp,
                sizeImage = 25.dp,
                modifier = Modifier.padding(start = 15.dp, bottom = 10.dp),
                onClick = { onDismiss.invoke() }
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(color = Color.White)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(10.dp)
            ) {
                Text(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    fontWeight = FontWeight.Bold,
                    text = uiState.filters?.title ?: "Фільтри"
                )

                uiState.filters?.subTitle?.let {
                    Text(
                        text = it,
                        modifier = Modifier
                            .padding(start = 10.dp, top = 7.dp, end = 10.dp)
                    )
                }

                uiState.filters?.rangeDataByKey?.let {
                    Spacer(Modifier.height(7.dp))
                    if (it.enabled)
                        ItemDateFilterUI(
                            it, selectedFilterDateStart, selectedFilterDateEnd,
                            logWorkPlanCalendar = viewModel.contextUI == ContextUI.WP_DATA_IN_CONTAINER,
                            onStartDateChanged = { date ->
                                viewModel.setStartDate(date)
                                plan?.useManualPlanDates()
                            },
                            onEndDateChanged = { date ->
                                viewModel.setEndDate(date)
                                plan?.useManualPlanDates()
                            })
                    else
                        Tooltip(
                            text = viewModel.getTranslateString(
                                stringResource(id = R.string.ui_filter_not_available_edit),
                                5998
                            )
                        ) {
                            ItemDateFilterUI(
                                it, selectedFilterDateStart, selectedFilterDateEnd,
                                onStartDateChanged = { date -> viewModel.setStartDate(date) },
                                onEndDateChanged = { date -> viewModel.setEndDate(date) })
                        }
                }

                TextFieldInputRounded(
                    viewModel = viewModel,
                    value = uiState.filters?.searchText ?: "",
                    onValueChange = {
                        val updated = (uiState.filters ?: Filters()).copy(searchText = it)
                        viewModel.updateFilters(updated)
                        FilteringDialogDataHolder.instance().filters = updated
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = SearchFieldSpacing)
                )

                val showDistanceSlider = viewModel.contextUI == ContextUI.WP_DATA_ADDITIONAL_IN_CONTAINER
                val showSelectionMode =
                    viewModel.modeUI == ModeUI.FILTER_SELECT || viewModel.modeUI == ModeUI.MULTI_SELECT
                if (showDistanceSlider) {
                    val dossierSotrSDBList =
                        RoomManager.SQL_DB.dossierSotrDao().getData(null, 1367L, null)
                    val sotrudnikDistance = (dossierSotrSDBList.maxOfOrNull { it.examId }?.toFloat() ?: 3000f)
                        .let { if (it == 0f || it == 1f) 3000f else it }
                    DistanceSlider(
                        viewModel = viewModel,
                        modifier = Modifier,
                        meters = savedDistance,
                        maxMeters = sotrudnikDistance.toString().toFloat()
                    ) {
                        localDistance = it
                    }
                    Spacer(modifier = Modifier.padding(2.dp))
                }
                if (showSelectionMode) {
                    SelectedModeDropDown(
                        modifier = Modifier
                            .padding(
                                start = 10.dp,
                                top = if (showDistanceSlider) 14.dp else 0.dp,
                                bottom = 2.dp
                            )
                            .graphicsLayer {
                                scaleX = pulseScale.value
                                scaleY = pulseScale.value
                            },
                        selectedMode = localSelectedMode,
                        onSelectedMode = { newMode ->
                            localSelectedMode = newMode
                        }
                    )
                    Spacer(modifier = Modifier.padding(2.dp))
                }
                uiState.filters?.items?.let {
                    LazyColumnScrollbar(
                        modifier = Modifier
                            .padding(
                                start = 10.dp,
                                top = if (showDistanceSlider || showSelectionMode) 10.dp else 0.dp,
                                bottom = 7.dp
                            )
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
                        LazyColumn(
                            state = listState,
                        ) {
                            items(it) {
                                if (it.enabled)
                                    ItemFilterUI(
                                        viewModel,
                                        viewModel.context,
                                        it
                                    ) { changedItemFilter ->
                                        uiState.filters?.items?.map {
                                            if (it.identityKey == changedItemFilter.identityKey) changedItemFilter
                                            else it
                                        }?.let { it1 ->
                                            uiState.filters?.copy(
                                                items = it1
                                            )?.let { filters ->
                                                FilteringDialogDataHolder.instance().filters =
                                                    filters
                                                viewModel.updateFilters(filters)
                                            }
                                        }
                                    }
                                else {
                                    Tooltip(
                                        text = viewModel.getTranslateString(
                                            stringResource(
                                                id = R.string.ui_filter_not_available_edit
                                            ), 5998
                                        )
                                    ) {
                                        ItemFilterUI(viewModel, viewModel.context, it)
                                    }
                                }
                                Spacer(modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }


                Row {
                    Button(
                        onClick = {
                            val base = uiState.filters ?: Filters()

                            val committed = base.copy(
                                selectedMode = localSelectedMode
                            )

                            viewModel.updateFilters(committed)   // ✅ коммит только тут
                            onChanged(committed)                 // опционально, если надо наружу
                            viewModel.updateContent()

                            if (showDistanceSlider) viewModel.updateOffsetDistanceMeters(localDistance)
                            FilteringDialogDataHolder.instance().filters?.let {
                                onChanged.invoke(
                                    it.copy(
                                        selectedMode = localSelectedMode,
                                        rangeDataByKey = if (plan != null) committed.rangeDataByKey else it.rangeDataByKey
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(id = R.color.blue)),
                        modifier = Modifier
                            .weight(1f)
                    ) {
                        Text(
                            viewModel.getTranslateString(
                                stringResource(id = R.string.ui_apply),
                                5995
                            )
                        )
                    }
                    Spacer(modifier = Modifier.padding(10.dp))
                    Button(
                        onClick = {
                            (FilteringDialogDataHolder.instance().filters ?: uiState.filters)?.let {
                                val isWorkPlan = viewModel is WpDataDBViewModel
                                val cleared = it.clearEditableValues(
                                    resetDate = if (isWorkPlan) LocalDate.now() else null
                                )
                                // Keep the work plan's existing reset behavior. Other lists must
                                // clear the actual query bounds as well as the filter description.
                                if (!isWorkPlan && it.rangeDataByKey?.enabled == true) {
                                    viewModel.setStartDate(null)
                                    viewModel.setEndDate(null)
                                }
                                FilteringDialogDataHolder.instance().filters = cleared
                                viewModel.updateFilters(cleared)
                                onChanged(cleared)
                                plan?.resetPlanDates()
                                if (!isWorkPlan && it.rangeDataByKey?.enabled == true) {
                                    viewModel.updateContent()
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colorResource(id = R.color.orange)),
                        modifier = Modifier
                            .weight(1f)
                    ) {
                        Text(
                            viewModel.getTranslateString(
                                stringResource(id = R.string.ui_clear),
                                5996
                            )
                        )
                    }
                }
            }
        }
    }
//    }
    if (showToolTip) {

        MessageDialog(
            title = "Недоступно",
            status = DialogStatus.ALERT,
            message = "Цей розділ перебуває у стадії розробки",
            okButtonName = "Ок",
            onDismiss = {
                showToolTip = false
            },
            onConfirmAction = {
                showToolTip = false
            }
        )
    }
}

internal fun Filters.clearEditableValues(resetDate: LocalDate? = null): Filters = copy(
    rangeDataByKey = rangeDataByKey?.let {
        if (it.enabled) it.copy(start = resetDate, end = resetDate) else it
    },
    searchText = "",
    items = items.map { if (it.enabled) it.clearValues() else it }
)

@Composable
private fun ItemDateFilterUI(
    it: RangeDate,
    selectedFilterDateStart: LocalDate?,
    selectedFilterDateEnd: LocalDate?,
    onStartDateChanged: (LocalDate) -> Unit,
    onEndDateChanged: (LocalDate) -> Unit,
    logWorkPlanCalendar: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DatePicker(
            title = "Дата з",
            enabled = it.enabled,
            date = selectedFilterDateStart,
            workPlanDateField = if (logWorkPlanCalendar) AppDiagnostics.DateField.FROM else null
        ) { newDate -> onStartDateChanged(newDate) }

        DatePicker(
            title = "Дата по",
            enabled = it.enabled,
            date = selectedFilterDateEnd,
            workPlanDateField = if (logWorkPlanCalendar) AppDiagnostics.DateField.TO else null
        ) { newDate -> onEndDateChanged(newDate) }
    }
}

@Composable
private fun ItemFilterUI(
    viewModel: MainViewModel,
    context: Context?,
    itemFilter: ItemFilter,
    onChanged: ((ItemFilter) -> Unit)? = null
) {
    if (itemFilter.choices != null) {
        SingleChoiceItemFilterUI(viewModel, itemFilter, onChanged)
        return
    }
    var isExpanded by remember { mutableStateOf(false) }

    Column(Modifier.padding(end = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = itemFilter.title
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                modifier = Modifier
                    .clickable { if (itemFilter.rightValuesUI.size > 3) isExpanded = !isExpanded },
                text = if (isExpanded) "${itemFilter.rightValuesUI.size} елементів"
                else "${if (itemFilter.rightValuesUI.size >= 3) 3 else itemFilter.rightValuesUI.size} елемента з ${itemFilter.rightValuesUI.size}",
                style = TextStyle(
                    color = colorResource(id = R.color.blue),
                    textDecoration = TextDecoration.Underline
                )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    BorderStroke(
                        1.dp,
                        colorResource(id = R.color.borderContextMenu)
                    ), RoundedCornerShape(8.dp)
                )
                .then(if (itemFilter.enabled) Modifier.clickable {
                    (context as? Activity)?.let { itemFilter.onSelect(it) }
                } else Modifier),
        ) {
            Column {
                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .wrapContentWidth()
                        .padding(start = 3.dp, end = 25.dp)
                        .background(
                            color = colorResource(id = R.color.background_item_filter),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                colorResource(id = R.color.borderContextMenu)
                            ), RoundedCornerShape(8.dp)
                        )
                ) {
                    Text(
                        modifier = Modifier
                            .weight(1f)
                            .padding(
                                start = 7.dp,
                                top = 3.dp,
                                bottom = 3.dp,
                                end = 7.dp
                            ),
                        text = viewModel.getTranslateString(
                            stringResource(id = R.string.ui_text_add),
                            6000
                        )
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                itemFilter.rightValuesUI.forEachIndexed { index, item ->
                    if (!isExpanded && index > 3) return@forEachIndexed

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .wrapContentWidth()
                            .padding(start = 3.dp, end = 25.dp)
                            .background(
                                color = colorResource(id = R.color.background_item_filter),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .border(
                                BorderStroke(
                                    1.dp,
                                    colorResource(id = R.color.borderContextMenu)
                                ), RoundedCornerShape(8.dp)
                            )
                    ) {
                        if (isExpanded || index < 3) {
                            Text(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(
                                        start = 7.dp,
                                        top = 3.dp,
                                        bottom = 3.dp,
                                        end = 7.dp
                                    ),
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 2,
                                text = item ?: itemFilter.rightValuesRaw[index] ?: ""
                            )
                            if (itemFilter.enabled) {
                                Image(
                                    modifier = Modifier
                                        .size(25.dp)
                                        .padding(top = 7.dp, bottom = 7.dp, end = 7.dp)
                                        .clickable {
                                            onChanged?.invoke(
                                                itemFilter.copy(
                                                    rightValuesRaw = itemFilter.rightValuesRaw.filterIndexed { index1, _ -> index != index1 },
                                                    rightValuesUI = itemFilter.rightValuesUI.filterIndexed { index1, _ -> index != index1 }
                                                )
                                            )
                                            if (itemFilter.rightValuesUI.size <= 3 + 1) isExpanded =
                                                false
                                        },
                                    contentScale = ContentScale.Inside,
                                    painter = painterResource(id = R.drawable.ic_letter_x),
                                    contentDescription = "",
                                    colorFilter = ColorFilter.tint(color = colorResource(id = R.color.hintColorDefault))
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                }
            }

        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SingleChoiceItemFilterUI(
    viewModel: MainViewModel,
    itemFilter: ItemFilter,
    onChanged: ((ItemFilter) -> Unit)?
) {
    val context = LocalContext.current
    val choices = itemFilter.choices.orEmpty()
    val shape = RoundedCornerShape(8.dp)
    val border = BorderStroke(1.dp, colorResource(R.color.borderContextMenu))
    Column(Modifier.padding(end = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = itemFilter.title,
                modifier = Modifier.weight(1f)
            )
            itemFilter.isPinned?.let { pinned ->
                val pinDepth by animateFloatAsState(
                    targetValue = if (pinned) 1f else 0f,
                    animationSpec = tween(180),
                    label = "filterPinDepth"
                )
                val pinLabel = viewModel.getTranslateString(
                    if (pinned) "Відкріпити фільтр" else "Закріпити фільтр"
                )
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(pinLabel) } },
                    state = rememberTooltipState()
                ) {
                    IconToggleButton(
                        checked = pinned,
                        onCheckedChange = {
                            onChanged?.invoke(itemFilter.onPinChanged(it))
                            Toast.makeText(
                                context,
                                "Ця функція з’явиться в наступних версіях",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        enabled = itemFilter.enabled && onChanged != null,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
//                                .shadow((4f * (1f - pinDepth)).dp, CircleShape, clip = false)
                                .clip(CircleShape)
//                                .background(
//                                    Brush.linearGradient(listOf(
//                                        lerp(Color.White, Color(0xFFD5D7DA), pinDepth),
//                                        lerp(Color(0xFFE1E3E6), Color(0xFFF8F9FA), pinDepth)
//                                    ))
//                                )
//                                .drawWithCache {
//                                    // Offset the inner shadow towards the upper-left rim.
//                                    val inset = 2.dp.toPx()
//                                    val innerShadow = Brush.radialGradient(
//                                        0f to Color.Transparent,
//                                        0.72f to Color.Transparent,
//                                        1f to Color.Black.copy(alpha = 0.24f * pinDepth),
//                                        center = Offset(size.width / 2f + inset, size.height / 2f + inset),
//                                        radius = size.minDimension / 2f + inset
//                                    )
//                                    onDrawBehind { drawCircle(innerShadow) }
//                                }
//                                .border(
//                                    1.dp,
//                                    Brush.linearGradient(listOf(
//                                        lerp(Color.White, Color(0xFFACAFB3), pinDepth),
//                                        lerp(Color(0xFFC6C9CD), Color.White, pinDepth)
//                                    )),
//                                    CircleShape
//                                )
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_filter_pin),
                                contentDescription = pinLabel,
                                tint = if (pinned) colorResource(R.color.blue)
                                    else Color(0xFFB8BBC0),
                                modifier = Modifier.size(20.dp).graphicsLayer {
                                    rotationZ = 45f * pinDepth
                                }
                            )
                        }
                    }
                }
            }
        }
        val content: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth().border(border, shape).padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                listOf(
                    viewModel.getTranslateString("Вибрати…"),
                    itemFilter.selectedChoice?.title.orEmpty()
                ).forEach { label ->
                    Text(
                        text = label,
                        modifier = Modifier.fillMaxWidth().padding(end = 22.dp)
                            .background(colorResource(R.color.background_item_filter), shape)
                            .border(border, shape)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (itemFilter.enabled && choices.isNotEmpty()) {
            ContextMenu(
                modifier = Modifier.fillMaxWidth(),
                itemsMenu = choices.map { it.title },
                onSelectedMenu = { index ->
                    choices.getOrNull(index)?.let { choice ->
                        onChanged?.invoke(itemFilter.selectChoice(choice))
                    }
                },
                content = content
            )
        } else {
            content()
        }
    }
}

@Composable
fun SelectedModeDropDown(
    modifier: Modifier = Modifier,
    selectedMode: SelectedMode,
    onSelectedMode: (SelectedMode) -> Unit
) {
    val options = listOf(
        "Все",   // ALL
        "Показать отмеченные", // ONLY_SELECTED
        "Показать не отмеченные" // ONLY_UNSELECTED
    )

    // чтобы текст соответствовал текущему режиму
    val currentTitle = when (selectedMode) {
        SelectedMode.ALL -> options[0]
        SelectedMode.ONLY_SELECTED -> options[1]
        SelectedMode.ONLY_UNSELECTED -> options[2]
    }

    Column(modifier = modifier) {
        Text (
            text = "Отбор",
//            color = Color.DarkGray
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .height(40.dp)
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(8.dp))
                .background(Color.White, RoundedCornerShape(8.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContextMenu(
                onSelectedMenu = { index ->
                    val mode = when (index) {
                        1 -> SelectedMode.ONLY_SELECTED
                        2 -> SelectedMode.ONLY_UNSELECTED
                        else -> SelectedMode.ALL
                    }
                    onSelectedMode(mode)
                },
                itemsMenu = options
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = currentTitle,
                        modifier = Modifier
                            .padding(7.dp)
                            .weight(1f)
                    )
                    Image(
                        painter = painterResource(R.drawable.ic_arrow_down_1),
                        modifier = Modifier
                            .size(20.dp)
                            .padding(end = 7.dp)
                            .align(Alignment.CenterVertically),
                        contentScale = ContentScale.Inside,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

@Composable
fun DistanceSlider(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    meters: Float,                // текущее значение в метрах
    maxMeters: Float = 5_000f,   // максимум (по умолчанию 10 км)
    onChanged: (Float) -> Unit
) {
    var distance by remember { mutableFloatStateOf(meters) }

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

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 8.dp)
    ) {
        Box {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "1 м",
                    style = TextStyle(fontSize = 14.sp)
                )

                Text(
                    modifier = Modifier.weight(1f),
                    text = "${
                        viewModel.getTranslateString(
                            stringResource(id = R.string.distance),
                            0
                        )
                    }: ${formatDistance(distance)}",
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontSize = 16.sp)
                )

                Text(
                    text = formatDistance(maxMeters),
                    style = TextStyle(fontSize = 14.sp)
                )
            }

            Slider(
                modifier = Modifier.padding(top = 18.dp),
                value = distance.coerceIn(0f, maxMeters),
                colors = SliderDefaults.colors(
                    activeTrackColor = colorResource(id = R.color.blue),   // выбранная слева
                    inactiveTrackColor = Color.LightGray,                       // справа
                    activeTickColor = colorResource(id = R.color.blue),
                    inactiveTickColor = Color.LightGray,
                    thumbColor = colorResource(id = R.color.blue)
                ),
                onValueChange = {
                    // шаг 100м, чтобы не прыгало по 1 метру (можешь убрать если не надо)
                    val stepped = (it / 100f).toInt() * 100f
                    distance = stepped.coerceIn(0f, maxMeters)
                    onChanged(distance)
                },
                valueRange = 0f..maxMeters
            )
        }
    }
}
