package ua.com.merchik.merchik.Activities.DetailedReportActivity

import android.app.Activity
import android.widget.Toast
import ua.com.merchik.merchik.Globals
import ua.com.merchik.merchik.ServerExchange.TablesExchange.LogExchange
import ua.com.merchik.merchik.Utils.TrustedTime
import ua.com.merchik.merchik.data.RealmModels.LogDB
import ua.com.merchik.merchik.data.RealmModels.WpDataDB
import ua.com.merchik.merchik.database.realm.RealmManager
import ua.com.merchik.merchik.database.realm.tables.LogRealm
import ua.com.merchik.merchik.database.room.RoomManager
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialogChoice

class WorkloadSurvey {
    internal enum class Level(val code: Long, val title: String, val hasFreeTime: Boolean = false) {
        LOTS(1, "У меня много свободного времени", true),
        SOME(2, "У меня есть немного свободного времени", true),
        BUSY(3, "Свободного времени почти нет"),
        BALANCED(4, "Меня устраивает текущая нагрузка");

        fun applyAnswer(row: LogDB, wantsVisits: Boolean) {
            row.tp = LogRealm.WORKLOAD_SURVEY_THEME
            row.obj_id = code
            row.obj_id2 = if (hasFreeTime && wantsVisits) "1" else "0"
            row.comments = when {
                !hasFreeTime -> "$title."
                wantsVisits -> "$title, хочу больше работать и зарабатывать."
                else -> "$title, не хочу больше работать и зарабатывать."
            }
        }
    }

    internal enum class Step { QUESTION, OFFER, THANKS, DONE }

    internal var selected: Level? = null
    internal var step = Step.QUESTION
        private set

    fun nextDialog(activity: Activity, visit: WpDataDB, userId: Int): MessageDialogBuilder? {
        if (step == Step.DONE || !isOwnVisit(userId, visit.user_id)) return null
        if (step == Step.QUESTION) {
            releaseDrafts(userId)
            if (!LogExchange.hasConfirmedHistory(userId)) return null
            val user = RoomManager.SQL_DB?.usersDao()?.getUserById(userId) ?: return null
            if (!hasTwentiethReport(user.reportDate20?.time, user.reportCount)) return null
        }
        if (step != Step.THANKS && !isDue(LogRealm.lastWorkloadAnswerAt(userId), TrustedTime.nowServerSecOrLocalSec())) {
            step = Step.DONE
            return null
        }

        fun answer(wantsVisits: Boolean?) {
            if (userId != Globals.getCurrentUserId()) {
                step = Step.DONE
                return
            }
            try {
                submit(wantsVisits) { level, request -> saveAnswer(visit, level, request) }
            } catch (e: Exception) {
                Globals.writeToMLOG("ERROR", "WorkloadSurvey", "dad2=${visit.code_dad2}, $e")
                Toast.makeText(activity, "Не удалось сохранить ответ. Попробуйте ещё раз.", Toast.LENGTH_LONG).show()
            }
        }
        return buildDialog(activity, ::answer)
    }

    fun showPreview(activity: Activity) {
        if (activity.isFinishing || activity.isDestroyed) return
        // Run the same steps without saving a request or changing the next survey date.
        val dialog = buildDialog(activity) { submit(it) { _, _ -> true } } ?: return
        dialog.setOnDismissListener {
            if (step != Step.DONE) activity.window.decorView.post { showPreview(activity) }
        }.show()
    }

