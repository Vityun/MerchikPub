package ua.com.merchik.merchik.features.main.tar

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.text.HtmlCompat
import coil.compose.AsyncImage
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.data.LimitedTarReply
import ua.com.merchik.merchik.data.RealmModels.StackPhotoDB
import ua.com.merchik.merchik.data.TarReplyDraft
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog
import ua.com.merchik.merchik.features.main.componentsUI.DialogActionButton
import ua.com.merchik.merchik.features.main.componentsUI.ImageButton
import java.util.function.Consumer

class TarReplyEditor(
    internal val takePhoto: Runnable,
    internal val choosePhoto: Runnable,
    internal val save: Consumer<String>
) {
    var authorId by mutableStateOf<Int?>(null)
        private set
    // Keep the detached selection: TARCommentPhoto compares it with the current row on save.
    var photo by mutableStateOf<StackPhotoDB?>(null)

    fun open(author: Int) {
        authorId = author
    }

    fun dismiss() {
        authorId = null
        photo = null
    }
}

@Composable
internal fun TarReplyDialog(editor: TarReplyEditor, correction: RejectedComment? = null) {
    val author = editor.authorId ?: return
    var comment by rememberSaveable(author, correction?.id) { mutableStateOf(correction?.text.orEmpty()) }
    var attempted by rememberSaveable(author, correction?.id) { mutableStateOf(correction != null) }
    var showHelp by remember { mutableStateOf(false) }
    val draft = remember(author, comment) { TarReplyDraft(author).apply { setText(comment) } }
    val remaining = draft.remainingForHint(attempted)
    val excess = draft.lengthLimit?.excess() ?: 0
    val title = when {
        correction == null -> stringResource(R.string.tar_add_comment)
        correction.preview -> "Тест: виправити коментар"
        else -> "Виправити коментар"
    }
    val close = stringResource(R.string.close)
    val help = stringResource(R.string.menu_login_help)
    val shape = RoundedCornerShape(8.dp)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false
        )
    ) {
        val focus = LocalFocusManager.current
        Column(Modifier.imePadding().padding(16.dp).widthIn(max = 560.dp).fillMaxWidth()) {
            Row(Modifier.align(Alignment.End).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                ImageButton(
                    id = R.drawable.ic_question_1, shape = CircleShape,
                    sizeButton = 40.dp, sizeImage = 22.dp, colorImage = ColorFilter.tint(Color.Gray),
                    modifier = Modifier.semantics { contentDescription = help },
                    onClick = { showHelp = true }
                )
                ImageButton(
                    id = R.drawable.ic_letter_x, shape = CircleShape,
                    sizeButton = 40.dp, sizeImage = 25.dp, colorImage = ColorFilter.tint(Color.Gray),
                    modifier = Modifier.semantics { contentDescription = close },
                    onClick = editor::dismiss
                )
            }
            Column(
                Modifier.fillMaxWidth().background(Color.White, shape).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, Modifier.align(Alignment.CenterHorizontally), color = Color.Black, fontWeight = FontWeight.Bold)
                Column(
                    Modifier.fillMaxWidth().weight(1f, fill = false)
                        .shadow(4.dp, shape).background(Color.White, shape)
                        .verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (correction == null) ReplyPhoto(editor) else {
                        val document = correction.document
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(document.title, fontWeight = FontWeight.Bold)
                            document.customer?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            document.address?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        }
                        val description = remember(document.description) {
                            HtmlCompat.fromHtml(document.description, HtmlCompat.FROM_HTML_MODE_LEGACY)
                                .toString().trim()
                        }
                        if (description.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(document.textLabel, fontWeight = FontWeight.SemiBold)
                                Text(description, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text("Причина: ${correction.reason}", color = colorResource(R.color.errorColor))
                        if (correction.hasPhoto) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AsyncImage(model = correction.photoPath, contentDescription = null,
                                    fallback = painterResource(R.drawable.ic_47), error = painterResource(R.drawable.ic_47),
                                    modifier = Modifier.size(72.dp).clip(shape))
                                Text("Прикріплене фото буде збережено.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = if (correction != null) ({ Text("Ваш коментар") }) else null,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(stringResource(R.string.tar_reply_comment_hint), color = colorResource(R.color.hintColorDefault))
                        },
                        minLines = 4, maxLines = 8, shape = shape,
                        isError = excess > 0 || (attempted && remaining > 0),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            errorTextColor = Color.Black,
                            focusedBorderColor = colorResource(R.color.blue),
                            unfocusedBorderColor = colorResource(R.color.dialog_action_outline),
                            errorBorderColor = colorResource(R.color.errorColor),
                            errorCursorColor = colorResource(R.color.errorColor),
                            cursorColor = colorResource(R.color.blue)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (draft.canSave()) focus.clearFocus() else attempted = true
                        })
                    )
                }
                if (remaining > 0) {
                    Text(
                        stringResource(R.string.tar_reply_remaining, TarReplyDraft.MIN_LENGTH, remaining),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorResource(if (attempted) R.color.errorColor else R.color.colorDescription)
                    )
                }
                draft.lengthLimit?.let { limit ->
                    val max = LimitedTarReply.MAX_LENGTH
                    Text(
                        if (excess > 0) pluralStringResource(R.plurals.tar_reply_shorten, excess, limit.length, max, excess)
                        else stringResource(R.string.tar_reply_length_counter, limit.length, max),
                        modifier = Modifier.align(Alignment.End),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorResource(if (excess > 0) R.color.errorColor else R.color.colorDescription)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogActionButton(editor::dismiss, Modifier.weight(1f), primary = false) { Text(close) }
                    DialogActionButton(
                        onClick = {
                            if (draft.canSave()) editor.save.accept(draft.text) else attempted = true
                        },
                        modifier = Modifier.weight(1f),
                        enabled = excess == 0 && (correction == null || comment.trim() != correction.text.trim())
                    ) { Text(if (correction == null) stringResource(R.string.save) else "Зберегти") }
                }
            }
        }
    }
    if (showHelp) {
        MessageDialog(
            title = title,
            message = stringResource(R.string.tar_reply_help, TarReplyDraft.MIN_LENGTH) +
                if (correction == null) "<br><br>" + stringResource(R.string.tar_reply_photo_hint) else "",
            okButtonName = stringResource(R.string.ok),
            onConfirmAction = { showHelp = false },
            onDismiss = { showHelp = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReplyPhoto(editor: TarReplyEditor) {
    val hint = stringResource(R.string.tar_reply_photo_hint)
    val camera = painterResource(R.drawable.ic_47)
    val shape = RoundedCornerShape(8.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AsyncImage(
            model = editor.photo?.photo_num,
            placeholder = camera, fallback = camera, error = camera,
            contentDescription = hint,
            modifier = Modifier.size(88.dp).clip(shape)
                .border(1.dp, Color.LightGray, shape)
                .combinedClickable(onClick = editor.takePhoto::run, onLongClick = editor.choosePhoto::run)
                .padding(6.dp)
        )
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = colorResource(R.color.colorDescription))
    }
}
