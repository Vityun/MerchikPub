package ua.com.merchik.merchik.Activities;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class CoordOnMapProbeTest {
    @Test public void rawChunksPreserveExactTextAndUnicodeAtTheBoundary() {
        String raw = "{\n " + String.join("", Collections.nCopies(896, "a")) + "\uD83D\uDE00" + " : 1.00e+02 }\r\n";
        List<String> chunks = new ArrayList<>();
        CoordOnMapProbe.logChunks(raw, (part, chunk) -> {
            assertEquals(chunks.size() + 1, part.intValue());
            assertFalse(Character.isHighSurrogate(chunk.charAt(chunk.length() - 1)));
            chunks.add(chunk);
        });
        assertEquals(2, chunks.size());
        assertEquals(raw, String.join("", chunks));
    }

    @Test public void emptyResponseProducesOneEmptyLogEntry() {
        List<String> chunks = new ArrayList<>();
        CoordOnMapProbe.logChunks("", (part, chunk) -> chunks.add(chunk));
        assertEquals(Collections.singletonList(""), chunks);
    }


    @Test public void reportsMixedTypesAndNullWithoutLoggingValues() {
        String report = CoordOnMapProbe.describe(JsonParser.parseString(
                "{\"state\":true,\"list\":[{\"lat\":\"50.12345\",\"name\":\"private\"},{\"lat\":null,\"id\":63421}]}"));
        assertTrue(report.contains("state=true"));
        assertTrue(report.contains("$.list: array[2]"));
        assertTrue(report.contains("$.list[].lat: string | null"));
        assertTrue(report.contains("$.list[].id: number"));
        assertFalse(report.contains("50.12345"));
        assertFalse(report.contains("63421"));
        assertFalse(report.contains("private"));
    }

    @Test public void distinguishesEmptyListAndAuthorizationFailure() {
        JsonObject empty = JsonParser.parseString("{\"state\":true,\"list\":[]}").getAsJsonObject();
        assertFalse(CoordOnMapProbe.failed(empty));
        assertTrue(CoordOnMapProbe.describe(empty).contains("$.list: array[0]"));
        assertTrue(CoordOnMapProbe.failed(JsonParser.parseString("{\"state\":false}")));
        assertTrue(CoordOnMapProbe.failed(JsonParser.parseString("{\"need_auth\":1}")));
        assertTrue(CoordOnMapProbe.failed(null));
    }
}
