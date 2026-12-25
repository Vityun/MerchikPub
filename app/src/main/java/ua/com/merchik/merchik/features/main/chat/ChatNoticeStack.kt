package ua.com.merchik.merchik.features.main.chat

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import ua.com.merchik.merchik.Activities.ToolbarActivity.ToolbarAction
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatNoticeRow
import ua.com.merchik.merchik.features.main.Main.anchoredTransform
import ua.com.merchik.merchik.features.main.Main.captureBoundsInWindow
import ua.com.merchik.merchik.features.main.componentsUI.ImageButton

private const val DISPLAY_MS = 10_000L
private val BUTTON_SIZE = 40.dp
private const val SLIDE_MS = 310
private const val CLOSE_STEP_MS = 140
private const val ENTER_MS = 700
private const val FLIGHT_MS = 750
private const val MOVE_MS = 320

private fun View.chatSlot(): ToolbarAction.ActionSlot? =
    (rootView.findViewById<View>(R.id.menu_toolbar_chat) as? ToolbarAction.ActionSlot)
        ?.takeIf { it.isShown && it.isLaidOut }

@Composable
private fun rememberChatTarget(view: View): ToolbarAction.ChatTarget? {
    // AppCompat can replace the toolbar action while the notification overlay stays mounted.
    var slot by remember(view) { mutableStateOf(view.chatSlot()) }
    DisposableEffect(view) {
        val observer = view.viewTreeObserver
        val listener = ViewTreeObserver.OnGlobalLayoutListener { slot = view.chatSlot() }
        observer.addOnGlobalLayoutListener(listener)
        onDispose { if (observer.isAlive) observer.removeOnGlobalLayoutListener(listener) }
    }
    return slot?.chatTarget
}

private fun Modifier.chatShade(brush: Brush, target: ToolbarAction.ChatTarget?, origin: Offset): Modifier {
    return drawWithCache {
        val background = Path().apply { addRect(Rect(Offset.Zero, size)) }
        val circle = target?.circle
        val shade = if (circle == null || circle.isEmpty) background else {
            // Both shapes are in window coordinates. The badge grows into a pill for wide counts.
            val holes = Path().apply {
                addOval(circle.translate(-origin))
                target.badge?.takeUnless { it.isEmpty }?.let { badge ->
                    addRoundRect(RoundRect(badge.translate(-origin), CornerRadius(badge.height / 2f)))
                }
            }
            Path.combine(PathOperation.Difference, background, holes)
        }
        onDrawBehind { drawPath(shade, brush) }
    }
}

