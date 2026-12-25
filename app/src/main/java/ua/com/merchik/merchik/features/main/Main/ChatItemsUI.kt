package ua.com.merchik.merchik.features.main.Main

import android.view.View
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.Utils.text.NativeTextParser
import ua.com.merchik.merchik.data.Database.Room.Chat.ChatListItem
import ua.com.merchik.merchik.dataLayer.LaunchOrigin
import ua.com.merchik.merchik.dataLayer.ModeUI
import ua.com.merchik.merchik.dataLayer.model.DataItemUI
import ua.com.merchik.merchik.dataLayer.model.SettingsItemUI
import ua.com.merchik.merchik.dialogs.features.indicator.LineSpinFadeLoaderIndicator
import ua.com.merchik.merchik.features.main.DBViewModels.ChatSDBViewModel
import ua.com.merchik.merchik.features.main.chat.ChatDateFormatter
import ua.com.merchik.merchik.features.main.chat.ChatReadIcon
import ua.com.merchik.merchik.features.main.chat.groupChats
import ua.com.merchik.merchik.features.main.componentsUI.CounterBadge
import ua.com.merchik.merchik.features.main.componentsUI.RoundCheckbox
import ua.com.merchik.merchik.features.main.componentsUI.SectionToolbarTitle
import java.time.LocalDate

@Composable
fun ChatItemsUI(
    viewModel: ChatSDBViewModel,
    dataItems: List<DataItemUI>,
    listState: LazyListState
) {
    val uiState by viewModel.uiState.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    val fontOffset by viewModel.offsetSizeFonts.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val today by produceState(LocalDate.now(), lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDate.now()
                delay(60_000)
            }
        }
    }
    val showSelection = viewModel.modeUI in listOf(ModeUI.FILTER_SELECT, ModeUI.MULTI_SELECT, ModeUI.ONE_SELECT)
    val groupingFields = remember(uiState.groupingFields) {
        uiState.groupingFields.filter { !it.key.isNullOrBlank() }.sortedBy { it.priority }
    }
    val groupingKey = groupingFields.firstOrNull()?.key
    val groups = remember(dataItems, groupingKey) {
        groupingKey?.let { groupChats(dataItems, it) }.orEmpty()
    }
    val columnNamesVisible = uiState.settingsItems.any { it.key == "column_name" && it.isEnabled }
    val chatCard: @Composable (DataItemUI) -> Unit = { item ->
        ChatItemUI(item, uiState.settingsItems, fontOffset, showSelection, today,
            onClick = { origin ->
                focusManager.clearFocus()
                viewModel.openConversation(item, context, origin)
            },
            onCheckedChange = { viewModel.updateItemSelect(it, item) })
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            error?.let { message ->
                Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(message, color = colorResource(R.color.red_error))
                    TextButton(onClick = viewModel::updateContent) { Text(stringResource(R.string.chats_retry)) }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(vertical = 2.dp)) {
                if (groups.isEmpty()) {
                    items(dataItems, key = { it.stableId }) { chatCard(it) }
                } else {
                    items(groups, key = { it.meta.groupKey }) { group ->
                        GroupDeck(
                            groupMeta = group.meta,
                            items = group.items,
                            visibilityColumName = if (columnNamesVisible) View.VISIBLE else View.GONE,
                            settingsItems = uiState.settingsItems,
                            viewModel = viewModel,
                            context = context,
                            groupingFields = groupingFields,
                            level = 0,
                            showSummaryDeckForSingleItem = true,
                            itemContent = chatCard
                        )
                    }
                }
            }
        }
        if (loading) {
            LineSpinFadeLoaderIndicator(color = Color.Gray,
                modifier = Modifier.align(Alignment.Center).size(36.dp),
                radius = 12f, elementHeight = 5f, penThickness = 3f)
        } else if (error == null && dataItems.isEmpty()) {
            Text(stringResource(R.string.chats_empty), Modifier.align(Alignment.Center).padding(16.dp))
        }
    }
}

@Composable
fun ChatToolbarTitle(viewModel: ChatSDBViewModel, onUnreadClick: () -> Unit) {
    val unreadChatCount by viewModel.unreadChatCount.collectAsState()
    SectionToolbarTitle(stringResource(R.string.chat_toolbar_title), unreadChatCount, onBadgeClick = onUnreadClick)
}

@Composable
private fun ChatItemUI(
    item: DataItemUI,
    settings: List<SettingsItemUI>,
    fontOffset: Float,
    showSelection: Boolean,
    today: LocalDate,
    onClick: (LaunchOrigin?) -> Unit,
    onCheckedChange: (Boolean) -> Unit
) {
    val chat = item.rawObj.filterIsInstance<ChatListItem>().firstOrNull() ?: return
    var origin by remember(chat.id) { mutableStateOf<LaunchOrigin?>(null) }
    val visibleKeys = settings.filter { it.isEnabled }.map { it.key }.toSet()
    val showLabels = "column_name" in visibleKeys
    val hasUnread = chat.kolUnread > 0
    val showUnread = hasUnread && "kolUnread" in visibleKeys
    val titleTopPadding = if (showUnread) dimensionResource(R.dimen.counter_badge_text_raise) else 0.dp
    val shape = RoundedCornerShape(8.dp)
    Column(
        Modifier.padding(horizontal = 8.dp, vertical = 6.dp).fillMaxWidth()
            .shadow(4.dp, shape).clip(shape).border(1.dp, Color.LightGray, shape)
            .background(if (item.selected) colorResource(R.color.selected_item) else Color.White)
            .captureLaunchOrigin { origin = it }
            .clickable { onClick(origin) }.padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showSelection) {
                RoundCheckbox(aroundColor = Color.Transparent, checked = item.selected, onCheckedChange = onCheckedChange)
            }
            ChatReadIcon(
                read = !hasUnread,
                size = 24.dp,
                description = stringResource(if (hasUnread) R.string.chat_unread else R.string.chat_read)
            )
            if ("nm" in visibleKeys) {
                val title = remember(chat.nm) { NativeTextParser.parse(chat.nm).text }
                Text(title, Modifier.weight(1f).padding(top = titleTopPadding), fontSize = (16 + fontOffset).sp,
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (showUnread) {
                CounterBadge(chat.kolUnread, Modifier.align(Alignment.Top), maxCount = null,
                    background = colorResource(R.color.selected_item),
                    borderAndTextColor = Color.DarkGray)
            }
        }
        item.fields.filter { it.key in visibleKeys && it.key in listOf("theme", "id", "dt") }
            .forEach { field ->
                Text(if (showLabels) "${field.field.value} ${field.value.value}" else field.value.value,
                    fontSize = (14 + fontOffset).sp, color = Color.DarkGray,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        val showMessage = "lastMsg" in visibleKeys && chat.lastMsg.isNotBlank()
        val timestamp = if ("lastUpdate" in visibleKeys) {
            ChatDateFormatter.format(chat.lastUpdate, today = today)
        } else ""
        if (showMessage || timestamp.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showMessage) {
                    val preview = remember(chat.lastMsg) { NativeTextParser.parse(chat.lastMsg).text }
                    Text(preview, Modifier.weight(1f),
                        fontSize = (14 + fontOffset).sp, color = Color.DarkGray,
                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (timestamp.isNotEmpty()) {
                    Text(timestamp, fontSize = (12 + fontOffset).sp, color = Color.Gray,
                        maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
