package ua.com.merchik.merchik.Utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import ua.com.merchik.merchik.Globals;

import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

/** Prepares new photos only. The upload queue must always use the already saved bytes. */
public final class ClientPhotoFile {
    private ClientPhotoFile() {}

    private static int limit(String clientId) {
        String amount = null;
        try {
            if (SQL_DB != null && clientId != null && !clientId.isEmpty())
                amount = SQL_DB.clientDossierDao().photoSideAmount(clientId);
        } catch (RuntimeException e) {
            Globals.writeToMLOG("ERROR", "ClientPhotoFile/limit", e.getClass().getSimpleName());
        }
        return ClientPhotoSizePolicy.maxSide(amount);
    }

    public static File prepareCamera(File source, String clientId) throws IOException {
        File prepared = prepare(source, clientId, true);
        // Same directory: on Android rename atomically replaces the captured file, preserving its path.
        if (!source.equals(prepared) && !prepared.renameTo(source)) {
            prepared.delete();
            throw new IOException("Cannot replace captured photo");
        }
        return source;
    }

    static File prepareGalleryCopy(File copy, String clientId) throws IOException {
        return prepare(copy, clientId, false);
    }

    private static File prepare(File source, String clientId, boolean camera) throws IOException {
        if (source == null || !source.isFile() || source.length() == 0) throw new IOException("Missing photo");
        int limit = limit(clientId);
        String path = source.getAbsolutePath();
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, opts);
        int width = opts.outWidth, height = opts.outHeight;
        if (width <= 0 || height <= 0) throw new IOException("Invalid image dimensions");
        int longest = Math.max(width, height);
        if (longest <= limit && !camera) return source;
        Matrix orientation = orientation(source);
        if (longest <= limit && orientation.isIdentity()) return source;

        opts.inJustDecodeBounds = false;
        opts.inSampleSize = ClientPhotoSizePolicy.sampleSize(longest, limit);
        Bitmap bitmap = null, output = null;
        File temp = null;
        boolean complete = false;
        try {
            bitmap = BitmapFactory.decodeFile(path, opts);
            if (bitmap == null) throw new IOException("Cannot decode photo");
            Matrix transform = new Matrix();
            transform.setScale((float) ClientPhotoSizePolicy.fittedSide(width, longest, limit) / bitmap.getWidth(),
                    (float) ClientPhotoSizePolicy.fittedSide(height, longest, limit) / bitmap.getHeight());
            transform.postConcat(orientation);
            output = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), transform, true);
            temp = File.createTempFile("prepared_", ".jpg", source.getAbsoluteFile().getParentFile());
            try (FileOutputStream stream = new FileOutputStream(temp)) {
                if (!output.compress(Bitmap.CompressFormat.JPEG, 90, stream)) throw new IOException("Cannot encode photo");
            }
            complete = true;
            return temp;
        } catch (OutOfMemoryError e) {
            throw new IOException("Insufficient memory for photo", e);
        } finally {
            if (output != null && output != bitmap) output.recycle();
            if (bitmap != null) bitmap.recycle();
            if (!complete && temp != null) temp.delete();
        }
    }

    private static Matrix orientation(File source) {
        Matrix matrix = new Matrix();
        try {
            ExifInterface exif = new ExifInterface(source.getAbsolutePath());
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.setScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_180: matrix.setRotate(180); break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.setScale(1, -1); break;
                case ExifInterface.ORIENTATION_TRANSPOSE: matrix.setScale(-1, 1); matrix.postRotate(270); break;
                case ExifInterface.ORIENTATION_ROTATE_90: matrix.setRotate(90); break;
                case ExifInterface.ORIENTATION_TRANSVERSE: matrix.setScale(-1, 1); matrix.postRotate(90); break;
                case ExifInterface.ORIENTATION_ROTATE_270: matrix.setRotate(270); break;
                default: break;
            }
        } catch (IOException ignored) {
            // Decodable formats without EXIF need no orientation transform.
        }
        return matrix;
    }

    public static Bitmap orientedPreview(File source, Bitmap preview) {
        if (preview == null) return null;
        Matrix orientation = orientation(source);
        return orientation.isIdentity() ? preview : Bitmap.createBitmap(preview, 0, 0,
                preview.getWidth(), preview.getHeight(), orientation, true);
    }
}
