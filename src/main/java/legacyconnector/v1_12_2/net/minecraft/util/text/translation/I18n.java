package legacyconnector.v1_12_2.net.minecraft.util.text.translation;

/**
 * The server-side translation helper of 1.12 (deprecated there too): the language table ({@link #localizedName}: entries mods add to it,
 * then the modern game's language) and the fallback table.
 */
public class I18n {
    /** The language map mods add entries to through {@code languageList} (Bookshelf's roman numerals; public as Forge's access transformer made it). */
    public static final LanguageMap localizedName = LanguageMap.getInstance();
    public static final LanguageMap fallbackTranslator = new LanguageMap();

    /** While {@link #mcc$firstKey} runs a call on this thread: where the first key translated goes. */
    private static final ThreadLocal<String[]> CAPTURE = new ThreadLocal<>();

    public static String translateToLocal(String key) {
        String[] capture = CAPTURE.get();
        if (capture != null && capture[0] == null) capture[0] = key;
        return localizedName.translateKey(key);
    }

    /**
     * Runs {@code call} and stores in {@code used[0]} the first key it translated (null when it translated none): the language key behind a
     * mod's localized name, which the modern game wants as a key. Returns the call's result.
     */
    public static String mcc$firstKey(String[] used, java.util.function.Supplier<String> call) {
        String[] outer = CAPTURE.get();
        CAPTURE.set(used);
        try {
            return call.get();
        } finally {
            if (outer == null) CAPTURE.remove();
            else CAPTURE.set(outer);
        }
    }

    public static String translateToLocalFormatted(String key, Object... format) {
        return localizedName.translateKeyFormat(key, format);
    }

    public static boolean canTranslate(String key) {
        return localizedName.isKeyTranslated(key);
    }

    public static String translateToFallback(String key) {
        return fallbackTranslator.translateKey(key);
    }

    public static long getLastTranslationUpdateTimeInMilliseconds() {
        return localizedName.getLastUpdateTimeInMilliseconds();
    }
}
