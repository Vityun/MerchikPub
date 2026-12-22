package ua.com.merchik.merchik.data;

public final class TarReplyDraft {
    public static final int MIN_LENGTH = 20;
    private static final int HINT_THRESHOLD = 10;

    private final LimitedTarReply lengthLimit;
    private String text = "";

    public TarReplyDraft(int authorId) {
        lengthLimit = LimitedTarReply.forAuthor(authorId);
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
        if (lengthLimit != null) lengthLimit.setText(this.text);
    }

    public String getText() {
        return text;
    }

    public LimitedTarReply getLengthLimit() {
        return lengthLimit;
    }

    public boolean canSave() {
        return missingCharacters(text) == 0 && (lengthLimit == null || lengthLimit.excess() == 0);
    }

    public int remainingForHint(boolean saveAttempted) {
        if (!saveAttempted && text.codePointCount(0, text.length()) < HINT_THRESHOLD) return 0;
        return missingCharacters(text);
    }

    public static int missingCharacters(String text) {
        int missing = MIN_LENGTH;
        if (text == null) return missing;

        for (int i = 0; i < text.length() && missing > 0; ) {
            int codePoint = text.codePointAt(i);
            // The Ukrainian apostrophe U+02BC is classified as a modifier letter.
            if (codePoint != '\u02BC' && Character.isLetterOrDigit(codePoint)) missing--;
            i += Character.charCount(codePoint);
        }
        return missing;
    }
}
