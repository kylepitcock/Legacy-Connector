package org.kylepitcock.legacyconnector.compat.thaumaturge;

import java.util.Locale;
import java.util.function.Predicate;

/** Pure name and registry-event rules used by the native TC6 item aliases. */
final class LegacyItemIds1122 {
    private LegacyItemIds1122() {}

    static String nativePath(String legacyField, Predicate<String> nativeItemExists) {
        if (legacyField == null || legacyField.isBlank()) return null;
        String path = switch (legacyField) {
            case "crystalEssence" -> "essentia_crystal";
            case "focus3" -> "focus_3";
            case "goggles" -> "goggles_revealing";
            case "charmVoidseer" -> "voidseer_charm";
            default -> legacyField.replaceAll("([A-Z]+)([A-Z][a-z])", "$1_$2")
                    .replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
        };
        return nativeItemExists.test(path) ? path : null;
    }

    static boolean isItemRegistryEvent(String namespace, String registryPath) {
        return "minecraft".equals(namespace) && "item".equals(registryPath);
    }
}
