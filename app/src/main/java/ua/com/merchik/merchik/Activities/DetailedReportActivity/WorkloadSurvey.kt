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
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class WorkloadSurvey {
    internal enum class Level(
        val code: Long,
        val uiTitle: String,
        val logTitle: String,
        val hasFreeTime: Boolean = false
    ) {
        LOTS(1, "Маю багато вільного часу", "У меня много свободного времени", true),
        SOME(2, "Маю трохи вільного часу", "У меня есть немного свободного времени", true),
        BUSY(3, "Вільного часу майже немає", "Свободного времени почти нет"),
        BALANCED(4, "Мене влаштовує поточне навантаження", "Меня устраивает текущая нагрузка");

        fun applyAnswer(row: LogDB, wantsVisits: Boolean) {
            row.tp = LogRealm.WORKLOAD_SURVEY_THEME
            row.obj_id = code
            row.obj_id2 = if (hasFreeTime && wantsVisits) "1" else "0"
            row.comments = when {
                !hasFreeTime -> "$logTitle."
                wantsVisits -> "$logTitle, хочу больше работать и зарабатывать."
                else -> "$logTitle, не хочу больше работать и зарабатывать."
            }
        }
    }

    internal enum class Step { QUESTION, OFFER, THANKS, DONE }

    internal var selected: Level? = null
    internal var step = Step.QUESTION
        private set

    fun nextDialog(activity: Activity, visit: WpDataDB, userId: Int): MessageDialogBuilder? {
        val dad2 = visit.code_dad2
        val window = step
        fun skip(reason: String): MessageDialogBuilder? {
            logWindow(userId, dad2, "event=skip, step=$window, reason=$reason")
            return null
        }

        if (step == Step.DONE) return skip("already_done")
        if (!isOwnVisit(userId, visit.user_id)) return skip("not_own_visit, performerId=${visit.user_id}")
        if (step == Step.QUESTION) {
            releaseDrafts(userId)
            if (!LogExchange.hasConfirmedHistory(userId)) return skip("log_list_not_confirmed")
            val users = RoomManager.SQL_DB?.usersDao() ?: return skip("users_unavailable")
            val user = users.getUserById(userId) ?: return skip("user_not_found")
            if (!hasTwentiethReport(user.reportDate20?.time, user.reportCount)) {
                return skip("twentieth_report_required, reportCount=${user.reportCount}, reportDate20=${user.reportDate20}")
            }
        }
        if (step != Step.THANKS) {
            val lastAnswer = LogRealm.lastWorkloadAnswerAt(userId)
            val now = TrustedTime.nowServerSecOrLocalSec()
            if (!isDue(lastAnswer, now)) {
                step = Step.DONE
                return skip("cooldown, ${cooldownDetails(lastAnswer, now)}")
            }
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
                Toast.makeText(activity, "Не вдалося зберегти відповідь. Спробуйте ще раз.", Toast.LENGTH_LONG).show()
            }
        }
        val dialog = buildDialog(activity, ::answer) ?: return skip("no_dialog")
        logWindow(userId, dad2, "event=show_requested, step=$window")
        return dialog.setOnShownListener {
            logWindow(userId, dad2, "event=shown, step=$window")
        }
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
            .setTitle("Робоче навантаження")
            .setCancelable(false)
            .setShowCloseButton(false)
        return when (step) {
            Step.QUESTION -> dialog
                .setMessage("Наскільки завантажений ваш робочий день?")
                .setSingleChoice(
                    Level.values().map { MessageDialogChoice(it.name, it.uiTitle) },
                    selected?.name,
                    selectionHint = "Спочатку виберіть один із варіантів відповіді"
                ) { selected = Level.valueOf(it) }
                .setOnConfirmAction("Далі") { answer(null) }
            Step.OFFER -> dialog
                .setMessage("Хочете отримувати додаткові візити й більше заробляти?")
                .setOnConfirmAction("Так") { answer(true) }
                .setOnCancelAction("Ні") { answer(false) }
            Step.THANKS -> dialog
                .setMessage("Дякуємо! Ми передамо вашу заявку керівництву та спробуємо підібрати для вас додаткові візити.")
                .setOnConfirmAction("Гаразд") { step = Step.DONE }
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

        @JvmStatic
        fun logWindow(userId: Int, dad2: Long, details: String) {
            Globals.writeToMLOG("INFO", "WorkloadSurvey",
                "tp=${LogRealm.WORKLOAD_SURVEY_THEME}, userId=$userId, dad2=$dad2, $details")
        }

        fun cooldownDetails(lastAnswer: Long, now: Long): String = runCatching {
            val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
                .withZone(ZoneId.of("Europe/Kiev"))
            val last = Instant.ofEpochSecond(lastAnswer)
            "lastAnswerKyiv=${time.format(last)}, nowKyiv=${time.format(Instant.ofEpochSecond(now))}, " +
                "nextAllowedKyiv=${time.format(last.plusSeconds(INTERVAL_SECONDS))}"
        }.getOrElse { "lastAnswerSec=$lastAnswer, nowSec=$now" }

        fun isOwnVisit(userId: Int, performerId: Int) = userId > 0 && userId == performerId

        fun hasTwentiethReport(reportDate20Ms: Long?, reportCount: Int?) =
            (reportDate20Ms ?: 0L) > 0L || (reportCount ?: 0) >= 20

        fun isDue(lastAnswer: Long, now: Long) = lastAnswer <= 0 || now - lastAnswer >= INTERVAL_SECONDS

        fun draftLevel(comment: String?): Level? = when {
            comment == null -> null
            Level.LOTS.logTitle in comment || "Маю багато вільного часу" in comment -> Level.LOTS
            Level.SOME.logTitle in comment || "Маю трохи вільного часу" in comment -> Level.SOME
            else -> null
        }
    }
}
