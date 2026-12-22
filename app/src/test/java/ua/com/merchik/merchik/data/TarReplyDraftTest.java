package ua.com.merchik.merchik.data;

import org.junit.Test;

import static org.junit.Assert.*;

public class TarReplyDraftTest {
    @Test public void hintWaitsForTenTypedCharactersButOnlyLettersAndDigitsCountTowardMinimum() {
        TarReplyDraft draft = new TarReplyDraft(252634);
        assertEquals(0, draft.remainingForHint(false));
        draft.setText("12345678😀");
        assertEquals(0, draft.remainingForHint(false));
        draft.setText("12345678😀 ");
        assertEquals(12, draft.remainingForHint(false));
        assertFalse(draft.canSave());
        draft.setText("12345678");
        assertEquals(0, draft.remainingForHint(false));
    }

    @Test public void earlySaveRevealsHintUntilMinimumIsMet() {
        TarReplyDraft draft = new TarReplyDraft(254027);
        assertEquals(20, draft.remainingForHint(true));
        draft.setText("Фото");
        assertEquals(16, draft.remainingForHint(true));
        assertFalse(draft.canSave());
        draft.setText("12345678901234567890");
        assertEquals(0, draft.remainingForHint(true));
        assertEquals(0, draft.remainingForHint(false));
        assertTrue(draft.canSave());
    }

    @Test public void spacesAndPunctuationCannotCompleteAShortReply() {
        TarReplyDraft draft = new TarReplyDraft(252634);
        assertFalse(draft.canSave());
        assertEquals(20, TarReplyDraft.missingCharacters(null));

        String text = "Фото вітрини додано.";
        assertEquals(20, text.length());
        draft.setText(text);
        assertEquals(3, TarReplyDraft.missingCharacters(draft.getText()));
        assertFalse(draft.canSave());
        assertEquals(text, draft.getText());
    }

    @Test public void countsLettersAndDigitsAcrossPasteAndDeletion() {
        TarReplyDraft draft = new TarReplyDraft(252634);
        String text = "ЇєґІяАБВГД 12345 test";
        draft.setText(text + "\n\t\u00A0—.,!@#_’'ʼ😀");
        assertEquals(1, TarReplyDraft.missingCharacters(draft.getText()));
        assertFalse(draft.canSave());
        draft.setText(draft.getText() + "0");
        assertTrue(draft.canSave());
        draft.setText(text);
        assertFalse(draft.canSave());
        draft.setText("а".repeat(301));
        assertTrue(draft.canSave());
        assertEquals(0, TarReplyDraft.missingCharacters(draft.getText()));
    }

    @Test public void authorLimitStillCountsAllCodePointsIncludingSpecialCharacters() {
        TarReplyDraft draft = new TarReplyDraft(254027);
        draft.setText("а".repeat(19) + "!");
        assertFalse(draft.canSave());
        String atLimit = "а".repeat(20) + ".".repeat(279) + "😀";
        draft.setText(atLimit);
        assertTrue(draft.canSave());
        draft.setText(atLimit + " ");
        assertFalse(draft.canSave());
        assertEquals(1, draft.getLengthLimit().excess());
        assertEquals(atLimit + " ", draft.getText());
    }
}
