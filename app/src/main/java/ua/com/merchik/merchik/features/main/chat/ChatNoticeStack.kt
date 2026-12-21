package ua.com.merchik.merchik.features.main.chat

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import kotlinx.coroutines.delay
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatNoticeRow
import ua.com.merchik.merchik.features.main.Main.DeckCardBack
import ua.com.merchik.merchik.features.main.Main.MAX_DECK_BACKS
import ua.com.merchik.merchik.features.main.Main.deckOffset
import ua.com.merchik.merchik.features.main.componentsUI.CounterBadge
import ua.com.merchik.merchik.features.main.componentsUI.ImageButton

private const val DISPLAY_MS = 8_000L
private const val SLIDE_MS = 310
private const val CLOSE_STEP_MS = 140

@Composable
internal fun ChatCloseButton(onClick: () -> Unit) {
    val label = stringResource(R.string.close)
    ImageButton(
        modifier = Modifier.semantics { contentDescription = label },
        id = R.drawable.ic_letter_x, shape = CircleShape,
        colorImage = ColorFilter.tint(Color.Gray), sizeButton = 40.dp, sizeImage = 25.dp,
        onClick = onClick
    )
}

@Composable
internal fun ChatNoticeStack(
    notices: List<ChatNotice>,
    clearing: Boolean,
    open: (ChatNotice) -> Unit,
    dismiss: (ChatNotice, Boolean) -> Unit,
    dismissAll: () -> Unit,
    takeFeedback: (List<ChatNotice>) -> Boolean,
    onAllGone: () -> Unit
) {
    val view = LocalView.current
    val feedback = remember(view) { ChatNoticeFeedback(view) }
    DisposableEffect(feedback) { onDispose { feedback.release() } }

    BoxWithConstraints(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 6.dp)) {
        val rowHeight = 134f * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val limit = ((maxHeight.value - 68f) / rowHeight).toInt().coerceIn(1, 3)
        val visible = notices.take(limit)
        LaunchedEffect(visible, clearing) {
            if (!clearing && view.isShown && view.hasWindowFocus() && takeFeedback(visible)) {
                feedback.play()
            }
        }
        val oldest = visible.minWithOrNull(noticeOrder)
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.align(Alignment.End).padding(end = 12.dp)) { ChatCloseButton(dismissAll) }
            LazyColumn(
                userScrollEnabled = false,
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(visible, key = { _, notice -> notice.chatId }) { index, notice ->
                    ChatNoticeDeck(
                        notice = notice,
                        oldest = notice == oldest,
                        closeStep = if (clearing) visible.lastIndex - index else null,
                        open = open,
                        dismiss = dismiss,
                        onGone = if (index == 0) onAllGone else null,
                        modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = tween(220), fadeOutSpec = null)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatNoticeDeck(
    notice: ChatNotice,
    oldest: Boolean,
    closeStep: Int?,
    open: (ChatNotice) -> Unit,
    dismiss: (ChatNotice, Boolean) -> Unit,
    onGone: (() -> Unit)?,
    modifier: Modifier
) {
    val swipe = key(notice.top.id, notice.preview) { rememberSwipeToDismissBoxState() }
    val stationary = rememberSwipeToDismissBoxState()
    val dragging by remember(swipe) { derivedStateOf { swipe.dismissDirection != SwipeToDismissBoxValue.Settled } }
    val shownAt = remember(swipe) { SystemClock.uptimeMillis() }
    val entrance = remember { Animatable(0f) }
    val exit = remember(swipe) { Animatable(0f) }
    val leaving by remember(exit) { derivedStateOf { exit.value > 0f } }

    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(180)) }

    // All visible decks age together. Only the oldest can time out until its slide has finished.
    LaunchedEffect(notice, closeStep, oldest, dragging, swipe.currentValue) {
        when {
            closeStep != null -> {
                exit.animateTo(1f, tween(SLIDE_MS, closeStep * CLOSE_STEP_MS, FastOutLinearInEasing))
                onGone?.invoke()
            }
            swipe.currentValue != SwipeToDismissBoxValue.Settled -> dismiss(notice, true)
            !oldest || dragging -> exit.snapTo(0f)
            else -> {
                delay((shownAt + DISPLAY_MS - SystemClock.uptimeMillis()).coerceAtLeast(0L))
                exit.animateTo(1f, tween(SLIDE_MS, easing = FastOutLinearInEasing))
                dismiss(notice, false)
            }
        }
    }
    val backs = (notice.count - 1).coerceAtMost(MAX_DECK_BACKS)
    // Keep the deck footprint during a pop so the other decks don't jump or reflow.
    var reservedBacks by remember { mutableIntStateOf(backs) }
    val sidePadding = 12.dp
    var prepareBehind by remember(swipe) { mutableStateOf(false) }
    if (backs > 0) LaunchedEffect(swipe) {
        reservedBacks = maxOf(reservedBacks, backs)
        // Let the promoted face draw before binding another message and its badge.
        withFrameNanos { }
        prepareBehind = true
    }
    val interactive = closeStep == null && !leaving
    Box(modifier.fillMaxWidth().graphicsLayer {
        alpha = entrance.value
        translationY = (entrance.value - 1f) * 20.dp.toPx()
        translationX = exit.value * size.width
    }
        .padding(top = 8.dp, bottom = 6.dp + maxOf(reservedBacks, backs) * deckOffset)) {
        Box(Modifier.matchParentSize().padding(horizontal = sidePadding)) {
            for (index in backs downTo 1) DeckCardBack(Color.White, index)
        }
        // Key the actual face, not its role: the revealed card stays in composition after the swipe.
        val lastLayer = if (backs > 0 && (prepareBehind || dragging)) 1 else 0
        for (index in lastLayer downTo 0) {
            val message = notice.messages[index]
            key(message.id, notice.preview) {
                val front = index == 0
                SwipeToDismissBox(
                    state = if (front) swipe else stationary,
                    gesturesEnabled = front && interactive,
                    modifier = if (front) Modifier else Modifier.matchParentSize()
                        .graphicsLayer { alpha = if (dragging) 1f else 0f }
                        .clearAndSetSemantics { },
                    backgroundContent = {}
                ) {
                    // Swipe the full width, including the gutters. No edge is left at the spring's end.
                    Box(Modifier.padding(horizontal = sidePadding)) {
                        val action = if (front) Modifier.clickable(enabled = interactive) { open(notice) }
                            else Modifier
                        ChatNoticeFace(message, notice.count - index, action)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatNoticeFace(message: ChatNoticeRow, count: Int, action: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val title = remember(message.title) { NativeTextParser.parse(message.title).text }
    val text = remember(message.body) { NativeTextParser.parse(message.body).text.trim() }
    Column(
        Modifier.fillMaxWidth().shadow(4.dp, shape).clip(shape)
            .border(1.dp, Color.LightGray, shape).background(Color.White).then(action).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatReadIcon(read = message.readAt > 0, size = 22.dp)
            Text(title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = Color.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(remember(message.timestamp) { ChatDateFormatter.format(message.timestamp) }, fontSize = 12.sp,
                color = Color.DarkGray, maxLines = 1)
            CounterBadge(count, diameter = 24.dp, fontSize = 13.sp, maxCount = null)
        }
        Text(text, fontSize = 15.sp, lineHeight = 20.sp, color = Color.DarkGray,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
