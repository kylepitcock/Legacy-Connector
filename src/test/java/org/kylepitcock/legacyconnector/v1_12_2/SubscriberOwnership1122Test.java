package org.kylepitcock.legacyconnector.v1_12_2;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SubscriberOwnership1122Test {
    @Test
    void explicitSubscriberIsOnlyRegisteredForItsDeclaredModInSharedJar() {
        assertFalse(Platform1122.subscriberBelongsToMod("parent", "addon"));
        assertTrue(Platform1122.subscriberBelongsToMod("parent", "parent"));
        assertTrue(Platform1122.subscriberBelongsToMod("Parent", "parent"));
        assertTrue(Platform1122.subscriberBelongsToMod("", "addon"));
    }
}
