package ua.com.merchik.merchik.Activities.WorkPlanActivity.feature

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.realm.Realm
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import ua.com.merchik.merchik.Options.Controls.PremiumCalculation
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.ServerExchange.PremiumDataReadiness
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus

fun showWorkPlanPremiumPreview(activity: Activity) {
    showPremiumDialog(activity, "19.11.2026", "03.12.2026")
}

private fun showPremiumDialog(activity: Activity, from: String, to: String): MessageDialogBuilder =
    MessageDialogBuilder(activity)
        .setTitle(activity.getString(R.string.work_plan_premium_title))
        .setStatus(DialogStatus.INFO)
        .setSubTitle("Рад сообщить!")
        .setMessage(activity.getString(R.string.work_plan_premium_message, from, to))
        .setOnConfirmAction("OK") { }
        .also { it.show() }

@Composable
internal fun WorkPlanPremiumNotice(activity: ComponentActivity) {
    LaunchedEffect(activity) {
        val prefs = activity.getSharedPreferences("work_plan_premium_notice", Context.MODE_PRIVATE)
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var dialog: MessageDialogBuilder? = null
            try {
                PremiumDataReadiness.changes().collectLatest { state ->
                    if (state == null || !state.scope.isCurrent) return@collectLatest
                    val scope = state.scope
                    val key = scope.userId.toString()
                    val session = scope.sessionFingerprint()
                    if (prefs.getString(key, null) == session) return@collectLatest

                    val result = withContext(Dispatchers.IO) {
                        val today = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.time
                        try {
                            if (!state.isReady) return@withContext null
                            Realm.getDefaultInstance().use { realm ->
                                PremiumCalculation().apply {
                                    read(realm, scope.db, today, scope.userId, scope.userId)
                                }.takeIf { it.qualifiesForNotice() }
                            }
                        } catch (e: RuntimeException) {
                            Log.w("WorkPlanPremiumNotice", "Cannot read premium data", e)
                            null
                        }
                    } ?: return@collectLatest

                    if (!scope.isCurrent || prefs.getString(key, null) == session) return@collectLatest
                    dialog?.dismiss()
                    dialog = showPremiumDialog(activity, result.fromText, result.toText)
                    prefs.edit().putString(key, session).apply()
                }
            } finally {
                dialog?.dismiss()
            }
        }
    }
}
