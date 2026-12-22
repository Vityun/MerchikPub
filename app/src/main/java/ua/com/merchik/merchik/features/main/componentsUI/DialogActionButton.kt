package ua.com.merchik.merchik.features.main.componentsUI

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import ua.com.merchik.merchik.R

@Composable
internal fun DialogActionButton(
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
