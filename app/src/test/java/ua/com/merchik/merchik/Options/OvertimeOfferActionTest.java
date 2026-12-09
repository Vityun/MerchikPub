package ua.com.merchik.merchik.Options;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.Test;
import ua.com.merchik.merchik.Options.OvertimeOfferManager.Offer;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;

import static org.junit.Assert.*;

public class OvertimeOfferActionTest {
    private final WpDataDB visit = new WpDataDB();

    public OvertimeOfferActionTest() {
        visit.setCode_dad2(12345L);
        visit.setClient_id("9382");
        visit.setAddr_id(17);
        visit.setTheme_id(998);
        visit.setVisit_start_dt(1000);
        visit.setVisit_end_dt(4000);
    }

    private Offer snapshot() { return Offer.fromFinishedVisit(42, visit); }

    @Test public void alreadyFinishedVisitNeedsNoLocalWorkEndEvent() {
        Offer offer = snapshot().forCheck(null, true);
        assertEquals("pending", offer.status);
        assertEquals(3000L, offer.end - offer.start);
        assertEquals(visit.getCode_dad2(), offer.dad2);
    }

    @Test public void unfinishedOrZeroLengthVisitIsNotOffered() {
        visit.setVisit_end_dt(0);
        assertNull(snapshot());
        visit.setVisit_end_dt(visit.getVisit_start_dt());
        assertNull(snapshot());
    }

    @Test public void onlyAnExplicitPressReopensADismissedOrSkippedOffer() {
        Offer previous = snapshot();
        previous.status = "done";
        assertNull(snapshot().forCheck(previous, false));
        Offer nextPress = snapshot().forCheck(previous, true);
        assertNotSame(previous, nextPress);
        assertEquals("pending", nextPress.status);
    }

    @Test public void pressesSharePendingRequestAndReadyOfferForTheSameVisit() {
        Offer previous = snapshot();
        assertSame(previous, snapshot().forCheck(previous, true));
        previous.status = "ready";
        assertSame(previous, snapshot().forCheck(previous, true));
        assertSame(previous, snapshot().forCheck(previous, false));
    }

    @Test public void changedWorkTimesOrAccountCannotReuseAnOldResult() {
        Offer previous = snapshot();
        assertFalse(previous.sameVisit(Offer.fromFinishedVisit(43, visit)));
        visit.setVisit_end_dt(5000);
        Offer newTimes = snapshot();
        assertFalse(previous.sameVisit(newTimes));
        assertSame(newTimes, newTimes.forCheck(previous, true));
    }

    private Offer ready(Offer offer, String planMinutes) {
        offer.status = "ready";
        offer.planSeconds = OvertimeOfferPolicy.plannedSeconds(planMinutes);
        return offer;
    }

    @Test public void vitmarkShownEventCapturesTheVisitAndExactThresholdAtDisplayTime() {
        visit.setCode_dad2(1041226031282061812L);
        visit.setVisit_end_dt(visit.getVisit_start_dt() + 193 * 60 + 10);
        Offer offer = ready(snapshot().forCheck(null, false), "78");
        long shownAt = offer.end + 20;
        LogDB event = offer.workEndShownEvent(shownAt, "test-session");
        assertEquals(Long.valueOf(visit.getCode_dad2()), event.getObj_id());
        assertEquals(Integer.valueOf(1378), event.getTp());
        assertEquals(Integer.valueOf(42), event.getAuthor());
        assertEquals("9382", event.getClient_id());
        assertEquals(Integer.valueOf(17), event.getAddr_id());
        assertEquals(Long.valueOf(shownAt), event.getDt_action());
        assertEquals("test-session", event.getSession());
        assertNull(event.getDt());
        assertEquals("Показано предложение оформить переработку. План: 78 мин. Порог Витмарка (+30%): "
                + "101 мин 24 с. Факт: 193 мин 10 с. Переработка сверх плана: 115 мин 10 с.", event.getComments());
    }

    @Test public void otherClientOmitsThresholdAndMeasuresOvertimeAgainstPlanNotAverage() {
        visit.setClient_id("42");
        Offer offer = ready(snapshot().forCheck(null, false), "30.5");
        offer.baselineSeconds = OvertimeOfferPolicy.plannedSeconds("40");
        assertEquals("Показано предложение оформить переработку. План: 30 мин 30 с. Факт: 50 мин. "
                + "Переработка сверх плана: 19 мин 30 с.", offer.workEndShownEvent(4100, null).getComments());
    }

    @Test public void onlyTheWorkEndPresentationCanProduceAnEvent() {
        Offer workEnd = snapshot().forCheck(null, false);
        assertNull(workEnd.workEndShownEvent(4100, null));
        ready(workEnd, "30");
        assertNotNull(workEnd.workEndShownEvent(4100, null));
        workEnd.status = "done";
        assertNull(workEnd.workEndShownEvent(4100, null));
        Offer reopened = ready(snapshot().forCheck(workEnd, true), "30");
        assertNull(reopened.workEndShownEvent(4200, null));
        Offer imported = ready(snapshot().forCheck(null, true), "30");
        assertNull(imported.workEndShownEvent(4300, null));
    }

    @Test public void deferredWorkEndSurvivesRestartAndPressWhileWaitingForTheAverage() {
        Offer pending = snapshot().forCheck(null, true);
        assertSame(pending, snapshot().forCheck(pending, false));
        Gson gson = new Gson();
        Offer restored = gson.fromJson(gson.toJson(pending), Offer.class);
        Offer resumed = snapshot().forCheck(restored, true);
        assertNotNull(ready(resumed, "30").workEndShownEvent(4100, null));
    }

    @Test public void legacySavedOfferWithoutKnownOriginDoesNotWriteAnEvent() {
        Gson gson = new Gson();
        JsonObject oldOffer = gson.toJsonTree(ready(snapshot().forCheck(null, false), "30")).getAsJsonObject();
        oldOffer.remove("fromWorkEnd");
        Offer restored = gson.fromJson(oldOffer, Offer.class);
        assertNull(snapshot().forCheck(restored, true).workEndShownEvent(4100, null));
    }
}
