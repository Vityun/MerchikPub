package ua.com.merchik.merchik.features.main.Main

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.features.main.componentsUI.SearchFieldHeight
import ua.com.merchik.merchik.features.main.componentsUI.SearchFieldSpacing
import ua.com.merchik.merchik.features.main.componentsUI.searchFieldFrame

internal enum class SearchToolbarMode { ACTIONS, SEARCH_ONLY, SEARCH_WITH_ADD }

internal fun searchToolbarMode(focused: Boolean, query: String, emptyProductSearch: Boolean): SearchToolbarMode =
    when {
        !focused -> SearchToolbarMode.ACTIONS
        emptyProductSearch && query.isNotBlank() -> SearchToolbarMode.SEARCH_WITH_ADD
        else -> SearchToolbarMode.SEARCH_ONLY
    }

@Composable
private fun SearchToolbarButtonGroup(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
internal fun SearchToolbarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier.padding(start = SearchFieldSpacing)
            .then(modifier)
            .width(SearchFieldHeight)
            .searchFieldFrame()
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
internal fun SearchToolbarIconButton(
    @DrawableRes id: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier
) {
    SearchToolbarButton(onClick = onClick, modifier = modifier) {
        Image(
            painter = painterResource(id),
            contentDescription = null,
            modifier = iconModifier.size(24.dp),
            contentScale = ContentScale.Inside,
            colorFilter = ColorFilter.tint(colorResource(R.color.black))
        )
    }
}

@Composable
internal fun SearchToolbarActions(
    mode: SearchToolbarMode,
    isProductList: Boolean,
    hasAddButton: Boolean,
    onAdd: () -> Unit,
    beforeAdd: @Composable () -> Unit,
    afterAdd: @Composable () -> Unit
) {
    val showActions = mode == SearchToolbarMode.ACTIONS
    val addIconModifier = if (hasAddButton && mode == SearchToolbarMode.SEARCH_WITH_ADD) {
        val controller = rememberPulseController()
        LaunchedEffect(controller) { repeatSearchAddPulse(controller::pulse) }
        Modifier.pulseOn(controller, pulseCount = 3)
    } else Modifier

    val addButton: @Composable () -> Unit = {
        SearchToolbarIconButton(
            id = R.drawable.ic_plus,
            iconModifier = addIconModifier,
            onClick = { if (!isProductList || mode != SearchToolbarMode.SEARCH_ONLY) onAdd() }
        )
    }
    if (isProductList) {
        SearchToolbarButtonGroup(showActions, beforeAdd)
        if (hasAddButton) SearchToolbarButtonGroup(mode != SearchToolbarMode.SEARCH_ONLY, addButton)
        SearchToolbarButtonGroup(showActions, afterAdd)
    } else {
        SearchToolbarButtonGroup(showActions) {
            beforeAdd()
            if (hasAddButton) addButton()
            afterAdd()
        }
    }
}

internal suspend fun repeatSearchAddPulse(pulse: () -> Unit) {
    while (currentCoroutineContext().isActive) {
        pulse()
        delay(2_000)
    }
}
