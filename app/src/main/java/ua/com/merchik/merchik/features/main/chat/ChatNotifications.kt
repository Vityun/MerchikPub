package ua.com.merchik.merchik.features.main.chat

import android.app.Activity
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.FragmentActivity
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.R
import ua.com.merchik.merchik.data.WebSocketData.WSChat
import ua.com.merchik.merchik.database.room.RoomManager
import java.util.concurrent.TimeUnit

object ChatNotifications {
    // Only the foreground flag is read off the main thread (by FCM).
    @Volatile private var host: FragmentActivity? = null
    private var overlay: ComposeView? = null
    private var userId = 0
    private var session: String? = null
    private var queue = ChatNoticeQueue()
    private val openChats = mutableSetOf<Int>()
    private var subscription: Disposable? = null
    private var previewRequest: Disposable? = null
    private var previewTimer: Disposable? = null
    private var previewRestore: Disposable? = null
    private var previewSequence: ChatNoticePreview? = null
    internal var previewChatCount by mutableStateOf<Int?>(null)
        private set
    private var live = emptyList<ChatNotice>()
    private var previews = emptyList<ChatNotice>()
    private var displayed by mutableStateOf(emptyList<ChatNotice>())
    private var clearing by mutableStateOf(false)
    private var settingsAnchor by mutableStateOf<Rect?>(null)
    private var enabledDemoTypes = (1..4).toSet()

