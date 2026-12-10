package ua.com.merchik.merchik.dataLayer.common

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberImeVisible(): State<Boolean> {
    // Do not replace the host View's inset listeners: Compose uses them for safeDrawing.
    return rememberUpdatedState(WindowInsets.isImeVisible)
}

internal suspend fun Flow<Boolean>.awaitImeDismissal() {
    // A newly focused field can receive several hidden frames before the keyboard opens.
    dropWhile { !it }.first { !it }
}