@Composable
internal fun ChatCloseButton(onClick: () -> Unit) {
    val label = stringResource(R.string.close)
    ImageButton(
        modifier = Modifier.semantics { contentDescription = label },
        id = R.drawable.ic_letter_x, shape = CircleShape,
        colorImage = ColorFilter.tint(Color.Gray), sizeButton = BUTTON_SIZE, sizeImage = 25.dp,
        onClick = onClick
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ChatNoticeStack(
    notices: List<ChatNotice>,
    clearing: Boolean,
    open: (ChatNotice) -> Unit,
    dismiss: (ChatNotice) -> Unit,
    dismissAll: () -> Unit,
    settingsOpen: Boolean,
    onSettings: (Rect) -> Unit,
    takeFeedback: (List<ChatNotice>) -> Boolean,
    onAllGone: () -> Unit
) {
    val view = LocalView.current
    val chatTarget = rememberChatTarget(view)
    val feedback = remember(view) { ChatNoticeFeedback(view) }
    DisposableEffect(feedback) { onDispose { feedback.release() } }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        var origin by remember { mutableStateOf(Offset.Zero) }
        val chatCenter = chatTarget?.circle?.takeUnless { it.isEmpty }?.center?.minus(origin)
        val slot = ToolbarAction.SLOT_SIZE
        val endPadding = 8.dp
        val topPadding = if (chatCenter == null) {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 2.dp
        } else {
            (with(density) { chatCenter.y.toDp() } - slot / 2).coerceAtLeast(0.dp)
        }
        // Keep the real chat button and the trailing close button fixed. Center settings between them.
        val gap = if (chatCenter == null) 0.dp else {
            val x = with(density) { chatCenter.x.toDp() }
            val fromEnd = if (LocalLayoutDirection.current == LayoutDirection.Ltr) maxWidth - x else x
            val centerDistance = fromEnd - endPadding - slot / 2
            (centerDistance / 2 - slot).coerceAtLeast(0.dp)
        }
        val firstRowTop = topPadding + slot + 4.dp
        // One header and two lines of text per bubble, including space for the swipe gutters.
        val rowHeight = with(density) { 40.dp + maxOf(24.dp, 20.sp.toDp()) + 40.sp.toDp() }
        val heightLimit = maxHeight * (2f / 3f)
        val limit = ((heightLimit - firstRowTop - 4.dp) / rowHeight).toInt().coerceAtLeast(1)
        val ready = remember(notices, limit) { notices.visibleMessages(limit) }
        var visible by remember { mutableStateOf(emptyList<ChatNotice>()) }
        var expiryOrder by remember { mutableStateOf(emptyList<Int>()) }
        // Extend the fade to the same position even if just one message is visible.
        val fadeEnd = minOf(heightLimit, (firstRowTop + rowHeight * 1.5f) * 2f)
        val shade = Brush.verticalGradient(
            0f to Color.Black,
            0.25f to Color.Black.copy(alpha = 0.92f),
            0.5f to Color.Black.copy(alpha = 0.45f),
            1f to Color.Transparent,
            endY = with(density) { fadeEnd.toPx() }
        )
        LaunchedEffect(ready, clearing, settingsOpen) {
            if (clearing) {
                if (visible.isEmpty()) onAllGone()
                return@LaunchedEffect
            }
            if (settingsOpen) return@LaunchedEffect
            if (view.isShown && view.hasWindowFocus() && takeFeedback(ready)) {
                feedback.play()
                if (chatCenter != null) chatTarget.pulseBeforeArrival()
            }
            // Insert the new row only after the pulse, so the others don't move ahead of it.
            visible = ready
            expiryOrder = ready.expiryOrder(expiryOrder)
        }
        Column(
            Modifier.fillMaxWidth().heightIn(min = fadeEnd, max = heightLimit)
                .animateContentSize(tween(MOVE_MS))
                .onGloballyPositioned { origin = it.positionInWindow() }
                .chatShade(shade, chatTarget, origin).padding(top = topPadding)
        ) {
            Row(
                Modifier.align(Alignment.End).padding(end = endPadding),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                val settings = remember { ToolbarAction(R.drawable.ic_settings_empt) }
                val close = remember { ToolbarAction(R.drawable.ic_letter_x) }
                var settingsBounds by remember { mutableStateOf<Rect?>(null) }
                Box(Modifier.captureBoundsInWindow { settingsBounds = it }) {
                    settings.ActionButton(NOTICE_SETTINGS_TITLE, { settingsBounds?.let(onSettings) })
                }
                close.ActionButton(stringResource(R.string.close), dismissAll)
            }
            // A scrolling viewport would clip the flight above the list.
            LookaheadScope {
                Column(Modifier.padding(vertical = 4.dp)) {
                    visible.forEachIndexed { index, notice ->
                        key(notice.id, notice.preview) {
                            ChatNoticeBubble(
                                notice = notice,
                                chatTarget = chatTarget,
                                nextToExpire = notice.id == expiryOrder.firstOrNull(),
                                paused = settingsOpen,
                                closeStep = if (clearing) visible.lastIndex - index else null,
                                open = open,
                                dismiss = dismiss,
                                onGone = if (index == 0) onAllGone else null,
                                modifier = Modifier.animateBounds(
                                    lookaheadScope = this@LookaheadScope,
                                    boundsTransform = BoundsTransform { _, _ -> tween(MOVE_MS) }
                                ).height(rowHeight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatNoticeBubble(
    notice: ChatNotice,
    chatTarget: ToolbarAction.ChatTarget?,
    nextToExpire: Boolean,
    paused: Boolean,
    closeStep: Int?,
    open: (ChatNotice) -> Unit,
    dismiss: (ChatNotice) -> Unit,
    onGone: (() -> Unit)?,
    modifier: Modifier
) {
    val swipe = rememberSwipeToDismissBoxState()
    val dragging by remember(swipe) { derivedStateOf { swipe.dismissDirection != SwipeToDismissBoxValue.Settled } }
    val currentTarget by rememberUpdatedState(chatTarget)
    val shownAt = remember(paused) { SystemClock.uptimeMillis() }
    val entrance = remember { Animatable(0f) }
    val slide = remember { Animatable(0f) }
    val flight = remember { Animatable(1f) }
    var bubbleBounds by remember { mutableStateOf<Rect?>(null) }
    var source by remember { mutableStateOf<Rect?>(null) }
    var destination by remember { mutableStateOf<Rect?>(null) }
    val entering by remember { derivedStateOf { entrance.value < 1f } }
    val leaving by remember(flight) { derivedStateOf { flight.value < 1f } }

    // Stable message keys keep the other bubbles moving without replaying their entrance.
    LaunchedEffect(Unit) {
        snapshotFlow { bubbleBounds }.first { it != null && !it.isEmpty }
        source = currentTarget?.circle?.takeUnless { it.isEmpty }
        entrance.animateTo(1f, tween(if (source == null) 180 else ENTER_MS, easing = FastOutSlowInEasing))
        source = null
    }

    // Visible messages age together. Waiting messages start their timers only when shown.
    LaunchedEffect(notice, closeStep, nextToExpire, paused, dragging, swipe.currentValue) {
        when {
            closeStep != null -> {
                slide.animateTo(1f, tween(SLIDE_MS, closeStep * CLOSE_STEP_MS, FastOutLinearInEasing))
                onGone?.invoke()
            }
            swipe.currentValue != SwipeToDismissBoxValue.Settled -> dismiss(notice)
            paused || !nextToExpire || dragging -> {
                flight.snapTo(1f)
                destination = null
            }
            else -> {
                // A batch may expire together. Finish any pending movement before flying back.
                delay((shownAt + DISPLAY_MS - SystemClock.uptimeMillis()).coerceAtLeast(MOVE_MS.toLong()))
                // Resolve the current action after layout. Screens without a toolbar shrink in place.
                val target = currentTarget
                val circle = target?.circle?.takeUnless { it.isEmpty }
                destination = circle ?: bubbleBounds
                flight.animateTo(0f, tween(FLIGHT_MS, easing = FastOutSlowInEasing))
                if (circle != null && target === currentTarget) target.pulseController.pulse()
                dismiss(notice)
            }
        }
    }
    val interactive = !paused && closeStep == null && !entering && !leaving
    SwipeToDismissBox(
        state = swipe,
        gesturesEnabled = interactive,
        backgroundContent = {},
        modifier = modifier.fillMaxWidth()
            .zIndex(if (entering || leaving) 1f else 0f)
            .captureBoundsInWindow { if (destination == null) bubbleBounds = it }
            .anchoredTransform(destination ?: source, bubbleBounds) {
                if (destination == null) entrance.value else flight.value
            }
            .graphicsLayer {
                alpha = if (source == null) entrance.value else 1f
                translationY = if (source == null) (entrance.value - 1f) * 20.dp.toPx() else 0f
                translationX = slide.value * size.width
            }
            .padding(vertical = 7.dp)
    ) {
        Box(Modifier.padding(horizontal = 12.dp)) {
            ChatNoticeFace(notice.message, Modifier.clickable(enabled = interactive) { open(notice) })
        }
    }
}

@Composable
private fun ChatNoticeFace(message: ChatNoticeRow, action: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val title = remember(message.title) { NativeTextParser.parse(message.title).text }
    val text = remember(message.body) { NativeTextParser.parse(message.body).text.trim() }
    Column(
        Modifier.fillMaxWidth().fillMaxHeight().shadow(4.dp, shape).clip(shape)
            .border(1.dp, Color.LightGray, shape).background(Color.White).then(action).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatReadIcon(read = message.readAt > 0, size = 22.dp)
            Text(title, Modifier.weight(1f), fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                color = Color.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(remember(message.timestamp) { ChatDateFormatter.format(message.timestamp) }, fontSize = 12.sp,
                color = Color.DarkGray, maxLines = 1)
        }
        Text(text, fontSize = 15.sp, lineHeight = 20.sp, color = Color.DarkGray,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
