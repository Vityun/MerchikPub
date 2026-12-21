package ua.com.merchik.merchik.features.main.Main

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ua.com.merchik.merchik.Activities.Features.FeaturesActivity
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.Utils.FaceValue
import ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers.FaceSaveGuard
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.ViewHolders.AkciyaSelectionDataHolder
import ua.com.merchik.merchik.ViewHolders.ErrorSelectionDataHolder
import ua.com.merchik.merchik.data.Database.Room.UsersSDB
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.data.TovarFieldLabels
import ua.com.merchik.merchik.dataLayer.ContextUI
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.model.ClickTextAction
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.FieldValue
import ua.com.merchik.merchik.dataLayer.model.IMAGE_DISPLAY_MODE_SETTINGS_KEY
import ua.com.merchik.merchik.dataLayer.model.ImageDisplayMode
import ua.com.merchik.merchik.dataLayer.model.SettingsItemUI
import ua.com.merchik.merchik.dataLayer.model.TextField
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.features.calendar.MerchikDatePickerDialog
import ua.com.merchik.merchik.features.main.DBViewModels.AkciyaDBViewModel
import ua.com.merchik.merchik.features.main.DBViewModels.AkciyaPresence
import ua.com.merchik.merchik.features.main.DBViewModels.ErrorDBViewModel
import ua.com.merchik.merchik.features.main.componentsUI.CopyableBarcodeText
import ua.com.merchik.merchik.features.main.componentsUI.ValidationTooltip
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

@Composable
fun Float.toPx() = with(LocalDensity.current) { this@toPx.sp.toPx() }

private const val PRODUCT_CODE_TAG = "PRODUCT_CODE_TAG"
private val EDITOR_ISO_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val EDITOR_DISPLAY_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)


@Composable
fun ItemFieldValue(
    item: DataItemUI,
    fieldValue: FieldValue,
    visibilityField: Int? = null,
    onClickProductCode: ((DataItemUI, FieldValue, ClickTextAction) -> Unit)? = null,
    onLongClickProductCode: ((DataItemUI, FieldValue, ClickTextAction) -> Unit)? = null
) {
    val productBarcode = if (fieldValue.key.equals("barcode", ignoreCase = true)) {
        (item.rawObj.firstOrNull { it is TovarDB } as? TovarDB)
            ?.barcode?.takeIf { it.isNotBlank() }
    } else null

    Row(Modifier.fillMaxWidth()) {
        if (visibilityField == View.VISIBLE) {
            ItemTextField(
                textField = fieldValue.field,
                modifier = Modifier.weight(1f)
            )
        }

        if (productBarcode != null) {
            CopyableBarcodeText(
                barcode = productBarcode,
                modifier = Modifier.weight(2f),
                textAlign = TextAlign.Start,
                style = LocalTextStyle.current.copy(
                    fontWeight = fieldValue.value.modifierValue?.fontWeight,
                    fontStyle = fieldValue.value.modifierValue?.fontStyle ?: FontStyle.Normal
                )
            )
        } else {
            ItemTextField(
                textField = fieldValue.value,
                modifier = Modifier.weight(2f),
                onClick = { action ->
                    onClickProductCode?.invoke(item, fieldValue, action)
                },
                onLongClick = { action ->
                    onLongClickProductCode?.invoke(item, fieldValue, action)
                }
            )
        }
    }
}

@Composable
fun ItemFieldValue(it: FieldValue, visibilityField: Int? = null) {
//    Globals.writeToMLOG("INFO", "MainUI.ItemUI.ItemFieldValue","visibilityField: ${visibilityField == View.VISIBLE} | " +
//            "it.field.value: ${it.field.value} | it.value.value: ${it.value.value}, it.value.rawValue: ${it.value.rawValue}")
//    Log.e("INFO", "MainUI.ItemUI.ItemFieldValue visibilityField: ${visibilityField == View.VISIBLE} | " +
//            "it.field.value: ${it.field.value} | it.value.value: ${it.value.value}, it.value.rawValue: ${it.value.rawValue}")
    Row(Modifier.fillMaxWidth()) {
        if (visibilityField == View.VISIBLE) {
            ItemTextField(it.field, Modifier.weight(1f))
        }
//        ###########################
        ItemTextField(it.value, Modifier.weight(2f))
    }
}

