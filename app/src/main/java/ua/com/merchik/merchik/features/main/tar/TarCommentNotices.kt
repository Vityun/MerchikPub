package ua.com.merchik.merchik.features.main.tar

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Maybe
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import kotlinx.coroutines.delay
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.Options.ReportConductManager
import ua.com.merchik.merchik.Options.ReportConductState
import ua.com.merchik.merchik.Options.ReportConductUi
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.ServerExchange.TarCommentIssues
import ua.com.merchik.merchik.database.room.RoomManager

/** One foreground window at a time. Unseen refusals stay queued across process restarts. */
object TarCommentNotices {
    // Suspend automatic prompts and the test preview, not manual corrections in the thread.
    private const val NOTICES_ENABLED = false

    private var host: FragmentActivity? = null
    private var banner: ComposeView? = null
    private var previewRequest: Disposable? = null
    private var visit = 0L
    private var checkVisit = false
    private var checkQueue = false
    private val prefs get() = TarCommentIssues.preferences()
    private val prefix get() = TarCommentIssues.noticeKey(Globals.getCurrentUserId(), "")
    private val focus = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (focused) refresh() else hide()
    }
    private val observer = SharedPreferences.OnSharedPreferenceChangeListener { store, key ->
        if (key != null && key.startsWith(prefix) && store.getBoolean(key, false)) {
            checkVisit = visit > 0
            checkQueue = true
            host?.window?.decorView?.post { refresh() }
        }
    }

    @JvmStatic fun onResume(activity: Activity) {
        if (!NOTICES_ENABLED) return
        host?.let { onPause(it) }
        if (activity !is FragmentActivity) return
        host = activity
        checkQueue = true
        prefs.registerOnSharedPreferenceChangeListener(observer)
        activity.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        activity.window.decorView.post { refresh() }
    }

    @JvmStatic fun onPause(activity: Activity) {
        if (host !== activity) return
        previewRequest?.dispose()
        previewRequest = null
        prefs.unregisterOnSharedPreferenceChangeListener(observer)
        activity.window.decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focus)
        hide()
        host = null
        visit = 0
        checkVisit = false
    }

    @JvmStatic fun checkReport(activity: Activity?, dad2: Long): Boolean {
        if (!NOTICES_ENABLED || activity == null || activity !== host) return false
        visit = dad2
        checkVisit = true
        return refresh()
    }

    private fun refresh(): Boolean {
        val activity = host ?: return false
        if (!checkVisit && !checkQueue) return false
        if (!activity.hasWindowFocus() || !ReportConductUi.canShow(activity) ||
            activity.supportFragmentManager.isStateSaved || TarCommentCorrection.isOpen(activity)) return false
        val user = Globals.getCurrentUserId()
        if (user <= 0) return false
        try {
            val saved = prefs.all
            if (checkVisit && visit > 0) {
                checkVisit = false
                if (saved.keys.any { it.startsWith("$user:") }
                    && ReportConductManager.get(visit)?.stage == ReportConductState.Stage.READY) {
                    val id = TarCommentIssues.blockingComment(visit)
                    if (id != null) {
                        hide()
                        TarCommentCorrection.open(activity, id, report = true)
                        return true
                    }
                }
            }
            if (banner != null || !checkQueue) return false
            for ((key, value) in saved) {
                if (value != true || !key.startsWith(prefix)) continue
                val issue = RejectedComment.read(key.removePrefix(prefix))
                if (issue != null) {
                    show(activity, issue)
                    return false
                }
                prefs.edit().remove(key).apply()
            }
            checkQueue = false
        } catch (error: RuntimeException) {
            Globals.writeToMLOG("ERROR", "TarCommentNotices", error.toString())
        }
        return false
    }

    internal fun afterClose() {
        host?.window?.decorView?.post { refresh() }
    }

    fun edit(context: Context, id: String) {
        val activity = ReportConductUi.activity(context) as? FragmentActivity ?: return
        hide()
        TarCommentCorrection.open(activity, id, report = false)
    }

    @JvmStatic fun showPreview(activity: FragmentActivity) {
        if (!NOTICES_ENABLED) return
        val user = Globals.getCurrentUserId()
        val db = RoomManager.SQL_DB
        if (user <= 0 || db == null) {
            Toast.makeText(activity, "Спочатку увійдіть у застосунок.", Toast.LENGTH_SHORT).show()
            return
        }
        fun current() = activity === host && activity.hasWindowFocus() && user == Globals.getCurrentUserId()
            && db === RoomManager.SQL_DB && ReportConductUi.canShow(activity)
        previewRequest?.dispose()
        previewRequest = Maybe.fromCallable { db.tarDao().previewTask(user) }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ task ->
                if (current()) show(activity, RejectedComment.preview(user, task))
            }, { error ->
                Globals.writeToMLOG("ERROR", "TarCommentNotices/preview", error.toString())
                if (current()) Toast.makeText(activity, "Не вдалося завантажити завдання.", Toast.LENGTH_LONG).show()
            }, {
                if (current()) Toast.makeText(activity, "Для тесту не знайдено завдань цього виконавця.",
                    Toast.LENGTH_LONG).show()
            })
    }

    private fun hide() {
        val view = banner ?: return
        banner = null
        (view.parent as? ViewGroup)?.removeView(view)
        view.disposeComposition()
    }

    private fun show(activity: FragmentActivity, issue: RejectedComment) {
        hide()
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val view = ComposeView(activity).apply { id = View.generateViewId() }
        banner = view
        view.setContent {
            MerchikTheme {
                RejectionBanner(issue, close = {
                    hide()
                    content.post { refresh() }
                }, correct = {
                    hide()
                    TarCommentCorrection.open(activity, issue.id, report = issue.preview,
                        previewTask = issue.parent.takeIf { issue.preview })
                })
            }
        }
        content.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        if (!issue.preview) issue.seen()
    }
}

@Composable
private fun RejectionBanner(issue: RejectedComment, close: () -> Unit, correct: () -> Unit) {
    LaunchedEffect(issue) {
        delay(10_000)
        close()
    }
    Surface(
        Modifier.statusBarsPadding().padding(10.dp).fillMaxWidth(),
        shape = RoundedCornerShape(8.dp), color = Color.White, shadowElevation = 6.dp
    ) {
        Row(Modifier.clickable(onClick = correct).padding(start = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(R.drawable.ic_exclamation_mark_in_a_circle), null,
                Modifier.padding(top = 12.dp).size(24.dp), tint = colorResource(R.color.errorColor))
            Column(Modifier.weight(1f).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (issue.preview) "Не вдалося надіслати коментар" else "Не вдалося надіслати коментар",
                    color = Color.Black, fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(issue.document.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    issue.document.customer?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    issue.document.address?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text("Причина: ${issue.reason}", color = colorResource(R.color.colorDescription),
                        style = MaterialTheme.typography.bodySmall)
                }
                Text("Виправити", color = colorResource(R.color.blue), fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = close) {
                Icon(painterResource(R.drawable.ic_letter_x), "Закрити", Modifier.size(20.dp), tint = Color.Gray)
            }
        }
    }
}