    private fun buildDialog(activity: Activity, answer: (Boolean?) -> Unit): MessageDialogBuilder? {
        val dialog = MessageDialogBuilder(activity)
            .setStatus(DialogStatus.NORMAL)
            .setTitle("Рабочая нагрузка")
            .setCancelable(false)
            .setShowCloseButton(false)
        return when (step) {
            Step.QUESTION -> dialog
                .setMessage("Насколько загружен ваш рабочий день?")
                .setSingleChoice(
                    Level.values().map { MessageDialogChoice(it.name, it.title) },
                    selected?.name,
                    selectionHint = "Сначала выберите один из вариантов ответа"
                ) { selected = Level.valueOf(it) }
                .setOnConfirmAction("Далее") { answer(null) }
            Step.OFFER -> dialog
                .setMessage("Хотите получать дополнительные визиты и больше зарабатывать?")
                .setOnConfirmAction("Да") { answer(true) }
                .setOnCancelAction("Нет") { answer(false) }
            Step.THANKS -> dialog
                .setMessage("Спасибо! Мы передадим вашу заявку руководству и постараемся подобрать для вас дополнительные визиты.")
                .setOnConfirmAction("OK") { step = Step.DONE }
            Step.DONE -> null
        }
    }

    internal fun submit(wantsVisits: Boolean?, save: (Level, Boolean) -> Boolean) {
        val level = selected ?: return
        when (step) {
            Step.QUESTION -> {
                if (wantsVisits != null) return
                if (level.hasFreeTime) {
                    step = Step.OFFER
                    return
                }
            }
            Step.OFFER -> if (wantsVisits == null) return
            else -> return
        }
        val saved = save(level, wantsVisits == true)
        step = if (saved && wantsVisits == true) Step.THANKS else Step.DONE
    }

    private fun saveAnswer(visit: WpDataDB, level: Level, wantsVisits: Boolean): Boolean {
        val now = TrustedTime.nowServerSecOrLocalSec()
        var saved = false
        RealmManager.INSTANCE.executeTransaction { realm ->
            // Another visit or log/list may have provided a newer answer while the dialog was open.
            if (!isDue(LogRealm.lastWorkloadAnswerAt(visit.user_id), now)) return@executeTransaction
            val row = LogDB(RealmManager.getLastIdLogDB() + 1, now, null, null, visit.client_id,
                visit.addr_id, null, visit.user_id, null, Globals.getCurrentSessionId(), null)
            row.code_dad2 = visit.code_dad2.toString()
            level.applyAnswer(row, wantsVisits)
            realm.insert(row)
            saved = true
        }
        return saved
    }

    // Only confirmed requests were stored before the survey had a topic.
    private fun releaseDrafts(userId: Int) {
        val drafts = RealmManager.INSTANCE.where(LogDB::class.java)
            .lessThan("id", 0).isNull("tp").isNull("dt")
            .equalTo("author", userId).equalTo("additional_data", REQUEST_MARKER)
            .findAll()
        if (drafts.isEmpty()) return
        RealmManager.INSTANCE.executeTransaction { realm ->
            for (draft in drafts.createSnapshot()) {
                val level = draftLevel(draft.comments) ?: continue
                val row = realm.copyFromRealm(draft)
                row.id = RealmManager.getLastIdLogDB() + 1
                row.additional_data = null
                level.applyAnswer(row, true)
                realm.insert(row)
                draft.deleteFromRealm()
            }
        }
    }

    internal companion object {
        private const val INTERVAL_SECONDS = 7L * 24 * 60 * 60
        private const val REQUEST_MARKER = """{"kind":"workload_request","recipient":"NOPR"}"""

        fun isOwnVisit(userId: Int, performerId: Int) = userId > 0 && userId == performerId

        fun hasTwentiethReport(reportDate20Ms: Long?, reportCount: Int?) =
            (reportDate20Ms ?: 0L) > 0L || (reportCount ?: 0) >= 20

        fun isDue(lastAnswer: Long, now: Long) = lastAnswer <= 0 || now - lastAnswer >= INTERVAL_SECONDS

        fun draftLevel(comment: String?): Level? = when {
            comment == null -> null
            Level.LOTS.title in comment || "Маю багато вільного часу" in comment -> Level.LOTS
            Level.SOME.title in comment || "Маю трохи вільного часу" in comment -> Level.SOME
            else -> null
        }
    }
}