@Composable
private fun ItemTextField(it: TextField, modifier: Modifier? = null) {
    Text(
        text = it.value,
        fontWeight = it.modifierValue?.fontWeight,
        fontStyle = it.modifierValue?.fontStyle,
        color = it.modifierValue?.textColor ?: Color.Black,
        textDecoration = it.modifierValue?.textDecoration,
        maxLines = it.modifierValue?.maxLine ?: 3,
        overflow = TextOverflow.Ellipsis,
        modifier = (modifier ?: Modifier)
            .padding(
                start = it.modifierValue?.padding?.start ?: 0.dp,
                top = it.modifierValue?.padding?.top ?: 0.dp,
                end = it.modifierValue?.padding?.end ?: 0.dp,
                bottom = it.modifierValue?.padding?.bottom ?: 0.dp,
            )
            .then(it.modifierValue?.alignment?.let {
                Modifier.wrapContentWidth(it)
            } ?: Modifier)
            .then(it.modifierValue?.background?.let {
                Modifier.background(color = it)
            } ?: Modifier)
    )
}

@Composable
private fun ItemTextField(
    textField: TextField,
    modifier: Modifier? = null,
    onClick: ((ClickTextAction) -> Unit)? = null,
    onLongClick: ((ClickTextAction) -> Unit)? = null
) {
    val finalModifier = (modifier ?: Modifier)
        .padding(
            start = textField.modifierValue?.padding?.start ?: 0.dp,
            top = textField.modifierValue?.padding?.top ?: 0.dp,
            end = textField.modifierValue?.padding?.end ?: 0.dp,
            bottom = textField.modifierValue?.padding?.bottom ?: 0.dp,
        )
        .then(
            textField.modifierValue?.alignment?.let {
                Modifier.wrapContentWidth(it)
            } ?: Modifier
        )
        .then(
            textField.modifierValue?.background?.let {
                Modifier.background(color = it)
            } ?: Modifier
        )

    val productCodeText = textField.productCodeText

    if (productCodeText == null) {
        Text(
            text = textField.value,
            fontWeight = textField.modifierValue?.fontWeight,
            fontStyle = textField.modifierValue?.fontStyle,
            color = textField.modifierValue?.textColor ?: Color.Black,
            textDecoration = textField.modifierValue?.textDecoration,
            maxLines = textField.modifierValue?.maxLine ?: 3,
            overflow = TextOverflow.Ellipsis,
            modifier = finalModifier
        )
        return
    }

    val baseTextStyle = TextStyle(
        fontSize = 14.sp,
        fontWeight = textField.modifierValue?.fontWeight,
        fontStyle = textField.modifierValue?.fontStyle ?: FontStyle.Normal,
        color = textField.modifierValue?.textColor ?: Color.Black
    )

    val annotated = remember(productCodeText) {
        buildAnnotatedString {
            var cursor = 0

            productCodeText.parts.forEach { part ->
                val start = cursor
                append(part.text)
                cursor += part.text.length
                val end = cursor

                addStyle(
                    style = SpanStyle(
                        color = part.color,
                        textDecoration = if (productCodeText.underline) {
                            TextDecoration.Underline
                        } else {
                            TextDecoration.None
                        }
                    ),
                    start = start,
                    end = end
                )
            }

            productCodeText.clickAction?.let { action ->
                addStringAnnotation(
                    tag = PRODUCT_CODE_TAG,
                    annotation = action.actionId + "|" + (action.argument ?: ""),
                    start = 0,
                    end = length
                )
            }
        }
    }

    val clickAction = productCodeText.clickAction

    if (clickAction != null && (onClick != null || onLongClick != null)) {
        Text(
            text = annotated,
            style = baseTextStyle,
            maxLines = textField.modifierValue?.maxLine ?: 3,
            overflow = TextOverflow.Ellipsis,
            modifier = finalModifier.combinedClickable(
                onClick = {
                    onClick?.invoke(
                        ClickTextAction(
                            actionId = clickAction.actionId,
                            argument = clickAction.argument
                        )
                    )
                },
                onLongClick = {
                    onLongClick?.invoke(
                        ClickTextAction(
                            actionId = clickAction.actionId,
                            argument = clickAction.argument
                        )
                    )
                }
            )
        )
    } else {
        Text(
            text = annotated,
            style = baseTextStyle,
            maxLines = textField.modifierValue?.maxLine ?: 3,
            overflow = TextOverflow.Ellipsis,
            modifier = finalModifier
        )
    }
}

