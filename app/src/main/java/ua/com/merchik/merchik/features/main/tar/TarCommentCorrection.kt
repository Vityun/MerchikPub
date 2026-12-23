package ua.com.merchik.merchik.features.main.tar

import android.os.Bundle
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.Clock
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ServerExchange.TarCommentIssues
import ua.com.merchik.merchik.Utils.PhotoEvidencePolicy
import ua.com.merchik.merchik.database.realm.tables.StackPhotoRealm
import ua.com.merchik.merchik.database.realm.tables.TARCommentsRealm
import ua.com.merchik.merchik.database.room.DaoInterfaces.TarDao
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog

internal class TarNoticeDocument(task: TarDao.CommentDocument?, parent: String, fallbackType: Int? = null) {
    private val type = task?.tp ?: fallbackType
    private val name = when (type) {
        1 -> "Завдання"
        0 -> "Рекламація"
        else -> "ЗіР"
    }
    val title = buildString {
        append(name).append(' ').append(task?.id1c.displayValue() ?: "№$parent")
        task?.dt?.takeIf { it > 0 }?.let { append(" від ").append(Clock.getHumanTimeSecPattern(it, "dd.MM.yyyy")) }
    }
    val customer = task?.customer.displayValue() ?: task?.client.displayValue()?.let { "Клієнт №$it" }
    val address = task?.address.displayValue() ?: task?.addr?.takeIf { it > 0 }?.let { "Адреса №$it" }
    val summary = listOfNotNull(title, customer, address).joinToString("\n")
    val textLabel = when (type) {
        1 -> "Текст завдання"
        0 -> "Текст рекламації"
        else -> "Текст ЗіР"
    }
    val description = task?.comment.orEmpty().trim()

    private fun String?.displayValue() = this?.trim()?.takeUnless {
        it.isEmpty() || it == "0" || it.equals("null", ignoreCase = true)
    }
}

internal data class RejectedComment(
    val user: Int, val id: String, val parent: String, val document: TarNoticeDocument,
    val text: String, val reason: String, val hasPhoto: Boolean = false,
    val photoPath: String? = null, val preview: Boolean = false
) {
    fun seen() {
        if (!preview) TarCommentIssues.preferences().edit()
            .putBoolean(TarCommentIssues.noticeKey(user, id), false).apply()
    }

    companion object {
        fun preview(user: Int, task: TarDao.CommentDocument) = RejectedComment(
            user, "", task.id.toString(), TarNoticeDocument(task, task.id.toString()), "Виконано",
            "Введіть щонайменше 20 літер або цифр. Пробіли та розділові знаки не враховуються.",
            preview = true
        )

        fun read(id: String): RejectedComment? {
            val row = TARCommentsRealm.getTARCommentById(id) ?: return null
            val reason = TarCommentIssues.reason(row) ?: return null
            val parent = row.rId?.toIntOrNull() ?: return null
            val task = RoomManager.SQL_DB.tarDao().commentDocument(parent)
            val document = TarNoticeDocument(task, row.rId, row.tp?.toIntOrNull())
            val hash = row.photo_hash?.takeIf(PhotoEvidencePolicy::isUsableHash)
            val photoId = row.photo?.takeIf(PhotoEvidencePolicy::hasServerPhotoId)
            val photo = hash?.let(StackPhotoRealm::getByHash)
                ?: photoId?.let(StackPhotoRealm::stackPhotoDBGetPhotoBySiteId)
            return RejectedComment(Globals.getCurrentUserId(), id, row.rId, document,
                row.comment.orEmpty(), reason, hash != null || photoId != null, photo?.photo_num)
        }
    }
}

