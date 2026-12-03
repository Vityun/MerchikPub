package ua.com.merchik.merchik.retrofit;

import com.google.gson.Gson;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ua.com.merchik.merchik.Utils.FaceValue;
import ua.com.merchik.merchik.data.RetrofitResponse.models.ReportPrepareServer;

/** Observe the existing streaming decoder; do not buffer or reparse large RP responses. */
public final class RpDownloadFaceCapture implements TypeAdapterFactory {
    private static final Pattern FACE = Pattern.compile("\\$\\.list\\[(\\d+)\\]\\.face");
    private static final ThreadLocal<RpDownloadFaceCapture.Scope> ACTIVE = new ThreadLocal<>();

    private static final class Scope {
        final JsonReader reader;
        final Map<Integer, String> faces = new LinkedHashMap<>();
        Scope(JsonReader reader) { this.reader = reader; }
    }

    static void observe(JsonReader reader, String raw) {
        Scope scope = ACTIVE.get();
        if (scope == null || scope.reader != reader) return;
        Matcher field = FACE.matcher(reader.getPath());
        if (field.matches() && FaceValue.exceedsInputLimit(raw))
            scope.faces.put(Integer.parseInt(field.group(1)), raw);
    }

    @Override public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
        if (type.getRawType() != ReportPrepareServer.class) return null;
        TypeAdapter<T> delegate = gson.getDelegateAdapter(this, type);
        return new TypeAdapter<T>() {
            @Override public T read(JsonReader in) throws IOException {
                Scope previous = ACTIVE.get();
                Scope scope = new Scope(in);
                ACTIVE.set(scope);
                try {
                    T result = delegate.read(in);
                    if (result != null)
                        ((ReportPrepareServer) result).setRawFaceCandidates(scope.faces);
                    return result;
                } finally {
                    if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous);
                }
            }

            @Override public void write(JsonWriter out, T value) throws IOException {
                delegate.write(out, value);
            }
        };
    }
}