@Composable
fun SettingsItemView(
    item: SettingsItemUI,
    enabled: Boolean = true,
    onItemChanged: (SettingsItemUI) -> Unit = {}
) {
    var isChecked by remember(item.key, item.isEnabled) { mutableStateOf(item.isEnabled) }
    var imageDisplayMode by remember(item.key, item.imageDisplayMode) {
        mutableStateOf(item.imageDisplayMode ?: ImageDisplayMode.DEFAULT)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = item.text, modifier = Modifier
                .padding(start = 10.dp)
                .align(Alignment.CenterVertically)
        )

        Spacer(modifier = Modifier.weight(1f))

        if (item.key == IMAGE_DISPLAY_MODE_SETTINGS_KEY) {
            ImageDisplayModeIcon(
                mode = imageDisplayMode,
                modifier = Modifier
                    .padding(end = 8.dp, top = 6.dp, bottom = 6.dp)
                    .clickable(enabled = enabled) {
                        val nextMode = imageDisplayMode.next()
                        imageDisplayMode = nextMode
                        item.imageDisplayMode = nextMode
                        onItemChanged(item.copy(imageDisplayMode = nextMode))
                    }
            )
        } else {
            Checkbox(
                checked = isChecked,
                enabled = enabled,
                colors = CheckboxDefaults.colors(
                    disabledCheckedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                ),
                onCheckedChange = { checked ->
                    isChecked = checked
                    item.isEnabled = checked
                    onItemChanged(item.copy(isEnabled = checked))
                }
            )
        }
    }
}

@Composable
fun ImageDisplayModeIcon(
    mode: ImageDisplayMode,
    modifier: Modifier = Modifier,
    iconSize: Dp = 32.dp,
    showFrame: Boolean = true,
    strokeColor: Color = Color.Gray,
    lineColor: Color = Color(0xFF777777)
) {
    val fillColor = Color(0xFFECECEC)
    val iconModifier = if (showFrame) {
        modifier
            .size(iconSize)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, strokeColor, RoundedCornerShape(6.dp))
            .background(Color.White)
            .padding(4.dp)
    } else {
        modifier.size(iconSize)
    }
    val defaultImageSize = if (showFrame) 11.dp else 15.dp
    val defaultLineWidth = if (showFrame) 10.dp else 11.dp
    val defaultLineHeight = if (showFrame) 2.dp else 1.5.dp
    val singleImageSize = if (showFrame) 19.dp else 25.dp
    val twoTileSize = if (showFrame) 10.dp else 12.dp
    val threeTileSize = if (showFrame) 6.dp else 7.dp

    Box(
        modifier = iconModifier,
        contentAlignment = Alignment.Center
    ) {
        when (mode) {
            ImageDisplayMode.DEFAULT -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(defaultImageSize)
                        .border(1.dp, strokeColor, RoundedCornerShape(2.dp))
                        .background(fillColor)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .width(defaultLineWidth)
                                .height(defaultLineHeight)
                                .background(lineColor, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }

            ImageDisplayMode.SINGLE_IMAGE -> Box(
                modifier = Modifier
                    .size(singleImageSize)
                    .border(1.dp, strokeColor, RoundedCornerShape(3.dp))
                    .background(fillColor)
            )

            ImageDisplayMode.TWO_COLUMNS -> ImageDisplayModeTiles(
                count = 2,
                strokeColor = strokeColor,
                fillColor = fillColor,
                tileSize = twoTileSize
            )

            ImageDisplayMode.THREE_COLUMNS -> ImageDisplayModeTiles(
                count = 3,
                strokeColor = strokeColor,
                fillColor = fillColor,
                tileSize = threeTileSize
            )
        }
    }
}

@Composable
private fun ImageDisplayModeTiles(
    count: Int,
    strokeColor: Color,
    fillColor: Color,
    tileSize: Dp
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) {
            Box(
                modifier = Modifier
                    .size(tileSize)
                    .border(1.dp, strokeColor, RoundedCornerShape(2.dp))
                    .background(fillColor)
            )
        }
    }
}

@Composable
fun FontSizeSlider(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    size: Float,
    onChanged: (Float) -> Unit
) {
    var fontSize by remember { mutableStateOf(size) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
    ) {
        Box {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "А",
                    style = TextStyle(fontSize = 14.sp)
                )

                Text(
                    modifier = Modifier.weight(1f),
                    text = viewModel.getTranslateString(
                        stringResource(id = R.string.ui_font_size),
                        5999
                    ),
                    textAlign = TextAlign.Center,
                    style = TextStyle(fontSize = fontSize.sp)
                )

                Text(
                    text = "А",
                    style = TextStyle(fontSize = 30.sp)
                )
            }

            Slider(
                modifier = Modifier.padding(top = 18.dp),
                value = fontSize,
                enabled = false,
                onValueChange = {
                    fontSize = it
                    onChanged(it)
                },
                valueRange = 14f..30f,
            )
        }
    }
}


