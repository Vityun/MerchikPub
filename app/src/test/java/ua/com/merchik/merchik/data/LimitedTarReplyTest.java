package ua.com.merchik.merchik.data;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.*;

public class LimitedTarReplyTest {
    @Test public void onlyTheSignedInAuthorIsLimited() {
        assertNull(LimitedTarReply.forAuthor(0));
        assertNull(LimitedTarReply.forAuthor(254026));
        assertNull(LimitedTarReply.forAuthor(254028));
        assertNotNull(LimitedTarReply.forAuthor(254027));
    }

    @Test public void countsSpacesAndKeepsTheFirstExtraCharacter() {
        LimitedTarReply reply = LimitedTarReply.forAuthor(254027);
        String text = " " + repeat('x', 298);
        reply.setText(text);
        assertEquals(299, reply.getLength());
        assertEquals(0, reply.excess());
        reply.setText(text + " ");
        assertEquals(300, reply.getLength());
        assertEquals(0, reply.excess());
        reply.setText(text + "  ");
        assertEquals(301, reply.getLength());
        assertEquals(1, reply.excess());
        assertEquals(text + "  ", reply.getText());
    }

    @Test public void pastingThenCorrectingDoesNotTruncateOrCarryIntoAnotherReply() {
        LimitedTarReply reply = LimitedTarReply.forAuthor(254027);
        String paste = repeat('x', 1300);
        reply.setText(paste);
        assertEquals(1000, reply.excess());
        assertEquals(paste, reply.getText());
        assertEquals("", LimitedTarReply.forAuthor(254027).getText());
        reply.setText(repeat('x', 300));
        assertEquals(0, reply.excess());
        reply.setText("");
        assertEquals(0, reply.getLength());
        assertEquals(0, reply.excess());
    }

    @Test public void countsNewlinesPunctuationAndSupplementaryCharacters() {
        LimitedTarReply reply = LimitedTarReply.forAuthor(254027);
        reply.setText(repeat('x', 297) + "\n!\uD83D\uDE00");
        assertEquals(300, reply.getLength());
        assertEquals(0, reply.excess());
    }

    private static String repeat(char c, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, c);
        return new String(chars);
    }
}
