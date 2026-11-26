package org.kylepitcock.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UuidCompatTest {
    @Test void preservesJava8OversizedGroups() {
        assertEquals(UUID.fromString("2857592a-562f-364d-88af-837a6b8f5a8c"),
                UuidCompat.fromString("28575920-a562b-e364d-388af-837a6b8f5a8c"));
    }

    @Test void supportsStandardAndShortGroupsButRejectsInvalidInputs() {
        var standard = "12345678-1234-abcd-9876-123456789abc";
        assertEquals(UUID.fromString(standard), UuidCompat.fromString(standard));
        assertEquals(UUID.fromString("00000001-0002-0003-0004-000000000005"), UuidCompat.fromString("1-2-3-4-5"));
        assertThrows(IllegalArgumentException.class, () -> UuidCompat.fromString("1-2-3-4"));
        assertThrows(IllegalArgumentException.class, () -> UuidCompat.fromString("1-2-3-4-z"));
        assertThrows(NullPointerException.class, () -> UuidCompat.fromString(null));
    }
}
