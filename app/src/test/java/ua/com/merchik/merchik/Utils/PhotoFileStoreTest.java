package ua.com.merchik.merchik.Utils;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

public class PhotoFileStoreTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    private static byte[] payload() {
        byte[] bytes = new byte[150_000];
        new Random(17).nextBytes(bytes);
        bytes[0] = (byte) 0xff;
        bytes[1] = (byte) 0xd8;
        bytes[2] = (byte) 0xff;
        return bytes;
    }

    @Test public void savesLargeResponseByteForByteWithOrWithoutLength() throws Exception {
        File target = folder.newFile("photo.jpg");
        byte[] original = payload();
        for (long length : new long[] {original.length, -1}) {
            original[1000]++;
            assertEquals(target.getAbsolutePath(), PhotoFileStore.save(
                    target, new ByteArrayInputStream(original), length));
            assertArrayEquals(original, Files.readAllBytes(target.toPath()));
        }
        assertEquals(1, folder.getRoot().list().length);
    }

    @Test public void interruptedDownloadKeepsPreviousFileAndRemovesPartialData() throws Exception {
        File target = folder.newFile("photo.jpg");
        byte[] previous = {1, 2, 3};
        Files.write(target.toPath(), previous);
        InputStream interrupted = new FilterInputStream(new ByteArrayInputStream(payload())) {
            int remaining = 70_000;
            @Override public int read(byte[] bytes, int offset, int length) throws IOException {
                if (remaining == 0) throw new IOException("connection reset");
                int read = super.read(bytes, offset, Math.min(remaining, length));
                remaining -= read;
                return read;
            }
        };
        assertThrows(IOException.class, () -> PhotoFileStore.save(target, interrupted, -1));
        assertArrayEquals(previous, Files.readAllBytes(target.toPath()));
        assertEquals(1, folder.getRoot().list().length);
    }

    @Test public void rejectsTruncatedEmptyAndNonImageResponses() {
        File target = new File(folder.getRoot(), "photo.jpg");
        byte[] original = payload();
        assertThrows(IOException.class, () -> PhotoFileStore.save(
                target, new ByteArrayInputStream(original), original.length + 1));
        for (String text : new String[] {"", "<html>Login</html>", "{\"state\":false}"}) {
            assertThrows(IOException.class, () -> PhotoFileStore.save(target,
                    new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), -1));
        }
        assertFalse(target.exists());
        assertEquals(0, folder.getRoot().list().length);
    }
}