@Composable
fun AnchoredAnimatedDialog(
    visible: Boolean,
    anchorRect: Rect?,                 // Rect кнопки (boundsInWindow)
    onDismissRequest: () -> Unit,       // меняем твой showXxxDialog=false ТОЛЬКО тут
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
    onClosed: (() -> Unit)? = null,
    content: @Composable (requestClose: () -> Unit) -> Unit
) {
    var hostVisible by remember { mutableStateOf(false) }
    var targetRect by remember { mutableStateOf<Rect?>(null) }

    val scope = rememberCoroutineScope()
    val p = remember { Animatable(0f) } // 0 -> в кнопке, 1 -> на месте

    suspend fun playClose() {
        // если anchorRect ещё неизвестен — просто закрываем как есть
        p.animateTo(0f, tween(750, easing = FastOutSlowInEasing))
        hostVisible = false
        onDismissRequest()
        onClosed?.invoke()
    }

    val requestClose: () -> Unit = {
        scope.launch { playClose() }
    }

    val user: UsersSDB? = RoomManager.SQL_DB.usersDao().getUserById(Globals.getCurrentUserId())
    val animationTime = when {
        user == null -> 850
        user.reportDate05 == null -> 2650
        user.reportDate20 == null -> 1550
        else -> 850
    }

    LaunchedEffect(visible) {
        if (visible) {
            hostVisible = true
            p.snapTo(0f)

            // Ждём промера контента, чтобы старт был строго "из кнопки", без рывков
            // ✅ ждём и targetRect, и anchorRect
            snapshotFlow { anchorRect to targetRect }
                .filter { it.first != null && it.second != null }
                .first()

            // 2550 - скорость до 5й отчетности
            // 1550 - до 20й
            // 850 - по умолчанию
            p.animateTo(1f, tween(animationTime, easing = FastOutSlowInEasing))
        } else if (hostVisible) {
            playClose()
        }
    }

    if (!hostVisible) return

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true,
            dismissOnBackPress = true
        )
    ) {
        val dialogView = LocalView.current

        Box(Modifier.fillMaxSize()) {
            // Прозрачный слой для клика "мимо" (затемнение даёт сам Dialog)
            Box(
                modifier = Modifier
                    .matchParentSize()
            )

            // Контент диалога, который мы анимируем
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(padding)
                    .onGloballyPositioned { coords ->
                        val r = coords.boundsInWindow()
                        val loc = IntArray(2)
                        dialogView.getLocationOnScreen(loc)
                        targetRect = Rect(
                            left = r.left + loc[0],
                            top = r.top + loc[1],
                            right = r.right + loc[0],
                            bottom = r.bottom + loc[1]
                        )
                    }
                    .anchoredTransform(anchorRect, targetRect) { p.value },
                contentAlignment = Alignment.TopCenter
            ) {
                content(requestClose)
            }
        }
    }
}

@Composable
fun ImageCommentFieldsBlock(
    item: DataItemUI,
    fields: List<FieldValue>,
    onClick: (DataItemUI, FieldValue) -> Unit
) {
    if (fields.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp,
                start = 4.dp)
    ) {
        fields.forEach { field ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onClick(item, field) },
                        onLongClick = { onClick(item, field) }
                    )
            ) {
                ItemFieldValue(
                    item = item,
                    fieldValue = field,
                    visibilityField = View.GONE,
                    onClickProductCode = null,
                    onLongClickProductCode = null
                )
            }
        }
    }
}

@Stable
data class Flying<T>(
    val item: T,
    val startOffset: IntOffset,
    val size: IntSize
)

@Stable
data class Dragging<T>(
    val item: T,
    val size: IntSize,
    val offset: MutableState<Offset> // Текущая позиция «призрака»
)

@Stable
data class Shrinking<T>(
    val item: T,
    val startOffset: IntOffset,
    val size: IntSize
)

@Stable
private data class ItemRect(val offset: IntOffset, val size: IntSize)


@Composable
fun Modifier.captureBoundsInWindow(onCaptured: (Rect) -> Unit): Modifier =
    onGloballyPositioned { coords -> onCaptured(coords.boundsInWindow()) }


@Composable
fun Modifier.captureBoundsInScreen(onCaptured: (Rect) -> Unit): Modifier {
    val view = LocalView.current
    return onGloballyPositioned { coords ->
        val r = coords.boundsInWindow()
        val loc = IntArray(2)
        view.getLocationOnScreen(loc) // <-- сдвиг окна на экране
        onCaptured(
            Rect(
                left = r.left + loc[0],
                top = r.top + loc[1],
                right = r.right + loc[0],
                bottom = r.bottom + loc[1]
            )
        )
    }
}


@Stable
class PulseController {
    internal var trigger by mutableIntStateOf(0)
        private set

    fun pulse() {
        trigger++
    }
}

@Composable
fun rememberPulseController() = remember { PulseController() }

