package ua.com.merchik.merchik.Utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static ua.com.merchik.merchik.Utils.ClientPhotoSizePolicy.*;

public class ClientPhotoSizePolicyTest {
    @Test public void roundsLikePhpAndUsesOneDefault() {
        for (String value : new String[]{null, "", " ", "n/a", "NaN", "0", "-4000", "0.49"})
            assertEquals(1000, maxSide(value));
        assertEquals(1, maxSide("0.50"));
        assertEquals(3000, maxSide("3000.00"));
        assertEquals(4000, maxSide(" 3999.50 "));
        assertEquals(1001, maxSide("1001.49"));
        assertEquals(Integer.MAX_VALUE, maxSide("1e200"));
    }

    @Test public void fitsTheLongSideOfAnyOrientationWithoutUpscaling() {
        dimensions(4032, 3024, 1000, 1000, 750);
        dimensions(3024, 4032, 3000, 2250, 3000);
        dimensions(8000, 6000, 4000, 4000, 3000);
        dimensions(1000, 217, 1000, 1000, 217);
        dimensions(360, 640, 4000, 360, 640);
        dimensions(2048, 2048, 1000, 1000, 1000);
        dimensions(1, 20000, 1000, 1, 1000);
        dimensions(Integer.MAX_VALUE, Integer.MAX_VALUE, 4000, 4000, 4000);
    }

    @Test public void decodesAtTheLargestPowerOfTwoThatStillMeetsTheTarget() {
        assertEquals(4, sampleSize(4032, 1000));
        assertEquals(1, sampleSize(4032, 3000));
        assertEquals(2, sampleSize(6000, 3000));
        assertEquals(1, sampleSize(200, 1000));
    }

    private static void dimensions(int width, int height, int limit, int wantWidth, int wantHeight) {
        int longest = Math.max(width, height);
        assertEquals(wantWidth, fittedSide(width, longest, limit));
        assertEquals(wantHeight, fittedSide(height, longest, limit));
    }
}