    private val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        // The settings dialog belongs to this overlay and temporarily owns window focus.
        if (settingsAnchor == null) {
            if (focused) refresh() else detach()
        }
    }

    fun isForeground() = host != null

    @JvmStatic
    fun onResume(activity: Activity) {
        host?.let { onPause(it) }
        if (activity !is FragmentActivity) return
        host = activity
        activity.window.decorView.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        refresh()
    }

    @JvmStatic
    fun onPause(activity: Activity) {
        if (host !== activity) return
        host = null
        activity.window.decorView.viewTreeObserver.removeOnWindowFocusChangeListener(focusListener)
        detach()
    }

    private fun detach() {
        // The current window goes away, but the test sequence belongs to the session.
        previewTimer?.dispose()
        previewTimer = null
        subscription?.dispose()
        subscription = null
        live = emptyList()
        removeOverlay()
    }

    private fun removeOverlay() {
        overlay?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.disposeComposition()
        }
        overlay = null
        displayed = emptyList()
        clearing = false
        settingsAnchor = null
        restoreBadgeWhenDone()
    }

    private fun checkAccount(): Boolean {
        val current = Globals.getCurrentUserId()
        val token = Globals.getCurrentSessionId()
        if (current != userId || token != session) {
            detach()
            stopPreview()
            openChats.clear()
            queue = ChatNoticeQueue()
            enabledDemoTypes = (1..4).toSet()
            userId = current
            session = token
        }
        return userId > 0 && !session.isNullOrEmpty()
    }

    // Return false only when Android should display the background notification.
    @JvmStatic
    fun onMessage(message: WSChat, socketSession: String?): Boolean {
        if (!checkAccount() || socketSession != session) return true
        val chatId = message.chatId ?: return true
        val accepted = queue.receive(message.msgId ?: 0, chatId, userId, message.senderId ?: 0,
            message.recipientId ?: 0, message.dtRead ?: 0, chatId in openChats)
        if (!accepted) return true
        if (host == null) {
            queue.dismissChat(chatId)
            return false
        }
        refresh()
        return true
    }

    internal fun conversationVisible(chatId: Int, visible: Boolean) {
        if (!checkAccount()) return
        if (visible) {
            openChats.add(chatId)
            queue.dismissChat(chatId)
            hideChat(chatId)
        } else openChats.remove(chatId)
    }

    private fun refresh() {
        val activity = host ?: return
        if (queue.isEmpty && previewSequence == null && previews.isEmpty() && overlay == null && subscription == null) return
        if (!checkAccount() || !activity.hasWindowFocus() || activity.isFinishing || activity.isDestroyed) return
        subscription?.dispose()
        subscription = null
        val ids = queue.ids
        if (ids.isEmpty()) live = emptyList()
        else {
            val db = RoomManager.SQL_DB
            val owner = queue
            subscription = db.chatDao().observeNotices(ids)
                .subscribeOn(Schedulers.io())
                .distinctUntilChanged()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe({ rows ->
                    if (checkAccount() && owner === queue && db === RoomManager.SQL_DB) {
                        live = queue.cards(rows)
                        if (queue.isEmpty) {
                            subscription?.dispose()
                            subscription = null
                        }
                        render()
                    }
                }, { error ->
                    Globals.writeToMLOG("ERROR", "ChatNotifications/observe", error.toString())
                })
        }
        render()
    }

    private fun render() {
        val activity = host ?: return
        if (clearing || settingsAnchor != null || !activity.hasWindowFocus() ||
            activity.isFinishing || activity.isDestroyed) return
        previews = previews.filterNot { test -> live.any { it.id == test.id } }
        schedulePreview()
        displayed = live + previews
        if (displayed.isEmpty()) {
            removeOverlay()
            return
        }
        if (overlay != null) return
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        overlay = ComposeView(activity).apply {
            id = View.generateViewId()
            setContent {
                MerchikTheme {
                    val anchor = settingsAnchor
                    ChatNoticeStack(
                        displayed, clearing, ::open, ::dismiss, ::dismissAll,
                        settingsOpen = anchor != null,
                        onSettings = ::openSettings,
                        takeFeedback = queue::takeFeedback
                    ) {
                        removeOverlay()
                        if (live.isNotEmpty() || previews.isNotEmpty() || previewSequence != null) render()
                    }
                    if (anchor != null) {
                        ChatNoticeSettings(
                            anchor, enabledDemoTypes,
                            onSave = { enabledDemoTypes = it },
                            onDismiss = {
                                settingsAnchor = null
                                if (activity.hasWindowFocus()) refresh()
                            }
                        )
                    }
                }
            }
            content.addView(this, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun hideChat(chatId: Int) {
        live = live.filterNot { it.chatId == chatId }
        previews = previews.filterNot { it.chatId == chatId }
        afterRemoval()
    }

    private fun afterRemoval() {
        restoreBadgeWhenDone()
        if (queue.isEmpty) {
            subscription?.dispose()
            subscription = null
        }
        render()
    }

    private fun dismiss(notice: ChatNotice) {
        if (clearing || settingsAnchor != null || notice !in displayed) return
        queue.dismiss(notice)
        if (notice.preview) previews = previews - notice else live = live - notice
        afterRemoval()
    }

    private fun dismissAll() {
        if (clearing || settingsAnchor != null) return
        // Freeze only the visible snapshot. New arrivals during the exit belong to the next batch.
        clearing = true
        subscription?.dispose()
        subscription = null
        previews = emptyList()
        live = emptyList()
        queue.dismissAll()
    }

    private fun openSettings(anchor: Rect) {
        if (clearing || settingsAnchor != null) return
        previewTimer?.dispose()
        previewTimer = null
        settingsAnchor = anchor
    }

    private fun open(notice: ChatNotice) {
        val activity = host ?: return
        val manager = activity.supportFragmentManager
        if (clearing || settingsAnchor != null || !checkAccount() || notice !in displayed || manager.isStateSaved ||
            manager.findFragmentByTag(ChatNoticeDialog.TAG) != null) return
        ChatNoticeDialog.create(notice.chatId, userId, notice.preview).showNow(manager, ChatNoticeDialog.TAG)
        dismiss(notice)
    }

    private fun stopPreview() {
        previewRequest?.dispose()
        previewRequest = null
        previewTimer?.dispose()
        previewTimer = null
        previewRestore?.dispose()
        previewRestore = null
        previewChatCount = null
        previewSequence = null
        previews = emptyList()
        queue.resetPreviewFeedback()
    }

    // Keep the result visible after the last animation, even when switching activities.
    private fun restoreBadgeWhenDone() {
        if (previewSequence?.finished != true || previews.isNotEmpty() || clearing || previewRestore != null) return
        previewRestore = Completable.timer(5, TimeUnit.SECONDS, AndroidSchedulers.mainThread())
            .subscribe { stopPreview() }
    }

    private fun schedulePreview() {
        val sequence = previewSequence ?: return
        if (sequence.finished) {
            restoreBadgeWhenDone()
            return
        }
        if (previewTimer != null) return
        previewTimer = Completable.timer(
            sequence.delayMillis(SystemClock.uptimeMillis()), TimeUnit.MILLISECONDS, AndroidSchedulers.mainThread()
        ).subscribe {
            previewTimer = null
            if (!checkAccount() || sequence !== previewSequence || clearing || host?.hasWindowFocus() != true) {
                return@subscribe
            }
            val row = sequence.takeNext(SystemClock.uptimeMillis())
            if (row != null && row.chatId !in openChats && live.none { it.id == row.id }) {
                previewChatCount = sequence.recordArrival(row.chatId)
                previews = previews.addPreview(row, System.currentTimeMillis() / 1000)
            }
            render()
        }
    }

    @JvmStatic
    fun showPreview(activity: FragmentActivity) {
        if (activity !== host || !checkAccount()) return
        val startedAt = SystemClock.uptimeMillis()
        stopPreview()
        previewChatCount = 0
        render()
        val owner = queue
        val db = RoomManager.SQL_DB
        previewRequest = db.chatGrpDao().observeChatList().firstOrError()
            .subscribeOn(Schedulers.io())
            .flatMap { chats -> db.chatDao().getNoticePreview(previewChatIds(chats)) }
            .map { rows -> ChatNoticePreview(rows, startedAt) }
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe({ sequence ->
                if (checkAccount() && owner === queue && db === RoomManager.SQL_DB) {
                    if (sequence.finished) {
                        stopPreview()
                        host?.let { Toast.makeText(it, R.string.chats_empty, Toast.LENGTH_SHORT).show() }
                    } else previewSequence = sequence
                    render()
                } else stopPreview()
            }, { error ->
                stopPreview()
                Globals.writeToMLOG("ERROR", "ChatNotifications/preview", error.toString())
                host?.let { Toast.makeText(it, R.string.chat_load_error, Toast.LENGTH_SHORT).show() }
            })
    }
}
