package org.kylepitcock.legacyconnector.loader.transform;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.mapping.McpMappings;
import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VersionedExternalShimRemapTest {
    @Test
    void remapsExternalApiWhenExactVersionedShimExists() {
        String legacyName = "vazkii/patchouli/common/util/ItemStackUtil";
        String shimName = "legacyconnector/v1_12_2/" + legacyName;
        ShimIndex index = new ShimIndex(Map.of(shimName,
                new ClassInfo(shimName, "java/lang/Object", List.of(), 0x0001)));
        LegacyRemapper remapper = new LegacyRemapper(LegacyVersion.V1_12_2,
                McpMappings.forVersion(LegacyVersion.V1_12_2), index, null);

        assertEquals(shimName, remapper.map(legacyName));
    }

    @Test
    void locallyOwnedClassWinsOverSameNamedShim() {
        String legacyName = "codechicken/lib/util/Copyable";
        String shimName = "legacyconnector/v1_12_2/" + legacyName;
        ShimIndex index = new ShimIndex(Map.of(shimName,
                new ClassInfo(shimName, "java/lang/Object", List.of(), 0x0001)));
        LegacyRemapper remapper = new LegacyRemapper(LegacyVersion.V1_12_2,
                McpMappings.forVersion(LegacyVersion.V1_12_2), index, null);
        remapper.localClasses(List.of(legacyName));

        assertEquals(legacyName, remapper.map(legacyName));
    }
}
