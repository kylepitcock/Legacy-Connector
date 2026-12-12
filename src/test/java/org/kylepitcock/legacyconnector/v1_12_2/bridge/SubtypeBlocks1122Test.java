package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SubtypeBlocks1122Test {
    @Test
    void equalKeysShareABlock() {
        Map<Integer, String> keys = new LinkedHashMap<>();
        keys.put(0, "copper");
        keys.put(1, "tin");
        keys.put(2, "copper");
        // the group of the first subtype comes first, the others in order of their lowest metadata
        assertEquals(List.of(List.of(0, 2), List.of(1)), SubtypeBlocks1122.groups(keys, 0));
    }

    @Test
    void firstGroupIsTheOneOfTheFirstSubtype() {
        Map<Integer, String> keys = new LinkedHashMap<>();
        keys.put(1, "b");
        keys.put(2, "a");
        keys.put(3, "b");
        assertEquals(List.of(List.of(1, 3), List.of(2)), SubtypeBlocks1122.groups(keys, 1));
    }

    @Test
    void oneKeyIsNoSplit() {
        assertEquals(1, SubtypeBlocks1122.groups(Map.of(0, "x", 1, "x", 2, "x"), 0).size());
    }
}
