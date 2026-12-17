package ua.com.merchik.merchik.Utils;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Publish a download only after the complete response has been written. */
public final class PhotoFileStore {
    private PhotoFileStore() { }

    public static String save(File target, InputStream input, long contentLength) throws IOException {
        BufferedInputStream source = new BufferedInputStream(input);
        source.mark(12);
        byte[] header = new byte[12];
        new DataInputStream(source).readFully(header);
        if (!imageHeader(header)) throw new IOException("Photo response is not an image");
        source.reset();

        File temp = File.createTempFile("photo-", ".part", target.getParentFile());
        try {
            long written = 0;
            try (FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = source.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                    written += count;
                }
            }
            if (contentLength >= 0 && written != contentLength) throw new IOException("Incomplete photo");
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            return target.getAbsolutePath();
        } finally {
            temp.delete();
        }
    }

    // A login page or JSON error can arrive with HTTP 200. Check the signature without decoding pixels.
    private static boolean imageHeader(byte[] h) {
        return (h[0] == (byte) 0xff && h[1] == (byte) 0xd8 && h[2] == (byte) 0xff)
                || (h[0] == (byte) 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G')
                || (h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8')
                || (h[0] == 'B' && h[1] == 'M')
                || (h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P')
                || (h[4] == 'f' && h[5] == 't' && h[6] == 'y' && h[7] == 'p'
                    && ((h[8] == 'h' && h[9] == 'e') || (h[8] == 'a' && h[9] == 'v')
                    || (h[8] == 'm' && h[9] == 'i')));
    }
}
