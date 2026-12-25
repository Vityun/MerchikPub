package ua.com.merchik.merchik.Activities.ToolbarActivity

import android.content.Context
import android.view.MenuItem
import android.view.View
import android.widget.FrameLayout
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dialogs.features.indicator.LineSpinFadeLoaderIndicator
import ua.com.merchik.merchik.features.main.Main.PulseController
import ua.com.merchik.merchik.features.main.Main.captureBoundsInWindow
import ua.com.merchik.merchik.features.main.Main.pulseOn
import ua.com.merchik.merchik.features.main.chat.ChatNotifications
import ua.com.merchik.merchik.features.main.componentsUI.CounterBadge
import kotlin.math.roundToInt

/** State belongs to the activity; AppCompat can recreate the action views on every resume. */
class ToolbarAction(@DrawableRes private val icon: Int) {
    internal companion object {
        val SLOT_SIZE = 48.dp
    }

    var signalColor by mutableIntStateOf(0)
    var count by mutableIntStateOf(0)
    var loading by mutableStateOf(false)
    var compact by mutableStateOf(false)

    @JvmOverloads
    fun bind(
        context: Context,
        item: MenuItem,
        click: View.OnClickListener,
        longClick: View.OnClickListener? = null
    ) {
        val anchor = ActionSlot(context)
        val title = item.title.toString()
        if (longClick == null) anchor.tooltipText = title
        anchor.button.setContent {
            MaterialTheme {
                val chat = if (icon == R.drawable.ic_chat_unread) remember { ChatTarget() } else null
                if (chat != null) DisposableEffect(anchor) {
                    anchor.chatTarget = chat
                    onDispose { anchor.chatTarget = null }
                }
                ActionButton(title, { click.onClick(anchor) }, longClick?.let { { it.onClick(anchor) } }, chat)
            }
        }
        item.actionView = anchor
    }

    internal class ChatTarget {
        var circle by mutableStateOf<Rect?>(null)
        var badge by mutableStateOf<Rect?>(null)
        val pulseController = PulseController()
        var arrivalScale by mutableFloatStateOf(1f)
            private set

        suspend fun pulseBeforeArrival() {
            try {
                animate(1f, 1.25f, animationSpec = tween(150)) { scale, _ -> arrivalScale = scale }
                animate(1.25f, 1f, animationSpec = tween(190)) { scale, _ -> arrivalScale = scale }
            } finally {
                arrivalScale = 1f
            }
        }
    }

    // AppCompat measures menu items before attaching them to a window. A ComposeView
    // needs the window's lifecycle owner even for its first measurement.
    internal class ActionSlot(context: Context) : FrameLayout(context) {
        val button = ComposeView(context).apply { id = View.generateViewId() }
        var chatTarget by mutableStateOf<ChatTarget?>(null)

        init {
            minimumWidth = (42 * resources.displayMetrics.density).roundToInt()
            minimumHeight = (48 * resources.displayMetrics.density).roundToInt()
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            addView(button)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            removeView(button)
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    internal fun ActionButton(
        title: String,
        click: () -> Unit,
        longClick: (() -> Unit)? = null,
        chat: ChatTarget? = null
    ) {
        // The whole slot, including the badge, is one button. Keep the ripple inside the circle.
        val interactions = remember { MutableInteractionSource() }
        Box(
            Modifier.size(if (compact) 42.dp else SLOT_SIZE, SLOT_SIZE)
                .semantics { contentDescription = title }
                .combinedClickable(
                    interactionSource = interactions, indication = null,
                    role = Role.Button, onClick = click, onLongClick = longClick
                ),
            contentAlignment = Alignment.Center
        ) {
            val circle = if (chat == null) Modifier else Modifier.captureBoundsInWindow { chat.circle = it }
            Box(
                circle.size(40.dp).clip(CircleShape).background(Color.White)
                    .indication(interactions, LocalIndication.current),
                contentAlignment = Alignment.Center
            ) {
                if (loading && icon == R.drawable.ic_refresh) {
                    with(LocalDensity.current) {
                        LineSpinFadeLoaderIndicator(
                            modifier = Modifier.size(28.dp),
                            color = colorResource(R.color.green_default_petrov),
                            penThickness = 2.3.dp.toPx(),
                            radius = 7.dp.toPx(),
                            elementHeight = 5.dp.toPx()
                        )
                    }
                } else {
                    val pulse = when {
                        chat != null -> Modifier.pulseOn(chat.pulseController, pulseCount = 1)
                            .graphicsLayer {
                                scaleX = chat.arrivalScale
                                scaleY = scaleX
                            }
                        loading && icon == R.drawable.ic_3 -> locationPulse()
                        else -> Modifier
                    }
                    Icon(
                        painterResource(icon), contentDescription = null,
                        modifier = pulse.size(if (icon == R.drawable.ic_refresh) 28.dp else 23.dp),
                        tint = colorResource(R.color.option_title_text)
                    )
                }
            }
            if (signalColor != 0) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(2.dp).size(14.dp)
                        .background(Color.White, CircleShape).padding(2.dp)
                        .border(1.dp, Color.Black.copy(alpha = 0.12f), CircleShape)
                        .background(colorResource(signalColor), CircleShape)
                )
            }
            val badgeCount = if (chat != null) ChatNotifications.previewChatCount ?: count else count
            if (badgeCount > 0) {
                val badge = Modifier.align(Alignment.TopEnd)
                if (chat != null) {
                    DisposableEffect(chat) { onDispose { chat.badge = null } }
                    CounterBadge(badgeCount, badge.captureBoundsInWindow { chat.badge = it }, maxCount = 99)
                } else {
                    CounterBadge(badgeCount.coerceAtMost(99), badge, maxCount = null)
                }
            }
        }
    }

    @Composable
    private fun locationPulse(): Modifier {
        val transition = rememberInfiniteTransition(label = "Location search")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
            label = "Pin pulse"
        )
        return Modifier.graphicsLayer {
            scaleX = 1f + progress * 0.15f
            scaleY = scaleX
            alpha = 1f - progress * 0.4f
        }
    }
}
