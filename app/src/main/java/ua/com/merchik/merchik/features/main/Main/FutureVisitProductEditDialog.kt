package ua.com.merchik.merchik.features.main.Main

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog
import ua.com.merchik.merchik.features.main.DBViewModels.ProductEditTransferSession
import java.time.format.DateTimeFormatter

internal val LocalProductTransfer = staticCompositionLocalOf<ProductEditTransferSession?> { null }

@Composable
internal fun FutureVisitProductEditDialog(session: ProductEditTransferSession) {
    val pending by session.prompt.collectAsState()
    val offer = pending ?: return
    key(offer) {
        var rememberChoice by rememberSaveable { mutableStateOf(false) }
        val dates = remember(offer) {
            val format = DateTimeFormatter.ofPattern("dd.MM.yyyy")
            offer.targets.map { it.day }.distinct().joinToString("<br>") { it.format(format) }
        }
        MessageDialog(
            title = "Товари", status = DialogStatus.NORMAL,
            message = stringResource(R.string.rp_future_copy_question) + "<br><b>$dates</b>",
            compactLayout = true,
            showCheckbox = true, checkboxLabel = stringResource(R.string.rp_future_copy_remember),
            onCheckboxChanged = { rememberChoice = it },
            okButtonName = stringResource(R.string.yes), onConfirmAction = { session.answer(offer, true, rememberChoice) },
            cancelButtonName = stringResource(R.string.no), onCancelAction = { session.answer(offer, false) },
            onDismiss = { session.answer(offer, false) }
        )
    }
}

// Inline fields save valid prefixes locally; offer the final edit only when the field loses focus.
@Composable
internal fun productTypingModifier(item: Long, row: String): Modifier {
    val session = LocalProductTransfer.current ?: return Modifier
    DisposableEffect(session, item, row) { onDispose { session.finish(item, row) } }
    return Modifier.onFocusChanged {
        if (it.hasFocus) session.begin(item, row) else session.finish(item, row)
    }.focusGroup()
}
