package ua.com.merchik.merchik.data;

public final class LimitedTarReply {
    private static final int AUTHOR_ID = 254027;
    public static final int MAX_LENGTH = 300;

    private String text = "";
    private int length;

    private LimitedTarReply() {}

    public static LimitedTarReply forAuthor(int authorId) {
        return authorId == AUTHOR_ID ? new LimitedTarReply() : null;
    }

    public void setText(String text) {
        this.text = text;
        length = text.codePointCount(0, text.length());
    }

    public String getText() {
        return text;
    }

    public int getLength() {
        return length;
    }

    public int excess() {
        return Math.max(0, length - MAX_LENGTH);
    }
}
