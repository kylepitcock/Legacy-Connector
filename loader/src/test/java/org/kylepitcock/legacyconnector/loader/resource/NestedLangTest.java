package org.kylepitcock.legacyconnector.loader.resource;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** FML merged .lang files in sub folders of assets/ns/lang into the language named by the file (Hardcore Ender Expansion's compendium, #394). */
class NestedLangTest {
    @Test
    void subFolderLangJoinsTheLanguage() {
        LegacyResourceConverter conv = new LegacyResourceConverter();
        conv.accept("assets/hee/lang/en_US.lang", "a.b=One\n".getBytes(StandardCharsets.UTF_8));
        conv.accept("assets/hee/lang/compendium/en_US.lang", "ec.title.x=Two\n".getBytes(StandardCharsets.UTF_8));
        var out = conv.finish();
        String json = new String(out.get("assets/hee/lang/en_us.json"), StandardCharsets.UTF_8);
        assertTrue(json.contains("a.b") && json.contains("ec.title.x"), json);
    }
}