@Composable
fun Modifier.pulseOn(controller: PulseController, pulseCount: Int = 2): Modifier {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(controller.trigger, pulseCount) {
        if (controller.trigger != 0) scale.animatePulseBurst(pulseCount)
    }

    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

internal suspend fun Animatable<Float, AnimationVector1D>.animatePulseBurst(pulseCount: Int) {
    snapTo(1f)
    repeat(pulseCount) {
        animateTo(0.85f, tween(110))
        animateTo(1f, tween(160))
    }
}

@Composable
private fun StepperButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(6.dp))
//            .background(Color(0xFFF4F4F4))
            .background(Color.LightGray)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun rememberInlineInputValue(value: String, numeric: Boolean = false, roundFace: Boolean = false): MutableState<String> {
    val localValue = remember { mutableStateOf(value) }
    var previousValue by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        localValue.value = refreshedInlineInputValue(previousValue, localValue.value, value, numeric, roundFace)
        previousValue = value
    }
    return localValue
}

@Composable
fun NumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    roundFace: Boolean = false,
    faceInputLimit: Int = FaceValue.MAX_INPUT
) {
    val context = LocalContext.current
    val transfer = LocalProductTransfer.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var inputState by remember { mutableStateOf(InlineNumberInputState()) }
    var localValue by rememberInlineInputValue(value, numeric = true, roundFace = true)

    BasicTextField(
        value = inputState.displayedValue(localValue),
        onValueChange = { input ->
            if (roundFace && !FaceSaveGuard.checkInputLimit(context, input, faceInputLimit)) return@BasicTextField
            val prepared = runCatching { ua.com.merchik.merchik.Utils.CountValue.draft(input) }
                .getOrNull() ?: return@BasicTextField
            inputState = inputState.onInput(prepared)
            localValue = prepared.ifBlank { "0" }
            onValueChange(ua.com.merchik.merchik.Utils.CountValue.input(localValue))
        },
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(
            textAlign = TextAlign.Center
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (roundFace) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = {
            localValue = FaceValue.display(localValue)
            defaultKeyboardAction(ImeAction.Done)
            if (transfer != null) focus.clearFocus()
        }),
        modifier = Modifier
            .width(74.dp)
            .height(38.dp)
            .padding(horizontal = 8.dp)
            .onFocusChanged { focusState ->
                if (!focusState.isFocused) localValue = FaceValue.display(localValue)
                inputState = inputState.onFocusChanged(focusState.isFocused, localValue)
            },
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, Color.LightGray, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                innerTextField()
            }
        }
    )
}

@Composable
fun DecimalNumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    controlled: Boolean = false,
    errorMessage: String? = null,
    tooltipEnabled: Boolean = true,
    onFocusChange: (Boolean) -> Unit = {},
    onDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    formatAsPrice: Boolean = false,
    selectAllOnTap: (() -> Boolean)? = null
) {
    var localValue by rememberInlineInputValue(value, numeric = true)
    var inputState by remember { mutableStateOf(InlineNumberInputState()) }
    val currentValue = if (controlled) value else localValue
    val displayed = inputState.displayedValue(currentValue, formatAsPrice)
    var editor by remember { mutableStateOf(TextFieldValue(displayed)) }
    val interactions = remember { MutableInteractionSource() }
    val shouldSelect by rememberUpdatedState(selectAllOnTap)
    val latestValue by rememberUpdatedState(currentValue)
    if (selectAllOnTap != null) LaunchedEffect(interactions) {
        interactions.interactions.collect {
            if (it is PressInteraction.Release && inputState.focused && shouldSelect?.invoke() == true) {
                val text = inputState.displayedValue(latestValue, formatAsPrice)
                editor = TextFieldValue(text, TextRange(0, text.length))
            }
        }
    }

    ValidationTooltip(errorMessage, inputState.focused && tooltipEnabled) {
        BasicTextField(
            value = editor.copy(text = displayed),
            interactionSource = interactions,
            onValueChange = { input ->
                editor = input
                if (input.text == displayed) return@BasicTextField
                val prepared = normalizeDecimalNumberInput(input.text)
                if (prepared != input.text) editor = input.copy(text = prepared)
                inputState = inputState.onInput(prepared)
                localValue = prepared.ifBlank { "0" }

                if (controlled || !localValue.endsWith(".")) {
                    onValueChange(localValue)
                }
            },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                if (onDone != null) onDone() else defaultKeyboardAction(ImeAction.Done)
            }),
            modifier = modifier
                .width(152.dp)
                .height(38.dp)
                .onFocusChanged {
                    inputState = inputState.onFocusChanged(it.isFocused, currentValue)
                    onFocusChange(it.isFocused)
                }
                .onPreviewKeyEvent {
                    if (onDone != null && (it.key == Key.Enter || it.key == Key.NumPadEnter)) {
                        if (it.type == KeyEventType.KeyUp) onDone()
                        true
                    } else false
                },
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            1.dp,
                            if (errorMessage != null) Color(0xFFD32F2F) else Color.LightGray,
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    innerTextField()
                }
            }
        )
    }
}

