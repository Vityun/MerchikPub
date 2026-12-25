package ua.com.merchik.merchik.features.main.chat

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dataLayer.model.SettingsItemUI
import ua.com.merchik.merchik.features.main.Main.AnchoredAnimatedDialog
import ua.com.merchik.merchik.features.main.Main.FontSizeSlider
import ua.com.merchik.merchik.features.main.Main.SettingsDialogLayout
import ua.com.merchik.merchik.features.main.componentsUI.DialogActions
import ua.com.merchik.merchik.features.main.componentsUI.Tooltip

internal const val NOTICE_SETTINGS_TITLE = "Настройка сообщений"

@Composable
internal fun ChatNoticeSettings(
    anchor: Rect,
    enabledTypes: Set<Int>,
    onSave: (Set<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    // SettingsItemView edits its row in place. Keep a separate draft until Save.
    val draft = remember {
        (1..4).map { type ->
            SettingsItemUI("type_$type", "Тип $type", type in enabledTypes, type)
        }
    }
    AnchoredAnimatedDialog(visible = true, anchorRect = anchor, onDismissRequest = onDismiss) { close ->
        SettingsDialogLayout(
            title = NOTICE_SETTINGS_TITLE,
            description = "Выберите типы сообщений для всплывающих уведомлений.",
            nameHeader = "Тип сообщения",
            enabledHeader = "Включены",
            items = draft,
            onDismiss = close
        ) {
            Tooltip(text = stringResource(R.string.ui_option_in_progress)) {
                FontSizeSlider(label = "Размер шрифта", size = 16f) {}
            }
            DialogActions(
                cancelText = stringResource(R.string.ui_cancel),
                onCancel = close,
                confirmText = stringResource(R.string.save),
                onConfirm = {
                    onSave(draft.filter { it.isEnabled }.map { it.index }.toSet())
                    close()
                },
                modifier = Modifier.padding(5.dp)
            )
        }
    }
}
