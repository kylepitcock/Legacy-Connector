package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.util.WeightedRandomChestContent;
import legacyconnector.v1_7_10.net.minecraft.world.gen.structure.StructureChestFields;
import legacyconnector.v1_7_10.net.minecraftforge.common.ChestGenHooks;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.7.10 mods added their items to vanilla chests through {@code ChestGenHooks.addItem(category, entry)}. The vanilla chest loot
 * tables are data now, so each category becomes an extra pool on the matching table. 1.7.10 rolled one weighted list (vanilla and
 * modded entries together) a number of times; the extra pool rolls a number of times proportional to the modded share of an
 * assumed vanilla weight of 100, so mod items appear about as often as their weights intend.
 */
public final class ChestLootBridge1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/ChestLoot");
    private static final double ASSUMED_VANILLA_WEIGHT = 100.0D;

    /** 1.7.10 category -> loot table of the same structure. */
    private static final Map<String, String> TABLES = Map.ofEntries(
            Map.entry(ChestGenHooks.DUNGEON_CHEST, "minecraft:chests/simple_dungeon"),
            Map.entry(ChestGenHooks.MINESHAFT_CORRIDOR, "minecraft:chests/abandoned_mineshaft"),
            Map.entry(ChestGenHooks.PYRAMID_DESERT_CHEST, "minecraft:chests/desert_pyramid"),
            Map.entry(ChestGenHooks.PYRAMID_JUNGLE_CHEST, "minecraft:chests/jungle_temple"),
            Map.entry(ChestGenHooks.PYRAMID_JUNGLE_DISPENSER, "minecraft:chests/jungle_temple_dispenser"),
            Map.entry(ChestGenHooks.STRONGHOLD_CORRIDOR, "minecraft:chests/stronghold_corridor"),
            Map.entry(ChestGenHooks.STRONGHOLD_LIBRARY, "minecraft:chests/stronghold_library"),
            Map.entry(ChestGenHooks.STRONGHOLD_CROSSING, "minecraft:chests/stronghold_crossing"),
            Map.entry(ChestGenHooks.VILLAGE_BLACKSMITH, "minecraft:chests/village/village_weaponsmith"),
            Map.entry(ChestGenHooks.BONUS_CHEST, "minecraft:chests/spawn_bonus_chest"),
            Map.entry(StructureChestFields.NETHER_FORTRESS, "minecraft:chests/nether_bridge"));

    private static final int VARIANT_ROLLS = 16;

    private ChestLootBridge1710() {}

    @SuppressWarnings("unchecked")
    private static <T> LootItemConditionalFunction.Builder<?> component(DataComponentType<T> type, Object value) {
        return SetComponentsFunction.setComponent(type, (T) value);
    }

    /** The modern loot table of a 1.7.10 chest category, or null (mod categories, the jungle dispenser is not a chest). */
    public static net.minecraft.resources.ResourceLocation tableFor(String category) {
        if (category == null || ChestGenHooks.PYRAMID_JUNGLE_DISPENSER.equals(category)) return null;
        String table = TABLES.get(category);
        return table == null ? null : net.minecraft.resources.ResourceLocation.parse(table);
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((LootTableLoadEvent e) -> {
            for (var entry : TABLES.entrySet()) {
                if (!e.getName().toString().equals(entry.getValue())) continue;
                try {
                    LootPool pool = pool(entry.getKey());
                    if (pool != null) e.getTable().addPool(pool);
                } catch (RuntimeException | LinkageError ex) {
                    LOG.warn("Could not add the legacy loot of {} to {}: {}", entry.getKey(), entry.getValue(), ex.toString());
                }
            }
        });
    }

    private static LootPool pool(String category) {
        ChestGenHooks info = ChestGenHooks.getInfo(category);
        WeightedRandomChestContent[] hooked = info.mcc$contents().toArray(new WeightedRandomChestContent[0]);
        // Mods that appended to the structure piece's own chest array (reflection or direct access) instead of ChestGenHooks.
        WeightedRandomChestContent[] fields = StructureChestFields.extras(category);
        WeightedRandomChestContent[] items = new WeightedRandomChestContent[hooked.length + fields.length];
        System.arraycopy(hooked, 0, items, 0, hooked.length);
        System.arraycopy(fields, 0, items, hooked.length, fields.length);
        if (items.length == 0) return null;
        LootPool.Builder builder = LootPool.lootPool();
        double weight = 0;
        int added = 0;
        for (WeightedRandomChestContent c : items) {
            if (c == null || c.theItemId == null) continue;
            // the table is built once, so an item that rolls its entry anew per chest (getChestGenBase) is offered as the variants of
            // a number of rolls, which share the entry's weight
            Random random = new Random(added);
            List<WeightedRandomChestContent> rolls = new ArrayList<>();
            WeightedRandomChestContent first = info.mcc$roll(c, random);
            if (first != c) {
                if (first != null) rolls.add(first);
                for (int i = 1; i < VARIANT_ROLLS; i++) {
                    WeightedRandomChestContent next = info.mcc$roll(c, random);
                    if (next != null) rolls.add(next);
                }
            } else rolls.add(c);
            boolean any = false;
            for (WeightedRandomChestContent r : rolls) {
                if (r.theItemId == null) continue;
                var stack = r.theItemId.mcc$modern();
                if (stack.isEmpty()) continue;
                int min = Math.max(1, r.theMinimumChanceToGenerateItem);
                int max = Math.max(min, r.theMaximumChanceToGenerateItem);
                var item = LootItem.lootTableItem(stack.getItem()).setWeight(Math.max(1, r.itemWeight) * (VARIANT_ROLLS / rolls.size()))
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(min, max)));
                // the stack's data (NBT, damage) comes with it
                for (var component : stack.getComponentsPatch().entrySet()) {
                    if (component.getValue().isPresent()) item.apply(component(component.getKey(), component.getValue().get()));
                }
                builder.add(item);
                any = true;
            }
            if (!any) continue;
            weight += Math.max(1, c.itemWeight);
            added++;
        }
        if (added == 0) return null;
        double averageRolls = (info.getMin() + info.getMax()) / 2.0D;
        float expected = (float) (averageRolls * weight / (weight + ASSUMED_VANILLA_WEIGHT));
        LOG.info("Legacy loot for {}: {} entries, about {} rolls", category, added, expected);
        return builder.setRolls(UniformGenerator.between(0.0F, Math.max(1.0F, expected * 2.0F))).build();
    }
}
