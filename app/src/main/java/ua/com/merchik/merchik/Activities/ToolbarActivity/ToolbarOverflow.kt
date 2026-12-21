package ua.com.merchik.merchik.Activities.ToolbarActivity

import android.content.Context
import android.view.Menu
import android.view.MenuItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ua.com.merchik.merchik.Activities.Features.ui.theme.Typography
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dataLayer.model.MenuLeading
import ua.com.merchik.merchik.features.main.Main.ContextMenuCard
import ua.com.merchik.merchik.features.main.Main.ContextMenuFrame
import ua.com.merchik.merchik.features.main.Main.ContextMenuRow
import ua.com.merchik.merchik.features.main.Main.MenuSectionDivider

object ToolbarOverflow {
    @JvmStatic
    fun bind(context: Context, item: MenuItem, onSelect: MenuItem.OnMenuItemClickListener) {
        val menu = requireNotNull(item.subMenu)
        val slot = ToolbarAction.ActionSlot(context)
        slot.tooltipText = item.title
        slot.button.setContent {
            var open by remember { mutableStateOf(false) }
            MaterialTheme(typography = Typography) {
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        menu.findItem(R.id.action_autosend).isChecked = Globals.autoSend
                        open = true
                    }
                ) {
                    Icon(Icons.Outlined.MoreVert, item.title.toString(), tint = colorResource(R.color.option_title_text))
                }
                if (open) {
                    OverflowDialog(menu, onDismiss = { open = false }) { selected ->
                        open = false
                        onSelect.onMenuItemClick(selected)
                    }
                }
            }
        }
        item.actionView = slot
    }
}

@Composable
private fun OverflowDialog(menu: Menu, onDismiss: () -> Unit, onSelect: (MenuItem) -> Unit) {
    val items = (0 until menu.size()).map(menu::getItem).filter { it.isVisible }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.matchParentSize().clearAndSetSemantics {}.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
            )
            // Center the frame's 40 dp close button over the toolbar's 48 dp action.
            Box(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp).widthIn(max = 320.dp)) {
                ContextMenuFrame(onClose = onDismiss, onHelp = null) {
                    ContextMenuCard(modifier = Modifier.fillMaxWidth()) {
                        items.forEachIndexed { index, item ->
                            if (index > 0 && items[index - 1].groupId != item.groupId) {
                                MenuSectionDivider()
                            }
                            ContextMenuRow(
                                title = item.title.toString(),
                                leading = item.leading(),
                                enabled = item.isEnabled,
                                modifier = if (item.isCheckable) Modifier.semantics {
                                    role = Role.Checkbox
                                    toggleableState = ToggleableState(item.isChecked)
                                } else Modifier,
                                onClick = { onSelect(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun MenuItem.leading(): MenuLeading = when (itemId) {
    R.id.action_to_main -> MenuLeading.VectorIcon(Icons.Outlined.Home)
    R.id.action_to_wpdata -> MenuLeading.VectorIcon(Icons.Outlined.DateRange)
    R.id.action_photo_log -> MenuLeading.DrawableIcon(R.drawable.ic_menu_gallery)
    R.id.exchange_serv -> MenuLeading.DrawableIcon(R.drawable.ic_light)
    R.id.exchange_photo_action -> MenuLeading.VectorIcon(Icons.Outlined.Share)
    R.id.exchange_custom_action -> MenuLeading.DrawableIcon(R.drawable.ic_refresh)
    R.id.action_autosend -> MenuLeading.Checkbox(isChecked)
    R.id.action_settings -> MenuLeading.VectorIcon(Icons.AutoMirrored.Outlined.Send)
    R.id.action_exit -> MenuLeading.VectorIcon(Icons.AutoMirrored.Outlined.ExitToApp)
    else -> MenuLeading.None
}
