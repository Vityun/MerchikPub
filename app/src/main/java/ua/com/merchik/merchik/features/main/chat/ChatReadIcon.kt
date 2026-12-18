package ua.com.merchik.merchik.features.main.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import ua.com.merchik.merchik.R

@Composable
internal fun ChatReadIcon(
    read: Boolean,
    size: Dp,
    description: String = stringResource(if (read) R.string.chat_message_read else R.string.chat_message_unread)
) {
    Image(
        painter = painterResource(if (read) R.drawable.ic_chat_read else R.drawable.ic_chat_unread),
        contentDescription = description,
        modifier = Modifier.size(size)
    )
}

@Composable
internal fun ChatMessageReadIcon(read: Boolean, reading: Boolean, size: Dp) {
    // The list is keyed by message ID. A row entering the screen already read must not replay.
    var settled by remember { mutableStateOf(read) }
    if (settled || (!reading && !read)) {
        ChatReadIcon(read, size)
        return
    }

    val confirmed by rememberUpdatedState(read)
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        elapsed.animateTo(ChatReadMotion.DOTS_MS.toFloat(), tween(ChatReadMotion.DOTS_MS, easing = LinearEasing))
        if (confirmed) {
            elapsed.animateTo(ChatReadMotion.END_MS.toFloat(),
                tween(ChatReadMotion.END_MS - ChatReadMotion.DOTS_MS, easing = LinearEasing))
        }
        settled = true
    }

    val blue = colorResource(R.color.blue)
    val gray = colorResource(R.color.hintColorDefault)
    val outline = remember {
        // Same 24 x 24 outline as ic_chat_unread and ic_chat_read, without the inner strokes.
        PathParser().parsePathString(
            "M7,3.5H17C19.76,3.5 22,5.74 22,8.5V13C22,15.76 19.76,18 17,18H9L3.5,21.5L4,17" +
                "C2.78,16.09 2,14.63 2,13V8.5C2,5.74 4.24,3.5 7,3.5Z"
        ).toPath()
    }
    val stroke = remember { Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val description = stringResource(if (read) R.string.chat_message_read else R.string.chat_message_unread)
    Canvas(Modifier.size(size), contentDescription = description) {
        val ms = elapsed.value.toInt()
        val color = lerp(blue, gray, ChatReadMotion.grayFraction(ms))
        scale(this.size.minDimension / 24f, pivot = Offset.Zero) {
            scale(ChatReadMotion.scale(ms), pivot = Offset(12f, 12f)) {
                drawPath(outline, color, style = stroke)
                if (ms < ChatReadMotion.DOTS_MS) {
                    repeat(3) { index ->
                        val alpha = ChatReadMotion.dotAlpha(ms, index)
                        drawCircle(color, 1.3f, Offset(7.5f + 4.5f * index, 10.75f), alpha)
                    }
                } else {
                    val progress = ChatReadMotion.checkFraction(ms)
                    val start = Offset(8f, 10.75f)
                    val elbow = Offset(10.75f, 13.5f)
                    val end = Offset(16f, 8.25f)
                    drawLine(color, start, start + (elbow - start) * (progress * 3f).coerceAtMost(1f),
                        2f, StrokeCap.Round)
                    if (progress > 1f / 3f) {
                        drawLine(color, elbow, elbow + (end - elbow) * ((progress * 3f - 1f) / 2f),
                            2f, StrokeCap.Round)
                    }
                }
            }
        }
    }
}
