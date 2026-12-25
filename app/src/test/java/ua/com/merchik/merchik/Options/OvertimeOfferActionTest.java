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

    @Test public void acceptedVitmarkOfferRecordsTheVisitAndRoundedTimes() {
        visit.setCode_dad2(1041226031282061812L);
        visit.setVisit_end_dt(visit.getVisit_start_dt() + 193 * 60 + 10);
        Offer offer = ready(snapshot().forCheck(null, false), "78");
        long chosenAt = offer.end + 20;
        LogDB event = offer.choiceEvent(chosenAt, "test-session", false);
        assertEquals(Long.valueOf(visit.getCode_dad2()), event.getObj_id());
        assertEquals(String.valueOf(visit.getCode_dad2()), event.getCode_dad2());
        assertEquals(Integer.valueOf(1378), event.getTp());
        assertEquals(Integer.valueOf(42), event.getAuthor());
        assertEquals("9382", event.getClient_id());
        assertEquals(Integer.valueOf(17), event.getAddr_id());
        assertEquals(Long.valueOf(chosenAt), event.getDt_action());
        assertEquals("test-session", event.getSession());
        assertNull(event.getDt());
        assertEquals("1", event.getObj_id2());
        assertEquals("ПЕРЕШЕЛ к оформлению переработки. План: 78 мин. Порог Витмарка (+30%): "
                + "101 мин. Факт: 193 мин. Переработка сверх плана: 115 мин.", event.getComments());
    }

    @Test public void otherClientOmitsThresholdAndMeasuresOvertimeAgainstPlanNotAverage() {
        visit.setClient_id("42");
        Offer offer = ready(snapshot().forCheck(null, false), "30.5");
        offer.baselineSeconds = OvertimeOfferPolicy.plannedSeconds("40");
        assertEquals("ПЕРЕШЕЛ к оформлению переработки. План: 31 мин. Факт: 50 мин. "
                + "Переработка сверх плана: 20 мин.", offer.choiceEvent(4100, null, false).getComments());
    }

    @Test public void declinedOfferRecordsOnlyTheNegativeAnswerAndSameCalculation() {
        Offer offer = ready(snapshot().forCheck(null, true), "30");
        LogDB accepted = offer.choiceEvent(4100, null, false);
        LogDB declined = offer.choiceEvent(4200, null, true);
        assertEquals("1", accepted.getObj_id2());
        assertEquals("0", declined.getObj_id2());
        assertEquals("ОТКАЗАЛСЯ от оформлению переработки" +
                accepted.getComments().substring(accepted.getComments().indexOf(". План:")), declined.getComments());
        assertEquals(Long.valueOf(visit.getCode_dad2()), declined.getObj_id());
        assertEquals(String.valueOf(visit.getCode_dad2()), declined.getCode_dad2());
        assertEquals(Integer.valueOf(1378), declined.getTp());
        assertEquals(Long.valueOf(4200L), declined.getDt_action());
        assertNull(declined.getDt());
    }

    @Test public void onlyReadyOffersCanRecordAChoice() {
        Offer workEnd = snapshot().forCheck(null, false);
        assertNull(workEnd.choiceEvent(4100, null, false));
        assertNull(workEnd.choiceEvent(4100, null, true));
        ready(workEnd, "30");
        assertNotNull(workEnd.choiceEvent(4100, null, false));
        assertNotNull(workEnd.choiceEvent(4100, null, true));
        workEnd.status = "done";
        assertNull(workEnd.choiceEvent(4100, null, false));
        assertNull(workEnd.choiceEvent(4100, null, true));
        Offer reopened = ready(snapshot().forCheck(workEnd, true), "30");
        assertNotNull(reopened.choiceEvent(4200, null, true));
    }

    @Test public void deferredWorkEndSurvivesRestartAndPressWhileWaitingForTheAverage() {
        Offer pending = snapshot().forCheck(null, true);
        assertSame(pending, snapshot().forCheck(pending, false));
        Gson gson = new Gson();
        Offer restored = gson.fromJson(gson.toJson(pending), Offer.class);
        Offer resumed = snapshot().forCheck(restored, true);
        assertTrue(resumed.fromWorkEnd);
        assertNotNull(ready(resumed, "30").choiceEvent(4100, null, false));
    }

    @Test public void legacySavedOfferWithoutKnownOriginCanRecordAChoice() {
        Gson gson = new Gson();
        JsonObject oldOffer = gson.toJsonTree(ready(snapshot().forCheck(null, false), "30")).getAsJsonObject();
        oldOffer.remove("fromWorkEnd");
        Offer restored = gson.fromJson(oldOffer, Offer.class);
        assertNotNull(snapshot().forCheck(restored, true).choiceEvent(4100, null, false));
    }

    @Test public void releaseOfferRestoresAllFieldsAndWritesOnlyStableKeys() {
        visit.setCode_dad2(1041226031282061812L);
        Gson gson = new Gson();
        Offer restored = gson.fromJson("{\"a\":42,\"b\":1041226031282061812,\"c\":\"9382\","
                + "\"d\":17,\"e\":998,\"f\":1000,\"g\":4000,\"h\":1800,\"i\":2400,"
                + "\"j\":\"ready\",\"k\":true}", Offer.class);

        assertSame(restored, snapshot().forCheck(restored, true));
        assertEquals("ready", restored.status);
        assertTrue(restored.fromWorkEnd);
        assertEquals(1800, restored.planSeconds.intValueExact());
        assertEquals(2400, restored.baselineSeconds.intValueExact());
        JsonObject saved = gson.toJsonTree(restored).getAsJsonObject();
        assertEquals(java.util.Set.of("userId", "dad2", "clientId", "addrId", "themeId", "start",
                "end", "planSeconds", "baselineSeconds", "status", "fromWorkEnd"), saved.keySet());
        assertEquals(visit.getCode_dad2(), saved.get("dad2").getAsLong());
    }
}
