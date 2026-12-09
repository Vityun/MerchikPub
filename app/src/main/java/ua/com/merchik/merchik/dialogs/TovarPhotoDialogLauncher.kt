package ua.com.merchik.merchik.dialogs

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.data.RealmModels.TovarDB
import ua.com.merchik.merchik.features.main.componentsUI.TovarPhotoDialog
import ua.com.merchik.merchik.features.main.componentsUI.TovarPhotoPreview

object TovarPhotoDialogLauncher {
    private const val HOST_TAG = "merchik:tovar_photo_dialog"

    @JvmStatic
    fun show(activity: Activity?, tovar: TovarDB) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (root.findViewWithTag<ComposeView>(HOST_TAG) != null) return

        val host = ComposeView(activity)
        host.tag = HOST_TAG
        host.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        host.setContent {
            val preview = remember { TovarPhotoPreview() }
            val scope = rememberCoroutineScope()
            LaunchedEffect(Unit) {
                if (!preview.open(tovar, scope)) root.removeView(host)
            }
            val state by preview.state.collectAsState()
            state?.let {
                MerchikTheme {
                    TovarPhotoDialog(it, onDismiss = { root.removeView(host) })
                }
            }
        }
        root.addView(host, ViewGroup.LayoutParams(0, 0))
    }
}