private const val MIN_COMMENT_MEANINGFUL_CHARS = 10

private fun String.meaningfulCharsCount(): Int {
    return count { it.isLetterOrDigit() }
}

@Composable
fun TextEditorRow(
    title: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        TextInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = "Введіть примітку",
            minMeaningfulChars = MIN_COMMENT_MEANINGFUL_CHARS,
            tooShortHint = "Закоротка примітка"
        )
    }
}

@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    minMeaningfulChars: Int = 0,
    tooShortHint: String = ""
) {
    var localValue by rememberInlineInputValue(value)

    val meaningfulCount = remember(localValue) {
        localValue.meaningfulCharsCount()
    }

    val hasValidation = minMeaningfulChars > 0
    val isEmpty = localValue.isBlank()
    val isTooShort = hasValidation && !isEmpty && meaningfulCount < minMeaningfulChars

    val borderColor = if (isTooShort) Color.Red else Color.LightGray

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        BasicTextField(
            value = localValue,
            onValueChange = { input ->
                localValue = input

                val count = input.meaningfulCharsCount()
                val validToSave = minMeaningfulChars <= 0 ||
                        input.isBlank() ||
                        count >= minMeaningfulChars

                if (validToSave) {
                    onValueChange(input)
                }
            },
            singleLine = false,
            textStyle = LocalTextStyle.current.copy(
                textAlign = TextAlign.Start,
                color = Color.Black
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp)
                        .border(1.dp, borderColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    if (localValue.isBlank() && placeholder.isNotBlank()) {
                        Text(
                            text = placeholder,
                            color = Color.Gray
                        )
                    }
                    innerTextField()
                }
            }
        )

        if (isTooShort) {
            Text(
                text = "$tooShortHint. Мінімальна кількість символів: $minMeaningfulChars",
                color = Color.Red,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

@Composable
fun NumberEditorRow(
    title: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onValueChange: (String) -> Unit,
    roundFace: Boolean = false,
    faceInputLimit: Int = FaceValue.MAX_INPUT
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 2
        )

        StepperButton(text = "−", onClick = onMinus)

        NumberInput(
            value = value,
            onValueChange = onValueChange,
            roundFace = roundFace,
            faceInputLimit = faceInputLimit
        )
        StepperButton(text = "+", onClick = onPlus)
    }
}

@Composable
fun DecimalNumberEditorRow(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    formatAsPrice: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 3
        )

        DecimalNumberInput(
            value = value,
            onValueChange = onValueChange,
            formatAsPrice = formatAsPrice
        )
    }
}

private fun parseEditorDate(value: String): LocalDate? {
    val trimmed = value.trim()
    if (trimmed.isBlank() || trimmed == "0000-00-00") return null

    return runCatching {
        LocalDate.parse(trimmed, EDITOR_ISO_DATE_FORMATTER)
    }.getOrElse {
        runCatching {
            LocalDate.parse(trimmed, EDITOR_DISPLAY_DATE_FORMATTER)
        }.getOrNull()
    }
}

private fun formatEditorDisplayDate(value: String): String {
    return parseEditorDate(value)
        ?.format(EDITOR_DISPLAY_DATE_FORMATTER)
        .orEmpty()
}

private fun formatEditorDateDigits(digits: String): String {
    return buildString {
        digits.take(8).forEachIndexed { index, char ->
            if (index == 2 || index == 4) append('.')
            append(char)
        }
    }
}

private fun isValidEditorDateDigits(digits: String): Boolean {
    if (digits.isEmpty()) return true

    val dayFirst = digits.getOrNull(0)
    if (dayFirst != null && dayFirst !in '0'..'3') return false

    if (digits.length >= 2) {
        val day = digits.substring(0, 2).toIntOrNull() ?: return false
        if (day !in 1..31) return false
    }

    val monthFirst = digits.getOrNull(2)
    if (monthFirst != null && monthFirst !in '0'..'1') return false

    if (digits.length >= 4) {
        val month = digits.substring(2, 4).toIntOrNull() ?: return false
        if (month !in 1..12) return false
    }

    if (digits.length == 8) {
        val day = digits.substring(0, 2).toIntOrNull() ?: return false
        val month = digits.substring(2, 4).toIntOrNull() ?: return false
        val year = digits.substring(4, 8).toIntOrNull() ?: return false
        if (year <= 0) return false

        runCatching {
            LocalDate.of(year, month, day)
        }.getOrNull() ?: return false
    }

    return true
}

