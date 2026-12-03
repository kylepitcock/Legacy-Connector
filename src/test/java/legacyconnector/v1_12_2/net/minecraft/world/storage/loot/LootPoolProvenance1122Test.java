package legacyconnector.v1_12_2.net.minecraft.world.storage.loot;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.LootPoolProvenance1122;

class LootPoolProvenance1122Test {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }
    private static LootTable table() {
        var table = LootTable.lootTable().build();
        table.addPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().name("pool0").setRolls(ConstantValue.exactly(1)).build());
        table.addPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().name("pool1").setRolls(ConstantValue.exactly(1)).build());
        return table;
    }
    @Test void tracksOnlyNamelessPoolsAndPreservesExplicitNames() throws Exception {
        var original = table();
        LootPoolProvenance1122.enter(JsonParser.parseString("{\"pools\":[{},{}]}"));
        try {
            LootPoolProvenance1122.capture(original);
            assertEquals(List.of("main", "pool1"), LootPoolProvenance1122.names(original));
            var pools = org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122.pools(original);
            assertTrue(LootPoolProvenance1122.isAlias(pools.get(0), "main"));
            assertFalse(LootPoolProvenance1122.isAlias(pools.get(1), "pool1"));
            LootPoolProvenance1122.enter(JsonParser.parseString("{\"pools\":[{\"name\":\"pool0\"},{}]}"));
            try {
                LootPoolProvenance1122.capture(original);
                assertEquals(List.of("pool0", "main"), LootPoolProvenance1122.names(original));
                assertFalse(LootPoolProvenance1122.isAlias(pools.get(0), "main"));
            } finally { LootPoolProvenance1122.exit(); }
            assertEquals(List.of("main", "pool1"), LootPoolProvenance1122.names(original));
        } finally { LootPoolProvenance1122.exit(); }
        assertNull(LootPoolProvenance1122.names(original));
        var frames = LootPoolProvenance1122.class.getDeclaredField("FRAMES");
        frames.setAccessible(true);
        assertNull(((ThreadLocal<?>) frames.get(null)).get());
    }
    @Test void rejectsReplacementMutationsAndConditionalAmbiguity() {
        var original = table();
        LootPoolProvenance1122.enter(JsonParser.parseString("{\"pools\":[{},{}]}"));
        try {
            LootPoolProvenance1122.capture(original);
            assertNull(LootPoolProvenance1122.names(table()));
            original.getPool("pool0").setRolls(ConstantValue.exactly(9));
            assertEquals(List.of("main", "pool1"), LootPoolProvenance1122.names(original));
            original.removePool("pool0");
            assertNull(LootPoolProvenance1122.names(original));
        } finally { LootPoolProvenance1122.exit(); }
        var conditional = table();
        LootPoolProvenance1122.enter(JsonParser.parseString("{\"pools\":[{\"neoforge:conditions\":[]},{}]}"));
        try {
            LootPoolProvenance1122.capture(conditional);
            assertNull(LootPoolProvenance1122.names(conditional));
        } finally { LootPoolProvenance1122.exit(); }
    }
    @Test void warnsOnceWhenSuccessfulTableDecodeMissesEventHook() throws Exception {
        var field = LootPoolProvenance1122.class.getDeclaredField("MISSING_HOOK_LOGGED");
        field.setAccessible(true);
        var warned = (java.util.concurrent.atomic.AtomicBoolean) field.get(null);
        warned.set(false);
        LootPoolProvenance1122.enter(JsonParser.parseString("{\"pools\":[]}"));
        try {
            LootPoolProvenance1122.checkHook(true, java.util.Optional.empty());
            assertFalse(warned.get());
            LootPoolProvenance1122.checkHook(true, java.util.Optional.of(table()));
            assertTrue(warned.get());
        } finally { LootPoolProvenance1122.exit(); warned.set(false); }
    }

    @Test void captureReflectionFailureWarnsAndLeavesFallbackAvailable() throws Exception {
        var field = LootPoolProvenance1122.class.getDeclaredField("WARNED_FAILURES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked") var warnings = (java.util.Set<String>) field.get(null);
        warnings.remove("pool reflection");
        LootPoolProvenance1122.enter(JsonParser.parseString("{\"pools\":[]}"));
        try {
            LootPoolProvenance1122.capture(null);
            assertTrue(warnings.contains("pool reflection"));
            assertNull(LootPoolProvenance1122.names(table()));
            int count = warnings.size();
            LootPoolProvenance1122.capture(null);
            assertEquals(count, warnings.size());
            LootPoolProvenance1122.failed("JSON conversion", new IllegalStateException("test"));
            assertTrue(warnings.contains("JSON conversion"));
        } finally {
            LootPoolProvenance1122.exit();
            warnings.remove("pool reflection");
            warnings.remove("JSON conversion");
        }
    }

}
