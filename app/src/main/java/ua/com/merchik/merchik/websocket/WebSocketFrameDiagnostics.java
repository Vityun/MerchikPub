package ua.com.merchik.merchik.websocket;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.util.regex.Pattern;

/** Error-only inspection. Never write the raw frame or chat contents to m_log. */
final class WebSocketFrameDiagnostics {
    private static final Pattern NAME = Pattern.compile("[a-zA-Z_][a-zA-Z0-9_.:-]{0,63}");
    private static final int MAX_SHAPE = 1600;
    private final StringBuilder event = new StringBuilder();
    private final StringBuilder shape = new StringBuilder();

    static String describe(String text, RuntimeException error) {
        WebSocketFrameDiagnostics diagnostic = new WebSocketFrameDiagnostics();
        // A streaming reader can still describe the prefix of an incomplete frame.
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            diagnostic.read(reader, 0);
            if (reader.peek() != JsonToken.END_DOCUMENT) diagnostic.shape.append(" <trailing data>");
        } catch (IOException | RuntimeException ignored) {
            diagnostic.shape.append("<invalid>");
        }
        return "invalid frame: " + error.getClass().getSimpleName()
                + (diagnostic.event.length() == 0 ? " event=unknown" : diagnostic.event.toString())
                + " chars=" + text.length() + " detail=" + detail(error)
                + " structure=" + diagnostic.shape;
    }

    private void read(JsonReader reader, int depth) throws IOException {
        JsonToken token = reader.peek();
        boolean object = token == JsonToken.BEGIN_OBJECT;
        if (!object && token != JsonToken.BEGIN_ARRAY) {
            shape.append(token);
            reader.skipValue();
            return;
        }
        if (depth >= 6) {
            shape.append(object ? "{...}" : "[...]");
            reader.skipValue();
            return;
        }
        if (object) reader.beginObject();
        else reader.beginArray();
        shape.append(object ? '{' : '[');
        int count = 0;
        while (reader.hasNext()) {
            if (shape.length() >= MAX_SHAPE || (!object && count == 3)) {
                shape.append(",...");
                while (reader.hasNext()) reader.skipValue();
                break;
            }
            if (count++ > 0) shape.append(',');
            if (object) {
                String name = reader.nextName();
                shape.append(NAME.matcher(name).matches() ? name : "?").append(':');
                if (depth == 0 && isEventField(name) && reader.peek() == JsonToken.STRING) {
                    String value = reader.nextString();
                    if (NAME.matcher(value).matches()) event.append(' ').append(name).append('=').append(value);
                    shape.append("STRING");
                    continue;
                }
            }
            read(reader, depth + 1);
        }
        if (object) reader.endObject();
        else reader.endArray();
        shape.append(object ? '}' : ']');
    }

    private static boolean isEventField(String name) {
        return "action".equals(name) || "mod".equals(name) || "act".equals(name)
                || "type".equals(name) || "event".equals(name);
    }

    private static String detail(RuntimeException error) {
        Throwable cause = error.getCause() != null ? error.getCause() : error;
        // NumberFormatException quotes the actual input, which can be a private message.
        String message = cause instanceof NumberFormatException ? "invalid number (value redacted)" : cause.getMessage();
        if (message == null) return cause.getClass().getSimpleName();
        if (message.length() > 640) message = message.substring(0, 640) + "...";
        return (cause == error ? "" : cause.getClass().getSimpleName() + ": ")
                + message.replace('\r', ' ').replace('\n', ' ');
    }
}