/** A single editor for the conversation, foreground notice and pending report. */
class TarCommentCorrection : Fragment() {
    companion object {
        private const val TAG = "tar_comment_correction"
        private var opening = false

        fun isOpen(activity: FragmentActivity) = opening || activity.supportFragmentManager.findFragmentByTag(TAG) != null

        fun open(activity: FragmentActivity, id: String, report: Boolean, previewTask: String? = null) {
            val manager = activity.supportFragmentManager
            if (manager.isStateSaved || manager.isDestroyed || isOpen(activity)) return
            val fragment = TarCommentCorrection().apply {
                arguments = Bundle().apply {
                    putInt("user", Globals.getCurrentUserId())
                    putString("id", id)
                    putBoolean("report", report)
                    if (previewTask != null) putString("preview_task", previewTask)
                }
            }
            manager.beginTransaction().add(android.R.id.content, fragment, TAG).runOnCommit { opening = false }.commit()
            opening = true
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): ComposeView? {
        val args = requireArguments()
        val issue = try {
            when {
                args.getInt("user") != Globals.getCurrentUserId() -> null
                // Pin the selected task across the banner, dialog and configuration changes.
                args.containsKey("preview_task") -> args.getString("preview_task")?.toIntOrNull()
                    ?.let { RoomManager.SQL_DB.tarDao().commentDocument(it) }
                    ?.let { RejectedComment.preview(args.getInt("user"), it) }
                else -> RejectedComment.read(args.getString("id").orEmpty())
            }
        } catch (error: RuntimeException) {
            Globals.writeToMLOG("ERROR", "TarCommentCorrection/open", error.toString())
            null
        }
        if (issue == null) {
            close()
            return null
        }
        issue.seen()
        return ComposeView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { MerchikTheme { Correction(issue, args.getBoolean("report")) } }
        }
    }

    override fun onResume() {
        super.onResume()
        if (requireArguments().getInt("user") != Globals.getCurrentUserId()) close()
    }

    override fun onDetach() {
        super.onDetach()
        TarCommentNotices.afterClose()
    }

    @Composable
    private fun Correction(issue: RejectedComment, report: Boolean) {
        var editing by rememberSaveable { mutableStateOf(!report) }
        if (!editing) {
            MessageDialog(
                status = DialogStatus.ERROR,
                title = if (issue.preview) "Тест: звіт очікує виправлення" else "Звіт очікує виправлення",
                subTitle = issue.document.summary,
                message = "Сервер не прийняв обов’язковий коментар.<br><br>" +
                    TextUtils.htmlEncode(issue.reason) +
                    "<br><br>Після підтвердження виправленого коментаря проведення продовжиться автоматично.",
                okButtonName = "Виправити", onConfirmAction = { editing = true },
                cancelButtonName = "Пізніше", onCancelAction = {},
                onDismiss = { if (!editing) close() }
            )
            return
        }
        val editor = remember(issue) {
            TarReplyEditor({}, {}) { replacement -> save(issue, replacement) }.apply { open(issue.user) }
        }
        if (editor.authorId == null) LaunchedEffect(Unit) { close() }
        else TarReplyDialog(editor, issue)
    }

    private fun save(issue: RejectedComment, text: String) {
        if (issue.preview) {
            Toast.makeText(requireContext(), "Тест: коментар виправлено. Дані не збережено й не надіслано.",
                Toast.LENGTH_LONG).show()
            close()
            return
        }
        try {
            val saved = TarCommentIssues.correct(issue.user, issue.id, issue.parent, issue.text, text)
            Toast.makeText(requireContext(), if (saved) "Коментар виправлено. Очікуємо підтвердження."
                else "Коментар уже змінився. Перевірте переписку.", Toast.LENGTH_LONG).show()
            close()
        } catch (error: RuntimeException) {
            Globals.writeToMLOG("ERROR", "TarCommentCorrection/save", error.toString())
            Toast.makeText(requireContext(), "Не вдалося зберегти коментар.", Toast.LENGTH_LONG).show()
        }
    }

    private fun close() {
        if (isAdded && !isRemoving) parentFragmentManager.beginTransaction().remove(this).commitAllowingStateLoss()
    }
}
