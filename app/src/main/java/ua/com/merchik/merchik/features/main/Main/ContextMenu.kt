package ua.com.merchik.merchik.features.main.Main


import MessageDialogData
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dataLayer.MainEvent
import ua.com.merchik.merchik.dataLayer.model.ContextMenuActionEvent
import ua.com.merchik.merchik.dataLayer.model.ContextMenuEntry
import ua.com.merchik.merchik.dataLayer.model.ContextMenuHeaderUi
import ua.com.merchik.merchik.dataLayer.model.ContextMenuPayload
import ua.com.merchik.merchik.dataLayer.model.ContextMenuUiState
import ua.com.merchik.merchik.dataLayer.model.MenuLeading
import ua.com.merchik.merchik.dataLayer.model.SubmenuPresentation
import ua.com.merchik.merchik.dataLayer.model.visibleMenuEntries
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog
import ua.com.merchik.merchik.features.main.componentsUI.ImageButton
import ua.com.merchik.merchik.features.main.componentsUI.TovarPhotoDialog
import ua.com.merchik.merchik.features.main.componentsUI.YouTubePlayerDialog


@Composable
fun rememberContextMenuHost(
    viewModel: MainViewModel,
    onOpenSortingDialog: () -> Unit = {},
    onOpenAdditionalWorkDialog: () -> Unit = {}
) {
    var menuState by remember { mutableStateOf<ContextMenuUiState?>(null) }
    var showMessageDialog by remember { mutableStateOf<MessageDialogData?>(null) }

    val photoDialogState by viewModel.tovarPhotoDialogState.collectAsStateWithLifecycle()
    val youtubeDialogState by viewModel.youtubeDialogState.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is MainEvent.ShowContextMenu -> {
                        menuState = event.state
                    }

                    MainEvent.HideContextMenu -> {
                        menuState = null
                    }

                    is MainEvent.ShowMessageDialog -> {
                        showMessageDialog = event.data
                    }

                    is MainEvent.ShowLoading -> {
                        showMessageDialog = MessageDialogData(
                            subTitle = event.title,
                            status = DialogStatus.LOADING,
                            message = " ",
                            showButton = false,
                            isCancelable = false
                        )
                    }

                    MainEvent.LoadingCompleted,
                    MainEvent.LoadingCanceled,
                    MainEvent.HideMessageDialog -> {
                        showMessageDialog = null
                    }

                    MainEvent.OpenSortingDialog -> {
                        onOpenSortingDialog()
                    }

                    MainEvent.OpenAdditionalWorkDialog -> {
                        onOpenAdditionalWorkDialog()
                    }

                    else -> Unit
                }
            }
        }
    }

    menuState?.let { state ->
        UniversalContextMenuDialog(
            visible = true,
            state = state,
            onDismiss = {
                menuState = null
                viewModel.onContextMenuDismissed()
            },
            onActionClick = { actionEvent, closeMenu ->
                focusManager.clearFocus(force = true)
                viewModel.dispatchContextMenuAction(actionEvent, context)

                if (closeMenu) {
                    menuState = null
                }
            }
        )
    }

    showMessageDialog?.let { d ->
        MessageDialog(
            title = d.title,
            subTitle = d.subTitle,
            message = d.message,
            status = d.status,
            onDismiss = {
                showMessageDialog = null
                viewModel.cancelPending()
            },
            okButtonName = d.positivText ?: "Ok",
            cancelButtonName = d.cancelText ?: "",
            onConfirmAction = if (d.showButton) {
                {
                    d.onButtonOkClicked?.invoke()
                    showMessageDialog = null
                    viewModel.performPending()
                }
            } else null,
            onCancelAction = if (!d.cancelText.isNullOrBlank()) {
                {
                    d.onButtonCancelClicked?.invoke()
                    showMessageDialog = null
                    viewModel.cancelPending()
                }
            } else null,
            onTextLinkClick = {
                d.onTextLinkClick?.invoke(it)
            }
        )
    }

    photoDialogState?.let { state ->
        TovarPhotoDialog(
            state = state,
            onDismiss = {
                viewModel.hideTovarPhotoDialog()
            }
        )
    }

    youtubeDialogState?.let { state ->
        YouTubePlayerDialog(
            state = state,
            onDismiss = {
                viewModel.hideYouTubeDialog()
            }
        )
    }

}

@Composable
private fun ContextMenuContainer(
    visible: Boolean,
    onDismiss: () -> Unit,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!visible) return

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(min = 220.dp, max = 420.dp)
//                .animateContentSize(
//                    animationSpec = spring(
//                        dampingRatio = Spring.DampingRatioMediumBouncy,
//                        stiffness = Spring.StiffnessLow
//                    )
//                )
                .background(Color.White, RoundedCornerShape(8.dp))
        ) {
            if (header != null) {
                header()
                HorizontalDivider(
                    color = colorResource(R.color.background_item_filter),
                    thickness = 1.dp
                )
            }

            content()
        }
    }
}

