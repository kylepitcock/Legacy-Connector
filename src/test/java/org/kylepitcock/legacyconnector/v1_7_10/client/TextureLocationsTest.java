package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Mod-domain texture paths with a leading slash normalize to that mod's asset namespace rather than classpath textures. */
class TextureLocationsTest {
    @Test
    void modDomainLeadingSlashStripsSlashAndNormalizesInvalidChars() {
        ResourceLocation rl = TextureLocations.modern("examplemod", "/textures/desc/item#0.png");
        assertEquals("examplemod", rl.getNamespace());
        assertEquals("textures/desc/item_0.png", rl.getPath());
    }

    @Test
    void defaultSteveAndAlexMapToLegacy32PxSheets() {
        assertEquals(LegacyEntityTextures.STEVE_32, TextureLocations.modern("minecraft", "textures/entity/steve.png"));
        assertEquals(LegacyEntityTextures.ALEX_32, TextureLocations.modern("minecraft", "textures/entity/alex.png"));
    }
}
