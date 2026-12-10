package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class CommonTagsTest {
    @Test
    void groupedTagsAreListedInTheirParent() {
        CommonTags tags = new CommonTags();
        tags.add("c:ores/tin", Set.of("forestry:tin"));
        tags.add("minecraft:logs", Set.of("forestry:log"));
        assertEquals(Set.of("#c:ores/tin"), tags.tags().get("c:ores"));
        assertFalse(tags.tags().containsKey("minecraft"));
        tags.alsoWherever("forestry:tin", "forestry:tin_deepslate", "c:ores/");
        assertTrue(tags.tags().get("c:ores/tin").contains("forestry:tin_deepslate"));
    }

    @Test
    void thingsMadeOfWoodAreNamed() {
        assertTrue(WoodProducts.named("BlockPlanks"));
        assertTrue(WoodProducts.named("BlockArbFence"));
        assertFalse(WoodProducts.named("BlockLog"));
        assertFalse(WoodProducts.named("tile.rubberWood"));
    }
}
