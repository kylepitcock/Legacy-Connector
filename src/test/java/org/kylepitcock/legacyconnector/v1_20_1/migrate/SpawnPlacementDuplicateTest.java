package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;

class SpawnPlacementDuplicateTest {
    @Test
    void duplicatePlacementRegistrationIsIgnored() {
        InvocationTargetException duplicate = new InvocationTargetException(
                new IllegalStateException("Duplicate registration for type example:mob"));

        assertDoesNotThrow(() -> EntityCompat.ignoreDuplicateSpawnPlacement(duplicate));
    }

    @Test
    void unrelatedRegistrationFailureStillPropagates() {
        InvocationTargetException failure = new InvocationTargetException(new IllegalArgumentException("bad predicate"));

        assertThrows(IllegalStateException.class, () -> EntityCompat.ignoreDuplicateSpawnPlacement(failure));
    }
}