private fun parseEditorDisplayDate(value: String): LocalDate? {
    val digits = value.filter { it.isDigit() }
    if (digits.length != 8 || !isValidEditorDateDigits(digits)) return null

    val day = digits.substring(0, 2).toInt()
    val month = digits.substring(2, 4).toInt()
    val year = digits.substring(4, 8).toInt()

    return runCatching {
        LocalDate.of(year, month, day)
    }.getOrNull()
}

private fun editorDateSelectionOffset(formatted: String, digitCount: Int): Int {
    if (digitCount <= 0) return 0

    var seenDigits = 0
    formatted.forEachIndexed { index, char ->
        if (char.isDigit()) {
            seenDigits++
            if (seenDigits == digitCount) {
                return index + 1
            }
        }
    }

    return formatted.length
}

private fun normalizeEditorDateInput(
    input: TextFieldValue,
    fallback: TextFieldValue
): TextFieldValue {
    val digits = input.text.filter { it.isDigit() }.take(8)
    if (!isValidEditorDateDigits(digits)) return fallback

    val formatted = formatEditorDateDigits(digits)
    if (input.text == formatted) {
        return input.copy(
            selection = TextRange(input.selection.end.coerceIn(0, formatted.length))
        )
    }

    val selectionEnd = input.selection.end.coerceIn(0, input.text.length)
    val selectedDigitCount = input.text
        .take(selectionEnd)
        .count { it.isDigit() }
        .coerceAtMost(digits.length)
    val cursor = editorDateSelectionOffset(formatted, selectedDigitCount)

    return TextFieldValue(
        text = formatted,
        selection = TextRange(cursor)
    )
}

private fun createEditorDateFieldValue(value: String): TextFieldValue {
    val text = formatEditorDisplayDate(value)
    return TextFieldValue(
        text = text,
        selection = TextRange(text.length)
    )
}

@Composable
fun DateEditorRow(
    title: String,
    value: String,
    onDateSelected: (String) -> Unit
) {
    var selectedDate by remember(value) {
        mutableStateOf(parseEditorDate(value) ?: LocalDate.now())
    }
    var displayValue by remember(value) {
        mutableStateOf(createEditorDateFieldValue(value))
    }
    var showDateDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            maxLines = 2
        )

        Box(
            modifier = Modifier
                .height(38.dp)
                .width(152.dp)
                .border(1.dp, Color.LightGray, RoundedCornerShape(6.dp))
                .padding(start = 6.dp, end = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = displayValue,
                    onValueChange = { input ->
                        val previousText = displayValue.text
                        val normalized = normalizeEditorDateInput(input, displayValue)
                        displayValue = normalized

                        if (normalized.text != previousText) {
                            parseEditorDisplayDate(normalized.text)?.let { date ->
                                selectedDate = date
                                onDateSelected(date.format(EDITOR_ISO_DATE_FORMATTER))
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(
                        textAlign = TextAlign.Center,
                        color = LocalContentColor.current
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .height(38.dp)
                        .weight(1f),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (displayValue.text.isBlank()) {
                                Text(
                                    text = TovarFieldLabels.DATE_HINT,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    color = Color.Gray
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                Icon(
                    imageVector = Icons.Filled.DateRange,
                    contentDescription = "Відкрити календар",
                    tint = Color.Gray,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            showDateDialog = true
                        }
                        .padding(4.dp)
                )
            }
        }
    }

    MerchikDatePickerDialog(
        visible = showDateDialog,
        initialDate = selectedDate,
        title = title,
        onDateSelected = { newDate ->
            selectedDate = newDate
            val newDisplayValue = newDate.format(EDITOR_DISPLAY_DATE_FORMATTER)
            displayValue = TextFieldValue(
                text = newDisplayValue,
                selection = TextRange(newDisplayValue.length)
            )
            onDateSelected(newDate.format(EDITOR_ISO_DATE_FORMATTER))
        },
        onDismiss = { showDateDialog = false }
    )
}

@Composable
fun SelectEditorRow(
    title: String,
    selectedValue: String,
    choices: List<InlineChoiceUi>,
    onSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(text = title, modifier = Modifier.padding(bottom = 6.dp))

        ChoiceDropDown(
            selectedId = selectedValue,
            choices = choices,
            onSelected = onSelected
        )
    }
}

@Composable
fun AkciyaSelectorRow(
    title: String,
    presence: AkciyaPresence,
    selectedAkciyaId: String?,
    selectedAkciyaName: String,
    onPresenceChanged: (AkciyaPresence) -> Unit,
    onSelected: (id: String?, title: String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val id = AkciyaSelectionDataHolder.selectedId
            val name = AkciyaSelectionDataHolder.selectedName.orEmpty()

            if (name.isNotBlank()) {
                onSelected(id, name)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f)
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = presence == AkciyaPresence.HAS,
                    onCheckedChange = { checked ->
                        onPresenceChanged(
                            if (checked) AkciyaPresence.HAS else AkciyaPresence.UNSET
                        )
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color(0xFF1565C0),
                        uncheckedColor = Color.Gray,
                        checkmarkColor = Color.White
                    )
                )
                Text(text = "є",
                    color = if (presence == AkciyaPresence.HAS) Color.Black else Color.Black.copy(alpha = 0.45f)
                )

                Spacer(Modifier.width(8.dp))

                Checkbox(
                    checked = presence == AkciyaPresence.NONE,
                    onCheckedChange = { checked ->
                        onPresenceChanged(
                            if (checked) AkciyaPresence.NONE else AkciyaPresence.UNSET
                        )
                        onSelected(null, "")
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Color(0xFF1565C0),
                        uncheckedColor = Color.Gray,
                        checkmarkColor = Color.White
                    )
                )
                Text(text = "немає",
                    color = if (presence == AkciyaPresence.NONE) Color.Black else Color.Black.copy(alpha = 0.45f))
            }
        }

        val displayText = when {
            selectedAkciyaName.isNotBlank() -> selectedAkciyaName
            else -> TovarFieldLabels.CHOOSE_PROMOTION
        }

        Text(
            text = displayText,
            color = Color(0xFF1565C0),
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .padding(top = 2.dp)
                .clickable {
                    AkciyaSelectionDataHolder.set(
                        id = selectedAkciyaId,
                        name = selectedAkciyaName
                    )

                    val intent = Intent(activity, FeaturesActivity::class.java)
                    val bundle = Bundle().apply {
                        putString("viewModel", AkciyaDBViewModel::class.java.canonicalName)
                        putString("contextUI", ContextUI.AKCIYA_FROM_TEXT_EDITOR.toString())
                        putString("modeUI", ModeUI.ONE_SELECT.toString())
                        putString("title", "Тип акції")
                        putString("subTitle", "## ${TovarFieldLabels.CHOOSE_PROMOTION}")
                    }
                    intent.putExtras(bundle)
                    launcher.launch(intent)
                }
        )
    }
}


