package ua.com.merchik.merchik.Activities.DetailedReportActivity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.com.merchik.merchik.Activities.DetailedReportActivity.WorkloadSurvey.Level
import ua.com.merchik.merchik.Activities.DetailedReportActivity.WorkloadSurvey.Step
import ua.com.merchik.merchik.data.RealmModels.LogDB
import ua.com.merchik.merchik.data.UploadToServ.LogUploadToServ

class WorkloadSurveyTest {
    @Test fun newPerformerWaitsForTwentiethReport() {
        assertFalse(WorkloadSurvey.hasTwentiethReport(null, null))
        assertFalse(WorkloadSurvey.hasTwentiethReport(0L, 0))
        assertFalse(WorkloadSurvey.hasTwentiethReport(null, 19))
        assertTrue(WorkloadSurvey.hasTwentiethReport(null, 20))
        assertTrue(WorkloadSurvey.hasTwentiethReport(null, 21))
    }

    @Test fun reportDateCanConfirmTheMilestoneWithoutACounter() {
        assertFalse(WorkloadSurvey.hasTwentiethReport(0L, null))
        assertTrue(WorkloadSurvey.hasTwentiethReport(1_700_000_000_000L, null))
    }

    @Test fun sevenFullDaysFromAnswer() {
        val answer = 1_800_000_000L
        assertTrue(WorkloadSurvey.isDue(0L, answer))
        assertFalse(WorkloadSurvey.isDue(answer, answer - 1))
        assertFalse(WorkloadSurvey.isDue(answer, answer + 604_799))
        assertTrue(WorkloadSurvey.isDue(answer, answer + 604_800))
    }

    @Test fun cooldownLogShowsKyivTimeUntilTheExactSevenDayBoundary() {
        assertEquals(
            "lastAnswerKyiv=2026-12-17 17:21:33, nowKyiv=2026-12-24 17:21:32, nextAllowedKyiv=2026-12-24 17:21:33",
            WorkloadSurvey.cooldownDetails(1_797_520_893L, 1_798_125_692L)
        )
    }

    @Test fun onlyVisitsAssignedToTheCurrentPerformer() {
        assertFalse(WorkloadSurvey.isOwnVisit(0, 0))
        assertFalse(WorkloadSurvey.isOwnVisit(23, 0))
        assertFalse(WorkloadSurvey.isOwnVisit(23, 24))
        assertTrue(WorkloadSurvey.isOwnVisit(23, 23))
    }

    @Test fun unansweredQuestionCannotFinishOrCreateRequest() {
        val survey = WorkloadSurvey()
        survey.submit(null) { _, _ -> error("No selection") }
        survey.selected = Level.LOTS
        survey.submit(true) { _, _ -> error("Offer not shown yet") }
        assertEquals(Step.QUESTION, survey.step)
    }

    @Test fun fourAnswersInDisplayOrderAndOnlyFirstTwoRequireAnOffer() {
        assertEquals(listOf(Level.LOTS, Level.SOME, Level.BUSY, Level.BALANCED), Level.values().toList())
        assertEquals(listOf(1L, 2L, 3L, 4L), Level.values().map { it.code })
        for (level in Level.values()) {
            val survey = WorkloadSurvey()
            survey.selected = level
            val saved = mutableListOf<Pair<Level, Boolean>>()
            val save: (Level, Boolean) -> Boolean = { answer, request -> saved.add(answer to request) }
            survey.submit(null, save)
            if (level == Level.LOTS || level == Level.SOME) {
                assertTrue(saved.isEmpty())
                assertEquals(Step.OFFER, survey.step)
                survey.submit(false, save)
            }
            assertEquals(Step.DONE, survey.step)
            assertEquals(listOf(level to false), saved)
        }
    }

    @Test fun confirmedOfferCreatesExactlyOneRequestEvenWithDoubleTaps() {
        val survey = WorkloadSurvey()
        survey.selected = Level.SOME
        val saved = mutableListOf<Pair<Level, Boolean>>()
        for (response in listOf(null, null, true, true, false)) {
            survey.submit(response) { answer, request -> saved.add(answer to request) }
        }
        assertEquals(listOf(Level.SOME to true), saved)
        assertEquals(Step.THANKS, survey.step)
    }

    @Test fun failedWriteLeavesOfferOpenForRetry() {
        val survey = WorkloadSurvey()
        survey.selected = Level.LOTS
        survey.submit(null) { _, _ -> error("Too early") }
        val result = runCatching { survey.submit(true) { _, _ -> error("Write failed") } }
        assertTrue(result.isFailure)
        assertEquals(Step.OFFER, survey.step)
        survey.submit(true) { _, request -> request }
        assertEquals(Step.THANKS, survey.step)
    }

    @Test fun answerFromAnotherVisitWhileOfferIsOpenDoesNotShowConfirmation() {
        val survey = WorkloadSurvey()
        survey.selected = Level.LOTS
        survey.submit(null) { _, _ -> error("Too early") }
        survey.submit(true) { _, _ -> false }
        assertEquals(Step.DONE, survey.step)
    }

    @Test fun allSixOutcomesAreReadyForBothLogSavePaths() {
        for (level in Level.values()) {
            val expectedLogTitle = when (level) {
                Level.LOTS -> "У меня много свободного времени"
                Level.SOME -> "У меня есть немного свободного времени"
                Level.BUSY -> "Свободного времени почти нет"
                Level.BALANCED -> "Меня устраивает текущая нагрузка"
            }
            val choices = if (level.hasFreeTime) listOf(true, false) else listOf(null)
            for (choice in choices) {
                val row = LogDB().apply { id = 15; author = 54; dt_action = 1_800_000_000L }
                val survey = WorkloadSurvey()
                survey.selected = level
                val save: (Level, Boolean) -> Boolean = { answer, request ->
                    answer.applyAnswer(row, request)
                    true
                }
                survey.submit(null, save)
                if (choice != null) survey.submit(choice, save)
                val suffix = when (choice) {
                    true -> ", хочу больше работать и зарабатывать."
                    false -> ", не хочу больше работать и зарабатывать."
                    null -> "."
                }
                assertNull(row.dt)
                assertEquals(54, row.author.toInt())
                assertEquals(1_800_000_000L, row.dt_action.toLong())
                for (upload in listOf(LogUploadToServ.forExchange(row, 1_800_000_001L),
                        LogUploadToServ.forVisitSnapshot(row))) {
                    assertEquals("777", upload.tp)
                    assertEquals(level.code.toString(), upload.obj_id)
                    assertEquals(if (choice == true) "1" else "0", upload.obj_id2)
                    assertEquals(expectedLogTitle + suffix, upload.comments)
                }
            }
        }
    }

    @Test fun legacyRequestsCanBeClassifiedWithoutGuessingUnknownAnswers() {
        assertEquals(Level.SOME, WorkloadSurvey.draftLevel("Заявка для НОПр. У меня есть немного свободного времени."))
        assertEquals(Level.LOTS, WorkloadSurvey.draftLevel("Заявка для НОПр. Маю багато вільного часу."))
        assertNull(WorkloadSurvey.draftLevel(null))
        assertNull(WorkloadSurvey.draftLevel("Другая заявка"))
    }
}
