package ua.com.merchik.merchik.features.main.Main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times

internal const val MAX_DECK_BACKS = 5
internal val deckOffset = 4.dp

@Composable
internal fun BoxScope.DeckCardBack(
    backgroundColor: Color,
    index: Int,
    offsetStep: Dp = deckOffset,
    alpha: Float = 1f
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.matchParentSize()
            .offset(x = index * 2.dp, y = index * offsetStep)
            .graphicsLayer { this.alpha = alpha }
            .padding(top = offsetStep)
            .shadow(3.dp, shape)
            .clip(shape)
            .border(1.dp, Color.LightGray, shape)
            .background(backgroundColor)
    )
}