@Composable
fun TextAndSelectEditorRow(
    title: String = TovarFieldLabels.ERROR_ID,
    text: String,
    selectedId: String?,
    selectedValue: String,
    emptySelectionText: String,
    onTextChanged: (String) -> Unit,
    onSelected: (id: String?, title: String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val id = ErrorSelectionDataHolder.selectedId
            val name = ErrorSelectionDataHolder.selectedName.orEmpty()

            if (name.isNotBlank()) {
                onSelected(id, name)
//                onTextChanged(name)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        val displayText = selectedValue.ifBlank {
            emptySelectionText
        }

        Text(
            text = displayText,
            color = Color(0xFF1565C0),
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .padding(bottom = 8.dp)
                .clickable {
                    ErrorSelectionDataHolder.set(
                        id = selectedId,
                        name = selectedValue
                    )

                    val intent = Intent(activity, FeaturesActivity::class.java)
                    val bundle = Bundle().apply {
                        putString("viewModel", ErrorDBViewModel::class.java.canonicalName)
                        putString("contextUI", ContextUI.ERROR_FROM_TEXT_EDITOR.toString())
                        putString("modeUI", ModeUI.ONE_SELECT.toString())
                        putString("title", title)
                        putString("subTitle", "## $emptySelectionText")
                    }
                    intent.putExtras(bundle)

                    launcher.launch(intent)
                }
        )

        TextInput(
            value = text,
            onValueChange = onTextChanged,
            minMeaningfulChars = 1,
            placeholder = TovarFieldLabels.ERROR_DESCRIPTION,
            tooShortHint = "Введіть опис помилки"
        )
    }
}

@Composable
fun ChoiceDropDown(
    selectedId: String,
    choices: List<InlineChoiceUi>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val selectedTitle = choices
        .firstOrNull { it.id == selectedId }
        ?.title
        ?: "Оберіть значення"

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = selectedTitle,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Text("▼")
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice.title) },
                    onClick = {
                        expanded = false
                        onSelected(choice.id)
                    }
                )
            }
        }
    }
}

@Composable
fun PhotoEditorRow(
    title: String = TovarFieldLabels.STOCK_PHOTO,
    onTakePhoto: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f)
        )

        Button(
            onClick = onTakePhoto,
            modifier = Modifier
                .width(152.dp)
                .height(38.dp),
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) {
            Text(
                text = "Фото",
                maxLines = 1
            )
        }
    }
}
