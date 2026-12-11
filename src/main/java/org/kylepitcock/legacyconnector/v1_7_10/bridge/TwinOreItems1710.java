package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.OreHost;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.TwinOreItem1710;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Items for the deepslate ore variants of 1.7.10 and older mods ({@code <ore item>_deepslate}), as 1.12.2 variants have. Made after postInit,
 * when the ore dictionary says which blocks and metadata are ores. Only stone ores get one: a block with a variant but no ore name (a mod's
 * plain rock) does not.
 */
public final class TwinOreItems1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/WorldGen");

    /** One variant item: the ore's item, the legacy item and block metadata it stands for. */
    public record Twin(net.minecraft.world.item.Item base, TwinOreItem1710 item, int blockMeta) {}

    private static final Map<net.minecraft.world.item.Item, Twin> BY_BASE = new ConcurrentHashMap<>();
    private static final List<Twin> TWINS = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Variant blocks a player broke in the current tick, per position: the game time and the block. */
    private record Broken(net.minecraft.world.level.LevelAccessor level, long pos) {}

    private static final Map<Broken, Map.Entry<Long, net.minecraft.world.level.block.Block>> BROKEN = new ConcurrentHashMap<>();

    private TwinOreItems1710() {}

    public static List<Twin> all() {
        return TWINS;
    }

    /** The variant of an ore's item, or null. */
    public static net.minecraft.world.item.Item twinItem(net.minecraft.world.item.Item base) {
        Twin t = BY_BASE.get(base);
        return t == null ? null : t.item();
    }

    /** The stack as its variant's item, or null when it has none. */
    public static net.minecraft.world.item.ItemStack twinStack(net.minecraft.world.item.ItemStack stack) {
        var twin = stack.isEmpty() ? null : twinItem(stack.getItem());
        return twin == null ? null : new net.minecraft.world.item.ItemStack(twin.builtInRegistryHolder(), stack.getCount(), stack.getComponentsPatch());
    }

    public static synchronized void register() {
        for (Block block : BlockBridge.blocksWithDeepVariant()) {
            try {
                register(block);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("No deepslate ore item for {}: {}", block.getClass().getName(), e.toString());
            }
        }
        if (TWINS.isEmpty()) return;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(TwinOreItems1710::onBreak);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(TwinOreItems1710::onJoin);
        LOG.info("1.7.10 deepslate ore items: {}", TWINS.size());
    }

    private static void register(Block block) {
        if (!(block.mcc$modern instanceof LegacyBlockAdapter base) || base.deepVariant() == null) return;
        if (!(Item.getItemFromBlock(block) instanceof ItemBlock item)) return;
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(base);
        boolean named = BlockBridge.isOre(block, blockId.getPath());
        List<Integer> metas = new ArrayList<>(item.mcc$variants.keySet());
        metas.sort(java.util.Comparator.reverseOrder()); // metadata 0 last: it becomes the variant block's own item
        for (int meta : metas) {
            var modern = item.mcc$variants.get(meta);
            if (modern == null) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(modern);
            ResourceLocation twinId = id.withSuffix("_deepslate");
            if (id.getNamespace().equals("minecraft") || BuiltInRegistries.ITEM.containsKey(twinId)) continue;
            ItemStack stack = new ItemStack(item, 1, meta);
            Map<String, Boolean> names = new LinkedHashMap<>();
            for (int ore : OreDictionary.getOreIDs(stack)) {
                String name = OreDictionary.getOreName(ore);
                if (name.length() > 3 && name.startsWith("ore") && Character.isUpperCase(name.charAt(3))) names.put(name, true);
            }
            if (names.isEmpty() && !named) continue;
            if (names.keySet().stream().anyMatch(n -> n.startsWith("oreNether") || n.startsWith("oreEnd"))) continue;
            List<String> texts = new ArrayList<>(names.keySet());
            texts.add(id.getPath());
            if (OreHost.of(texts, null) != null) continue;
            int blockMeta = item.getMetadata(meta) & 15;
            var twin = new TwinOreItem1710(base, base.deepVariant(), item, meta, org.kylepitcock.legacyconnector.core.host.HostProperties.item());
            // the twin's subtype block of this metadata, set before registering: that is when the block learns its item
            if (base.deepVariant().stateForMeta(blockMeta).getBlock() instanceof LegacyBlockAdapter member && member != base.deepVariant()) {
                twin.setFlattenedBlock(member);
            }
            LegacyRegistrar.register(BuiltInRegistries.ITEM, twinId, (net.minecraft.world.item.Item) twin);
            net.minecraft.world.item.Item.BY_BLOCK.put(twin.getBlock(), twin);
            Twin t = new Twin(modern, twin, blockMeta);
            TWINS.add(t);
            BY_BASE.put(modern, t);
        }
    }

    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getState().getBlock() instanceof LegacyBlockAdapter a) || !a.isDeepVariant()
                || !(event.getLevel() instanceof net.minecraft.world.level.Level level)) return;
        long now = level.getGameTime();
        if (BROKEN.size() > 256) BROKEN.values().removeIf(e -> e.getKey() != now);
        BROKEN.put(new Broken(level, event.getPos().asLong()), Map.entry(now, a));
    }

    /** The legacy drop code only knows the ore's own item: that item appearing where the variant was just mined is the variant's. */
    private static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (BROKEN.isEmpty() || event.loadedFromDisk() || !(event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity entity)) return;
        var twin = twinStack(entity.getItem());
        if (twin == null) return;
        var broken = BROKEN.get(new Broken(event.getLevel(), entity.blockPosition().asLong()));
        if (broken == null || broken.getKey() != event.getLevel().getGameTime()
                || ((TwinOreItem1710) twin.getItem()).getBlock() != broken.getValue()) return;
        entity.setItem(twin);
    }
}
