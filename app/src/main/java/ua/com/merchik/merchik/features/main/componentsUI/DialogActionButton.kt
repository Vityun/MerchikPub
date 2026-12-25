package ua.com.merchik.merchik.features.main.componentsUI

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import ua.com.merchik.merchik.R

/** Button roles determine both order and appearance, independently of the wording of the question. */
@Composable
internal fun DialogActions(
    cancelText: String,
    onCancel: (() -> Unit)?,
    confirmText: String,
    onConfirm: (() -> Unit)?,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    singleConfirmFirst: Boolean = false,
    disabledConfirmHint: Modifier? = null,
    label: @Composable (String) -> Unit = { Text(it) }
) {
    if (onCancel == null && onConfirm == null) return
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Absolute.spacedBy(8.dp)) {
        if (onCancel != null) {
            DialogActionButton(onCancel, Modifier.weight(1f), primary = false) {
                label(cancelText)
            }
        } else if (!singleConfirmFirst) {
            Spacer(Modifier.weight(1f))
        }
        if (onConfirm != null) {
            Box(Modifier.weight(1f)) {
                DialogActionButton(onConfirm, Modifier.fillMaxWidth(), enabled = confirmEnabled) {
                    label(confirmText)
                }
                if (!confirmEnabled && disabledConfirmHint != null) {
                    Box(Modifier.matchParentSize().then(disabledConfirmHint))
                }
            }
        }
        if (onConfirm == null || (onCancel == null && singleConfirmFirst)) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun DialogActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        border = if (enabled && !primary) BorderStroke(1.dp, colorResource(R.color.dialog_action_outline)) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = colorResource(if (primary) R.color.blue else R.color.white),
            contentColor = colorResource(if (primary) R.color.white else R.color.dialog_action_secondary_text),
            disabledContainerColor = colorResource(R.color.dialog_confirm_disabled_background),
            disabledContentColor = colorResource(R.color.dialog_confirm_disabled_text)
        ),
        content = content
    )
}
