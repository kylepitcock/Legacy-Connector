package legacyconnector.v1_12_2.net.minecraft.world.storage.loot;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122;

class LootTableNativeSnapshotTest {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @SuppressWarnings("unchecked")
    private static List<LootPool> exposedPools(LootTable table) throws Exception {
        var field = LootTable.class.getDeclaredField("pools");
        field.setAccessible(true);
        return (List<LootPool>) field.get(table);
    }

    @Test void exposesUnnamedNativePoolsWithLegacyNamesAndPreservesNativeEntries() throws Exception {
        var nativePool = net.minecraft.world.level.storage.loot.LootPool.lootPool()
                .setRolls(ConstantValue.exactly(2)).add(LootItem.lootTableItem(Items.DIAMOND)).build();
        var second = net.minecraft.world.level.storage.loot.LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Items.STONE)).build();
        var nativeTable = net.minecraft.world.level.storage.loot.LootTable.lootTable().build();
        nativeTable.addPool(nativePool);
        nativeTable.addPool(second);
        LootTable view = LootTable.mcc$view(nativeTable);
        var pools = exposedPools(view);
        assertEquals(List.of("main", "pool1"), pools.stream().map(LootPool::getName).toList());
        assertEquals("minecraft:diamond", pools.get(0).mcc$entries().get(0).getEntryName());
        var rebuilt = new LootPool(pools.get(0).mcc$entries().toArray(LootEntry[]::new),
                pools.get(0).mcc$conditions().toArray(legacyconnector.v1_12_2.net.minecraft.world.storage.loot.conditions.LootCondition[]::new),
                pools.get(0).getRolls(), pools.get(0).getBonusRolls(), pools.get(0).getName());
        var replacement = new LootTable(new LootPool[] {rebuilt, pools.get(1)});
        assertTrue(replacement.mcc$canRebuildFrom(view));
        assertEquals(2, LootMetadata1122.pools(replacement.mcc$modern()).size());
        assertEquals(2, rebuilt.getRolls().getMin(), 0.001f);
    }

    @Test void ambiguousAliasesRefuseUnsafeSnapshots() throws Exception {
        var unnamed = net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(ConstantValue.exactly(1)).build();
        var named = net.minecraft.world.level.storage.loot.LootPool.lootPool().name("main").setRolls(ConstantValue.exactly(1)).build();
        var nativeTable = net.minecraft.world.level.storage.loot.LootTable.lootTable().build();
        nativeTable.addPool(unnamed);
        nativeTable.addPool(named);
        LootTable view = LootTable.mcc$view(nativeTable);
        assertTrue(exposedPools(view).isEmpty());
        assertFalse(new LootTable(new LootPool[0]).mcc$canRebuildFrom(view));
    }
    private static net.minecraft.world.level.storage.loot.LootTable twoUnnamedPools() {
        var table = net.minecraft.world.level.storage.loot.LootTable.lootTable().build();
        table.addPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(ConstantValue.exactly(1)).add(LootItem.lootTableItem(Items.DIAMOND)).build());
        table.addPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(ConstantValue.exactly(2)).add(LootItem.lootTableItem(Items.STONE)).build());
        return table;
    }

    @Test void removesAliasedUnnamedNativePoolByIdentity() {
        var table = twoUnnamedPools();
        var original = LootMetadata1122.pools(table);
        var view = LootTable.mcc$view(table);
        assertEquals("pool1", view.removePool("pool1").getName());
        assertEquals(List.of(original.get(0)), LootMetadata1122.pools(table));
        assertEquals("main", view.removePool("main").getName());
        assertTrue(LootMetadata1122.pools(table).isEmpty());
    }

    @Test void failedDispatchCannotChangeNativePoolAndSuccessfulDispatchCommitsRemoval() {
        var table = twoUnnamedPools();
        var original = LootMetadata1122.pools(table);
        var name = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("test", "loot");
        assertThrows(IllegalStateException.class, () -> org.kylepitcock.legacyconnector.v1_12_2.bridge.Loot1122.mcc$applyLegacyEvent(table, name, event -> {
            var view = event.getTable();
            view.getPool("main").setRolls(new RandomValueRange(9));
            view.removePool("pool1");
            throw new IllegalStateException("listener failure");
        }));
        assertEquals(original, LootMetadata1122.pools(table));
        assertEquals(1, LootPool.mcc$snapshot(original.get(0), "main", true).orElseThrow().getRolls().getMin(), 0.001f);
        var result = org.kylepitcock.legacyconnector.v1_12_2.bridge.Loot1122.mcc$applyLegacyEvent(table, name, event -> {
            event.getTable().removePool("main");
            return false;
        });
        assertNotNull(result);
        assertEquals(1, LootMetadata1122.pools(result).size());
        assertEquals(2, LootMetadata1122.pools(table).size());
    }

    @Test void failedNativeEntryUpdateDoesNotChangeView() throws Exception {
        var view = LootTable.mcc$view(twoUnnamedPools());
        var main = view.getPool("main");
        var other = view.getPool("pool1").getEntry("minecraft:stone");
        var weight = LootEntry.class.getDeclaredField("weight");
        weight.setAccessible(true);
        weight.setInt(other, 99);
        assertThrows(IllegalStateException.class, () -> main.addEntry(other));
        assertNull(main.getEntry("minecraft:stone"));
        assertEquals(1, main.mcc$entries().size());
    }

}