@Composable
private fun ContextMenuHeaderView(header: ContextMenuHeaderUi) {
    Column(
        modifier = Modifier
            .background(
                color = colorResource(R.color.background_item_filter),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
            )
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        header.title?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                fontWeight = FontWeight.SemiBold,
                color = Color.DarkGray,
                style = MaterialTheme.typography.bodyLarge
            )
        }

        if (!header.title.isNullOrBlank() && header.rows.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
        }

        header.rows.forEachIndexed { index, row ->
            Row {
                if (row.label.isNotEmpty())
                    Text(
                        text = "${row.label}: ",
                        fontWeight = FontWeight.SemiBold,
                        color = Color.DarkGray,
                        style = MaterialTheme.typography.bodyLarge
                    )

                Text(
                    text = row.value,
                    fontWeight = if (row.valueHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                    color = Color.Black,
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            if (index < header.rows.lastIndex) {
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@Composable
internal fun MenuRowDivider(
    nestingLevel: Int = 0,
    color: Color = colorResource(R.color.transparent)
) {
    HorizontalDivider(
        modifier = Modifier.padding(start = (44 + nestingLevel * 16).dp),
        color = color,
        thickness = 1.dp
    )
}

@Composable
internal fun MenuSectionDivider() {
    HorizontalDivider(
        color = Color(0xFFBDBDBD),
        thickness = 1.dp
    )
}

@Composable
private fun MenuLeadingView(
    leading: MenuLeading,
    tint: Color
) {
    when (leading) {
        MenuLeading.None -> {
            Spacer(Modifier.size(16.dp))
        }

        is MenuLeading.DrawableIcon -> {
            Icon(
                painter = painterResource(id = leading.resId),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = tint
            )
        }

        is MenuLeading.VectorIcon -> {
            Icon(
                imageVector = leading.icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = tint
            )
        }

        is MenuLeading.Text -> {
            Text(
                text = leading.value,
                color = tint,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        is MenuLeading.Checkbox -> {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .border(1.dp, tint, RoundedCornerShape(2.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (leading.checked) {
                    Text(
                        text = "✓",
                        color = tint,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        is MenuLeading.BadgeText -> {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(tint.copy(alpha = 0.01f))
                    .border(
                        width = 1.dp,
                        color = tint.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(4.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = leading.value,
                    color = tint,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
internal fun SubmenuArrow(
    expanded: Boolean,
    enabled: Boolean
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "submenu_arrow_rotation"
    )

    val tint = if (enabled) {
        Color.Black.copy(alpha = 0.75f)
    } else {
        Color.Black.copy(alpha = 0.35f)
    }

    Icon(
        imageVector = Icons.Filled.KeyboardArrowRight,
        contentDescription = null,
        modifier = Modifier
            .size(18.dp)
            .rotate(rotation),
        tint = tint
    )
}


@Composable
internal fun ContextMenuRow(
    title: String,
    leading: MenuLeading,
    enabled: Boolean,
    nestingLevel: Int = 0,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    textColor: Color = Color.Black.copy(alpha = if (enabled) 0.95f else 0.45f),
    leadingContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (enabled && onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            )
            .padding(
                start = 12.dp + (nestingLevel * 16).dp,
                end = 12.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (leadingContent != null) leadingContent() else MenuLeadingView(leading, textColor)
        }

        Spacer(Modifier.width(12.dp))

        Text(
            text = title,
            style = textStyle,
            color = textColor,
            modifier = Modifier.weight(1f)
        )

        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Immutable
private data class ContextMenuPage(
    val id: String,
    val header: ContextMenuHeaderUi?,
    val entries: List<ContextMenuEntry>
)

@Composable
private fun ContextMenuEntriesContent(
    entries: List<ContextMenuEntry>,
    payload: ContextMenuPayload,
    currentHeader: ContextMenuHeaderUi?,
    nestingLevel: Int = 0,
    onActionClick: (ContextMenuActionEvent, closeMenu: Boolean) -> Unit,
    onOpenOverlay: (ContextMenuUiState, Rect?) -> Unit,
    onPushPage: (ContextMenuPage) -> Unit
) {
    val expandedMap = remember(entries) { mutableStateMapOf<String, Boolean>() }

    val visibleEntries = remember(entries) { entries.visibleMenuEntries() }
    visibleEntries
        .forEachIndexed { index, entry ->
            when (entry) {
                is ContextMenuEntry.Divider -> {
                    MenuSectionDivider()
                }

                is ContextMenuEntry.Action -> {
                    ContextMenuRow(
                        title = entry.title,
                        leading = entry.leading,
                        enabled = entry.enabled,
                        nestingLevel = nestingLevel,
                        onClick = {
                            onActionClick(
                                ContextMenuActionEvent(
                                    actionId = entry.actionId,
                                    payload = payload
                                ),
                                entry.closeMenuOnClick
                            )
                        }
                    )
                }

                is ContextMenuEntry.Submenu -> {
                    val expanded = expandedMap[entry.id] ?: entry.expandedByDefault
                    var rowBounds by remember(entry.id) { mutableStateOf<Rect?>(null) }

                    ContextMenuRow(
                        title = entry.title,
                        leading = entry.leading,
                        enabled = entry.enabled,
                        nestingLevel = nestingLevel,
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            rowBounds = coordinates.boundsInParent()
                        },
                        trailing = {
                            SubmenuArrow(
                                expanded = entry.presentation == SubmenuPresentation.INLINE_EXPAND && expanded,
                                enabled = entry.enabled
                            )
                        },
                        onClick = {
                            when (entry.presentation) {
                                SubmenuPresentation.INLINE_EXPAND -> {
                                    expandedMap[entry.id] = !expanded
                                }

                                SubmenuPresentation.OVERLAY -> {
                                    onOpenOverlay(
                                        ContextMenuUiState(
                                            payload = payload,
                                            header = entry.headerOverride ?: currentHeader,
                                            entries = entry.items
                                        ),
                                        rowBounds
                                    )
                                }

                                SubmenuPresentation.REPLACE -> {
                                    onPushPage(
                                        ContextMenuPage(
                                            id = entry.id,
                                            header = entry.headerOverride ?: currentHeader,
                                            entries = entry.items
                                        )
                                    )
                                }
                            }
                        }
                    )

                    InlineSubmenu(
                        expanded = entry.presentation == SubmenuPresentation.INLINE_EXPAND && expanded
                    ) {
                        MenuRowDivider(nestingLevel = nestingLevel + 1)
                        ContextMenuEntriesContent(
                            entries = entry.items,
                            payload = payload,
                            currentHeader = entry.headerOverride ?: currentHeader,
                            nestingLevel = nestingLevel + 1,
                            onActionClick = onActionClick,
                            onOpenOverlay = onOpenOverlay,
                            onPushPage = onPushPage
                        )
                    }
                }
            }

            val shouldDrawDivider =
                index < visibleEntries.lastIndex &&
                        entry !is ContextMenuEntry.Divider &&
                        visibleEntries[index + 1] !is ContextMenuEntry.Divider

            if (shouldDrawDivider) {
                MenuRowDivider(nestingLevel = nestingLevel)
            }
        }
}

@Composable
internal fun InlineSubmenu(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(tween(140)) + expandVertically(tween(180), expandFrom = Alignment.Top),
        exit = fadeOut(tween(90)) + shrinkVertically(tween(140), shrinkTowards = Alignment.Top)
    ) {
        Column(modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun UniversalContextMenuDialog(
    visible: Boolean,
    state: ContextMenuUiState,
    onDismiss: () -> Unit,
    onActionClick: (ContextMenuActionEvent, closeMenu: Boolean) -> Unit
) {
    if (!visible) return

    var overlayState by remember(state) { mutableStateOf<ContextMenuUiState?>(null) }
    var overlayOrigin by remember(state) { mutableStateOf(TransformOrigin.Center) }
    var baseCardBounds by remember(state) { mutableStateOf<Rect?>(null) }

    val density = LocalDensity.current
    val overlayWidth = baseCardBounds?.width?.let { px ->
        with(density) { (px * 0.98f).toDp() }
    }

    var pageStack by remember(state) {
        mutableStateOf(
            listOf(
                ContextMenuPage(
                    id = "root",
                    header = state.header,
                    entries = state.entries
                )
            )
        )
    }

    val currentPage = pageStack.last()

    Dialog(
        onDismissRequest = {
            if (overlayState != null) {
                overlayState = null
            } else if (pageStack.size > 1) {
                pageStack = pageStack.dropLast(1)
            } else {
                onDismiss()
            }
        }
    ) {
        ContextMenuFrame(
            onClose = onDismiss,
            onHelp = state.helpActionId?.takeIf { it.isNotBlank() }?.let { actionId ->
                { onActionClick(ContextMenuActionEvent(actionId, state.payload), false) }
            }
        ) {
            ContextMenuCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .onGloballyPositioned { coordinates ->
                        baseCardBounds = coordinates.boundsInParent()
                    },
                dimmed = overlayState != null,
                header = currentPage.header
            ) {
                if (pageStack.size > 1) {
                    ContextMenuRow(
                        title = "Назад",
                        leading = MenuLeading.None,
                        enabled = true,
                        onClick = {
                            pageStack = pageStack.dropLast(1)
                        }
                    )

                    HorizontalDivider(
                        color = colorResource(R.color.background_item_filter),
                        thickness = 1.dp
                    )
                }

                ContextMenuEntriesContent(
                    entries = currentPage.entries,
                    payload = state.payload,
                    currentHeader = currentPage.header,
                    onActionClick = onActionClick,
                    onOpenOverlay = { overlay, clickedRowBounds ->
                        overlayState = overlay

                        val card = baseCardBounds
                        overlayOrigin =
                            if (card != null && clickedRowBounds != null && card.width > 0f && card.height > 0f) {
                                val fx = ((clickedRowBounds.center.x - card.left) / card.width)
                                    .coerceIn(0.15f, 0.85f)
                                val fy = ((clickedRowBounds.center.y - card.top) / card.height)
                                    .coerceIn(0.10f, 0.90f)
                                TransformOrigin(fx, fy)
                            } else {
                                TransformOrigin.Center
                            }
                    },
                    onPushPage = { nextPage -> pageStack = pageStack + nextPage }
                )
            }

            if (overlayState != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { }
                )
            }

            AnimatedVisibility(
                visible = overlayState != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .zIndex(1f),
                enter = fadeIn(
                    animationSpec = tween(
                        durationMillis = 220,
                        delayMillis = 40
                    )
                ) + scaleIn(
                    initialScale = 0.15f,
                    transformOrigin = overlayOrigin,
                    animationSpec = tween(
                        durationMillis = 766,
                        easing = FastOutSlowInEasing
                    )
                ),
                exit = fadeOut(
                    animationSpec = tween(durationMillis = 120)
                ) + scaleOut(
                    targetScale = 0.92f,
                    transformOrigin = overlayOrigin,
                    animationSpec = tween(
                        durationMillis = 180,
                        easing = FastOutSlowInEasing
                    )
                )
            ) {
                overlayState?.let { overlay ->
                    ContextMenuCard(
                        modifier = Modifier
                            .then(
                                if (overlayWidth != null) {
                                    Modifier.requiredWidth(overlayWidth)
                                } else {
                                    Modifier.fillMaxWidth(0.82f)
                                }
                            )
                            .align(Alignment.Center),
                        header = null
                    ) {
                        ContextMenuEntriesContent(
                            entries = overlay.entries,
                            payload = overlay.payload,
                            currentHeader = null,
                            onActionClick = onActionClick,
                            onOpenOverlay = { nextOverlay, _ ->
                                overlayState = nextOverlay
                            },
                            onPushPage = { _ -> }
                        )
                    }
                }
            }
        }
    }
}


@Composable
internal fun ContextMenuFrame(
    onClose: () -> Unit,
    onHelp: (() -> Unit)?,
    content: @Composable BoxScope.() -> Unit
) {
    Column(Modifier.widthIn(min = 220.dp, max = 420.dp)) {
        Row(
            modifier = Modifier.align(Alignment.End).padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onHelp != null) {
                val help = stringResource(R.string.menu_login_help)
                ImageButton(
                    modifier = Modifier.semantics { contentDescription = help },
                    id = R.drawable.ic_question_1, shape = CircleShape,
                    colorImage = ColorFilter.tint(Color.Gray), sizeButton = 40.dp, sizeImage = 22.dp,
                    onClick = onHelp
                )
            }
            ContextMenuCloseButton(onClose)
        }
        Box(content = content)
    }
}

@Composable
internal fun ContextMenuCloseButton(onClose: () -> Unit) {
    val close = stringResource(R.string.close)
    ImageButton(
        modifier = Modifier.semantics { contentDescription = close },
        id = R.drawable.ic_letter_x, shape = CircleShape,
        colorImage = ColorFilter.tint(Color.Gray), sizeButton = 40.dp, sizeImage = 25.dp,
        onClick = onClose
    )
}

@Composable
internal fun ContextMenuCard(
    modifier: Modifier = Modifier,
    header: ContextMenuHeaderUi? = null,
    dimmed: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(modifier = modifier.clip(RoundedCornerShape(8.dp))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = if (dimmed) 0.75f else 1f
                    scaleX = 1f
                    scaleY = 1f
                }
                .background(Color.White)
                .verticalScroll(rememberScrollState())
        ) {
            if (header != null && header.hasContent) {
                ContextMenuHeaderView(header)
                HorizontalDivider(
                    color = colorResource(R.color.background_item_filter),
                    thickness = 1.dp
                )
            }

            content()
        }

        if (dimmed) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.06f))
            )
        }
    }
}
