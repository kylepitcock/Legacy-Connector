package org.kylepitcock.legacyconnector.compat.thaumaturge;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThaumaturgeRegistrationTest {
    @Test
    void nativeJarContainsEveryExactBlockAndItemRegistrationUsedByTaRecipes() throws IOException {
        try (var oldTc6 = new JarFile(System.getProperty("translatedTc6Jar"));
             var thaumaturge = new JarFile(System.getProperty("thaumaturgeJar"))) {
            assertConstants(oldTc6, "thaumcraft/common/config/ConfigBlocks.class",
                    "stone_ancient", "stone_eldritch_tile", "amber_block", "amber_brick");
            assertConstants(oldTc6, "thaumcraft/common/config/ConfigItems.class", "focus_3");
            assertConstants(oldTc6, "thaumcraft/common/items/resources/ItemCrystalEssence.class", "crystal_essence");
            assertConstants(oldTc6, "thaumcraft/common/items/baubles/ItemVoidseerCharm.class", "voidseer_charm");
            assertConstants(oldTc6, "thaumcraft/common/items/armor/ItemGoggles.class", "goggles");
            assertConstants(thaumaturge, "com/leclowndu93150/thaumaturge/registry/TTBlocks.class",
                    "STONE_ANCIENT", "stone_ancient", "STONE_ELDRITCH_TILE", "stone_eldritch_tile",
                    "AMBER_BLOCK", "amber_block", "AMBER_BRICK", "amber_brick");
            assertConstants(thaumaturge, "com/leclowndu93150/thaumaturge/registry/TTItems.class",
                    "ESSENTIA_CRYSTAL", "essentia_crystal", "FOCUS_3", "focus_3",
                    "GOGGLES_REVEALING", "goggles_revealing", "VOIDSEER_CHARM", "voidseer_charm");
            assertConstants(thaumaturge, "com/leclowndu93150/thaumaturge/content/taint/item/ItemEssentiaCrystal.class",
                    "CRYSTAL_ASPECT");
            assertConstants(thaumaturge, "com/leclowndu93150/thaumaturge/registry/TTDataComponents.class",
                    "CRYSTAL_ASPECT");
        }
    }

    private static void assertConstants(JarFile jar, String entryName, String... constants) throws IOException {
        var entry = jar.getEntry(entryName);
        assertNotNull(entry, "Missing native registration class " + entryName);
        String classBytes;
        try (var input = jar.getInputStream(entry)) {
            classBytes = new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
        }
        for (String constant : constants) {
            assertTrue(classBytes.contains(constant), entryName + " does not contain " + constant);
        }
    }
}
