package org.kylepitcock.legacyconnector.compat.jdk;

import java.util.UUID;

/** UUID parsing as used by Java 8 mods, including its oversized component behavior. */
public final class UuidCompat {
    private UuidCompat() {}

    public static UUID fromString(String value) {
        String[] parts = value.split("-");
        if (parts.length != 5) throw new IllegalArgumentException("Invalid UUID string: " + value);
        long[] numbers = new long[5];
        for (int i = 0; i < parts.length; i++) numbers[i] = Long.decode("0x" + parts[i]);
        return new UUID((numbers[0] << 32) | (numbers[1] << 16) | numbers[2],
                (numbers[3] << 48) | numbers[4]);
    }
}
