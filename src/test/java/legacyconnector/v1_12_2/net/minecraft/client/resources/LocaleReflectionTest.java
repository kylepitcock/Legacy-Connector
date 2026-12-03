package legacyconnector.v1_12_2.net.minecraft.client.resources;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LocaleReflectionTest {
    @Test
    void indexedReflectionFindsWritableLiveTranslationTable() throws Exception {
        Field[] fields = Locale.class.getDeclaredFields();
        assertEquals("properties", fields[2].getName());
        Locale locale = new Locale();
        @SuppressWarnings("unchecked") Map<String, String> reflected = (Map<String, String>) fields[2].get(locale);
        assertNotNull(reflected);
        String key = "legacyconnector.test.dynamic_translation";
        String previous = reflected.put(key, "Test %s");
        Locale oldLocale = I18n.i18nLocale;
        try {
            I18n.setLocale(locale);
            assertTrue(I18n.hasKey(key));
            assertEquals("Test entry", I18n.format(key, "entry"));
        } finally {
            I18n.setLocale(oldLocale);
            if (previous == null) reflected.remove(key); else reflected.put(key, previous);
        }
    }
}
