package org.kylepitcock.legacyconnector.v1_12_2;

/** Selects an explicitly attributed event subscriber from a scan shared by a multi-mod jar. */
final class SubscriberOwnership1122 {
    private SubscriberOwnership1122() {}

    static boolean belongsToMod(String subscriberModId, String activeModId) {
        return subscriberModId.isEmpty() || subscriberModId.equalsIgnoreCase(activeModId);
    }
}
