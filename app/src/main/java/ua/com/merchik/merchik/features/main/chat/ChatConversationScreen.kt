@file:JvmName("ChatConversationContent")

package ua.com.merchik.merchik.features.main.chat

import androidx.activity.ComponentActivity
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Utils.text.NativeTextActions
import ua.com.merchik.merchik.Utils.text.NativeTextLinks
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatMessageItem
import ua.com.merchik.merchik.data.synchronization.ChatReadPolicy
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dialogs.features.indicator.LineSpinFadeLoaderIndicator
import ua.com.merchik.merchik.features.main.Main.MainUI

fun setContentChatConversation(
    view: ComposeView,
    viewModel: ChatConversationViewModel,
    host: ComponentActivity,
    onBack: Runnable
) {
    view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    view.setContent {
        MerchikTheme {
            ChatConversationScreen(viewModel, host, onBack::run)
        }
    }
}

private fun visibleMessageIds(listState: LazyListState): List<Int> {
    val layout = listState.layoutInfo
    return layout.visibleItemsInfo.filter {
        ChatReadPolicy.isVisible(it.offset, it.size, layout.viewportStartOffset, layout.viewportEndOffset)
    }.mapNotNull { it.key as? Int }
}

@Composable
internal fun ChatConversationScreen(
    viewModel: ChatConversationViewModel,
    host: ComponentActivity,
    onBack: (() -> Unit)? = null
) {
    DisposableEffect(viewModel, host) {
        viewModel.context = host
        onDispose { if (viewModel.context === host) viewModel.context = null }
    }
    Column(Modifier.fillMaxSize().background(colorResource(R.color.main_form))) {
        ChatConversationHeader(viewModel, onBack)
        MainUI(Modifier.weight(1f), viewModel, host)
    }
}

@Composable
internal fun ChatConversationHeader(
    viewModel: ChatConversationViewModel,
    onBack: (() -> Unit)? = null
) {
    val fontOffset by viewModel.offsetSizeFonts.collectAsState()
    val state by viewModel.state.collectAsState()
    var expanded by rememberSaveable(viewModel.chatId) { mutableStateOf(false) }
    val maxTitleHeight = LocalConfiguration.current.screenHeightDp.dp * 0.35f
    Row(
        Modifier.fillMaxWidth().animateContentSize().padding(start = if (onBack == null) 12.dp else 0.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.chat_back), tint = Color.Black)
        }
        Text(
            text = state.title.ifBlank { stringResource(R.string.chat_toolbar_title) },
            modifier = Modifier.weight(1f).heightIn(max = maxTitleHeight)
                .then(if (expanded) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .clickable { expanded = !expanded }.padding(vertical = 10.dp),
            fontSize = (18 + fontOffset).sp, color = Color.Black,
            textDecoration = if (expanded) null else TextDecoration.Underline,
            maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(FlowPreview::class)
@Composable
internal fun ChatConversationItems(
    viewModel: ChatConversationViewModel,
    dataItems: List<DataItemUI>,
    listState: LazyListState
) {
    val state by viewModel.state.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val fontOffset by viewModel.offsetSizeFonts.collectAsState()
    val showId = uiState.settingsItems.firstOrNull { it.key == "id" }?.isEnabled != false
    val showTime = uiState.settingsItems.firstOrNull { it.key == "dt" }?.isEnabled != false
    val preview = viewModel.preview
    val chatId = viewModel.chatId
    var viewedIds by remember(viewModel, chatId, preview) { mutableStateOf(emptySet<Int>()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(viewModel, chatId, listState, lifecycleOwner, windowInfo, preview) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!preview) ChatNotifications.conversationVisible(chatId, true)
            try {
                snapshotFlow {
                    if (windowInfo.isWindowFocused && !state.loading && !state.loadError) visibleMessageIds(listState)
                    else emptyList()
                }
                    .distinctUntilChanged()
                    .debounce(500)
                    .collect { ids ->
                        // Preview keeps its own read history. Real reads are confirmed by Room.
                        if (preview) viewedIds = viewedIds + ids
                        else {
                            viewedIds = ids.toSet()
                            viewModel.markVisibleRead(ids)
                        }
                    }
            } finally {
                if (!preview) ChatNotifications.conversationVisible(chatId, false)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (state.loadError || state.readError) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(if (state.loadError) R.string.chat_load_error else R.string.chat_read_error),
                    color = colorResource(R.color.red_error))
                TextButton(onClick = {
                    if (state.loadError) viewModel.updateContent() else viewModel.markVisibleRead(visibleMessageIds(listState))
                }) { Text(stringResource(R.string.chats_retry)) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(vertical = 2.dp)) {
                items(dataItems, key = { it.stableId.toInt() }) { item ->
                    val message = item.rawObj.first() as ChatMessageItem
                    val viewed = message.id in viewedIds
                    val read = if (preview) viewed else message.readAt > 0
                    ChatMessage(message, read, viewed && !state.readError, fontOffset, showId, showTime)
                }
            }
            if (state.loading) {
                LineSpinFadeLoaderIndicator(color = Color.Gray,
                    modifier = Modifier.align(Alignment.Center).size(36.dp),
                    radius = 12f, elementHeight = 5f, penThickness = 3f)
            } else if (!state.loadError && dataItems.isEmpty()) {
                Text(stringResource(R.string.chat_messages_empty),
                    modifier = Modifier.align(Alignment.Center).padding(16.dp), color = Color.DarkGray)
            }
        }
    }
}

@Composable
private fun ChatMessage(
    message: ChatMessageItem,
    read: Boolean,
    reading: Boolean,
    fontOffset: Float,
    showId: Boolean,
    showTime: Boolean
) {
    val context = LocalContext.current
    val text = remember(message.text, context) {
        NativeTextLinks.toAnnotatedString(message.content) {
            NativeTextActions.perform(context, it)
        }
    }
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.padding(horizontal = 8.dp, vertical = 6.dp).fillMaxWidth()
            .shadow(4.dp, shape).clip(shape).border(1.dp, Color.LightGray, shape)
            .background(Color.White).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SelectionContainer {
            Text(text, fontSize = (16 + fontOffset).sp,
                color = if (read) Color.DarkGray else Color.Black,
                fontWeight = if (read) FontWeight.Normal else FontWeight.Medium)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ChatMessageReadIcon(read = read, reading = reading, size = 18.dp)
            if (showId) {
                Text(stringResource(R.string.chat_message_id, message.id), Modifier.weight(1f),
                    fontSize = (12 + fontOffset).sp, color = Color.DarkGray)
            } else Spacer(Modifier.weight(1f))
            if (showTime) {
                Text(message.timeLabel, fontSize = (12 + fontOffset).sp, color = Color.Gray)
            }
        }
    }
}
