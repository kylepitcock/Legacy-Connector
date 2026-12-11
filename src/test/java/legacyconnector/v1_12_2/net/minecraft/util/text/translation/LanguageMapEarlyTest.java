package legacyconnector.v1_12_2.net.minecraft.util.text.translation;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

class LanguageMapEarlyTest {
    private static void withEarlyTable(Map<String, String> translations, Runnable check) throws Exception {
        var early = Class.forName(LanguageMap.class.getName() + "$Early");
        var table = early.getDeclaredField("table");
        var count = early.getDeclaredField("mods");
        table.setAccessible(true);
        count.setAccessible(true);
        Object previous = table.get(null);
        int previousCount = count.getInt(null);
        try {
            table.set(null, translations);
            count.setInt(null, org.kylepitcock.legacyconnector.core.LegacyMods.all().size());
            check.run();
        } finally {
            table.set(null, previous);
            count.setInt(null, previousCount);
        }
    }

    /** IC2's Localization takes "the one Map field" of LanguageMap and the method returning a LanguageMap. */
    @Test void languageTableIsTheOnlyMapFieldReflection() throws Exception {
        var maps = new java.util.ArrayList<String>();
        for (var f : LanguageMap.class.getDeclaredFields()) if (Map.class.isAssignableFrom(f.getType())) maps.add(f.getName());
        assertEquals(java.util.List.of("languageList"), maps);
    }

    @Test void earlyLookupAndExistenceCheckAgree() throws Exception {
        withEarlyTable(Map.of("example.early", "Early value", "example.blank", ""), () -> {
            var lang = new LanguageMap();
            assertEquals("Early value", lang.translateKey("example.early"));
            assertTrue(lang.isKeyTranslated("example.early"));
            assertTrue(I18n.canTranslate("example.early"));
            assertEquals("Early value", I18n.translateToLocal("example.early"));
            assertEquals("", lang.translateKey("example.blank"));
            assertTrue(lang.isKeyTranslated("example.blank"));
            assertEquals("example.missing", lang.translateKey("example.missing"));
            assertFalse(lang.isKeyTranslated("example.missing"));
            assertFalse(I18n.canTranslate("example.missing"));
            lang.languageList.put("example.early", "Injected value");
            assertEquals("Injected value", lang.translateKey("example.early"));
            assertTrue(lang.isKeyTranslated("example.early"));
        });
    }

    @Test void realEnderIoLanguageEntryIsRecognizedWhenProvided() throws Exception {
        String jarPath = System.getenv("DJ2_ENDERIO_JAR");
        org.junit.jupiter.api.Assumptions.assumeTrue(jarPath != null && !jarPath.isBlank());
        try (var jar = new ZipFile(Path.of(jarPath).toFile());
             var in = jar.getInputStream(jar.getEntry("assets/enderio/lang/en_us.lang"))) {
            Map<String, String> table = LanguageMap.parseLangFile(in);
            String key = "item.item_location_printout.chat.addTarget";
            assertEquals("Added target", table.get(key));
            withEarlyTable(table, () -> {
                var lang = new LanguageMap();
                assertEquals("Added target", lang.translateKey(key));
                assertTrue(lang.isKeyTranslated(key));
            });
        }
    }
}
