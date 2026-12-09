package ua.com.merchik.merchik.Utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class ClientPhotoSizePolicy {
    private static final int DEFAULT_SIDE = 1000;

    private ClientPhotoSizePolicy() {}

    public static int maxSide(String amount) {
        if (amount != null) {
            try {
                BigDecimal value = new BigDecimal(amount.trim());
                if (value.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) >= 0) return Integer.MAX_VALUE;
                if (value.compareTo(BigDecimal.valueOf(5, 1)) >= 0)
                    return value.setScale(0, RoundingMode.HALF_UP).intValueExact();
            } catch (NumberFormatException ignored) {
                // Missing or unusable configuration uses the server default.
            }
        }
        return DEFAULT_SIDE;
    }

    static int fittedSide(int side, int longest, int limit) {
        return longest <= limit ? side : (int) Math.max(1L, ((long) side * limit + longest / 2) / longest);
    }

    static int sampleSize(int longest, int limit) {
        return Integer.highestOneBit(Math.max(1, longest / limit));
    }
}
