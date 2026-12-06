package org.kylepitcock.legacyconnector.compat.thaumcraft;

import java.util.Collection;
import java.util.Locale;

/**
 * Compat label: Thaumcraft 4 research keys against native Thaumaturge research ids. Thaumcraft 4 named its research in upper case without
 * separators ({@code ALCHEMICALMANUFACTURE}); the native mod uses lower-case ids with underscores. A key resolves to a registered id only
 * when it is explicit ({@code ns:path}) and registered, an exact lower-case match in the native namespace, or the one id that matches after
 * ignoring case and underscores; an ambiguous key resolves to nothing.
 */
public final class Tc4ResearchKeys {
    private Tc4ResearchKeys() {}

    public static final String NATIVE_NAMESPACE = "thaumaturge";

    /** @param registered the registered research ids ({@code namespace:path}); returns the matching id or null */
    public static String resolve(Collection<String> registered, String key) {
        if (key == null || key.isBlank()) return null;
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.indexOf(':') >= 0) return registered.contains(lower) ? lower : null;
        String exact = NATIVE_NAMESPACE + ":" + lower;
        if (registered.contains(exact)) return exact;
        String folded = lower.replace("_", "");
        String match = null;
        for (String id : registered) {
            int colon = id.indexOf(':');
            if (!id.substring(colon + 1).replace("_", "").equals(folded)) continue;
            if (match != null) return null;
            match = id;
        }
        return match;
    }
}
