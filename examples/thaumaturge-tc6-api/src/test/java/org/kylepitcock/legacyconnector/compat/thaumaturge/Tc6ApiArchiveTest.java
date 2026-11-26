package org.kylepitcock.legacyconnector.compat.thaumaturge;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class Tc6ApiArchiveTest {
    private static final List<String> REQUIRED_ADDON_TYPES = List.of(
            // Public TC6 API types required while Forge reflects over Thaumcraft Fix and other addons.
            "thaumcraft/api/aspects/AspectList.class",
            "thaumcraft/api/aspects/AspectRegistryEvent.class",
            "thaumcraft/api/research/ResearchEntry.class",
            "thaumcraft/api/research/ResearchEvent$Research.class",
            // Generic replacement for TC6's static object-aspect query helper.
            "thaumcraft/common/lib/crafting/ThaumcraftCraftingManager.class",
            // TC6 implementation types linked by add-ons even though the native Thaumcraft mod is replaced.
            "thaumcraft/common/lib/crafting/DustTriggerMultiblock.class",
            "thaumcraft/common/world/biomes/BiomeHandler.class",
            // Exact runtime types referenced by Thaumcraft Fix's entity and client hooks.
            "thaumcraft/common/entities/monster/boss/EntityEldritchGolem.class",
            "thaumcraft/common/entities/monster/EntitySpellBat.class",
            // Thaumic Augmentation subclasses or instantiates these original TC6 mobs.
            "thaumcraft/common/entities/monster/EntityInhabitedZombie.class",
            "thaumcraft/common/entities/monster/boss/EntityTaintacleGiant.class",
            "thaumcraft/common/entities/monster/tainted/EntityTaintSeed.class",
            "thaumcraft/common/entities/monster/tainted/EntityTaintSeedPrime.class",
            "thaumcraft/common/golems/client/PartModelClaws.class",
            "thaumcraft/common/items/ItemTCBase.class",
            "thaumcraft/common/entities/monster/EntityEldritchCrab.class",
            "thaumcraft/common/entities/monster/EntityFireBat.class",
            "thaumcraft/common/entities/monster/EntityWisp.class",
            "thaumcraft/common/items/casters/ItemFocus.class",
            "thaumcraft/common/lib/crafting/ContainerFake.class",
            "thaumcraft/common/world/aura/AuraHandler.class",
            "thaumcraft/common/world/aura/AuraThread.class",
            "thaumcraft/common/world/aura/AuraWorld.class",
            "thaumcraft/client/lib/events/RenderEventHandler.class",
            "thaumcraft/client/lib/events/HudHandler.class",
            "thaumcraft/client/lib/events/HudHandler$KnowledgeGainTracker.class",
            "thaumcraft/client/lib/events/WandRenderingHandler.class",
            "thaumcraft/client/lib/events/ShaderHandler.class",
            "thaumcraft/client/lib/obj/AdvancedModelLoader.class",
            "thaumcraft/common/lib/network/fx/PacketFXFocusPartImpact.class",
            "thaumcraft/common/lib/network/fx/PacketFXFocusPartImpact$1.class",
            "thaumcraft/common/golems/client/PartModelBreakers.class",
            "thaumcraft/common/blocks/BlockTC.class",
            "thaumcraft/common/items/IThaumcraftItems.class"
    );

    @Test
    void packagesTc6TypesRequiredByThaumcraftAddons() throws IOException {
        try (var jar = new JarFile(System.getProperty("tc6ApiJar"))) {
            for (String entry : REQUIRED_ADDON_TYPES) {
                assertNotNull(jar.getEntry(entry), "Missing compatibility type " + entry);
            }
        }
    }

    @Test
    void doesNotPackageTheReplacedThaumcraftGameEntrypoint() throws IOException {
        try (var jar = new JarFile(System.getProperty("tc6ApiJar"))) {
            assertNull(jar.getEntry("thaumcraft/Thaumcraft.class"));
            assertNull(jar.getEntry("thaumcraft/common/config/ConfigEntities.class"));
            assertNull(jar.getEntry("thaumcraft/common/lib/network/PacketHandler.class"),
                    "Do not install TC6's full packet channel registrations beside Thaumaturge");
        }
    }
}
