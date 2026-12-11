package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.creativetab.CreativeTabs;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemBlock;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockItem;
import org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns 1.12.2 items into modern items. Subtypes (an item's metadata values, as its {@code getSubItems} lists them) become one
 * modern item each, as the 1.13 flattening did: {@code mod:gem}, {@code mod:gem_1}, ...
 */
public final class ItemBridge1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Items");
    private static final Map<Item, Map<Integer, net.minecraft.world.item.Item>> VARIANTS = new IdentityHashMap<>();
    private static final Map<Block, Item> BLOCK_ITEMS = new IdentityHashMap<>();
    private static final List<Item> MOD_ITEMS = new ArrayList<>();
    private static final java.util.Set<Item> SUBTYPE_FAILURES = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    /** Incomplete listings may depend on mod state that is populated only after item registration. */
    private static final java.util.Set<Item> DEFERRED_ENUMERATION = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    /** True only while Connector is asking a legacy item for speculative registration subtypes. */
    private static final ThreadLocal<Integer> SUBTYPE_DISCOVERY_DEPTH = ThreadLocal.withInitial(() -> 0);

    public static boolean mcc$discoveringSubtypes() { return SUBTYPE_DISCOVERY_DEPTH.get() > 0; }

    // Creative-stack samples for name diagnostics: one per item/meta, bounded both by count and estimated size.
    // These are populated from the subtype enumeration already performed at registration, never by an extra mod callback.
    private static final int MAX_NAME_SAMPLES = 16384;
    private static final int MAX_NAME_SAMPLE_BYTES = 8 * 1024 * 1024;
    private static final int MAX_NAME_SAMPLE_TAG_BYTES = 8192;
    private record NameSample(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack, int bytes) {}
    private static final Map<Item, Map<Integer, NameSample>> NAME_SAMPLES = new IdentityHashMap<>();
    private static int nameSampleCount;
    private static int nameSampleBytes;

    /** One actual creative stack for this precise modern variant, or null when no safe sample was retained. */
    public static synchronized net.minecraft.world.item.ItemStack nameSample(Item item, int meta, net.minecraft.world.item.Item modern) {
        Map<Integer, NameSample> byMeta = NAME_SAMPLES.get(item);
        NameSample sample = byMeta == null ? null : byMeta.get(meta);
        if (sample == null) return null;
        try {
            var copy = sample.stack().mcc$diagnosticCopy(MAX_NAME_SAMPLE_TAG_BYTES);
            if (copy == null) return null;
            var stack = Stacks1122.toModern(copy);
            return !stack.isEmpty() && stack.getItem() == modern ? stack : null;
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static synchronized void rememberNameSamples(Item item, List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return;
        Map<Integer, NameSample> previous = NAME_SAMPLES.get(item);
        int previousBytes = 0;
        if (previous != null) for (NameSample sample : previous.values()) previousBytes += sample.bytes();
        int baseCount = nameSampleCount - (previous == null ? 0 : previous.size());
        int baseBytes = nameSampleBytes - previousBytes;
        int stagedBytes = 0;
        Map<Integer, NameSample> samples = new LinkedHashMap<>();
        for (var stack : stacks) {
            try {
                if (stack == null || stack.isEmpty() || stack.getItem() != item || stack.getMetadata() < 0) continue;
                int meta = stack.getMetadata();
                NameSample old = samples.get(meta);
                if (old != null && (old.stack().hasTagCompound() || !stack.hasTagCompound())) continue;
                if (old == null && baseCount + samples.size() >= MAX_NAME_SAMPLES) break;
                var snapshot = stack.mcc$diagnosticCopy(MAX_NAME_SAMPLE_TAG_BYTES);
                if (snapshot == null) continue;
                int bytes = 128 + (snapshot.hasTagCompound() ? snapshot.getTagCompound().mcc$modern().sizeInBytes() : 0);
                int replacedBytes = old == null ? 0 : old.bytes();
                if (baseBytes + stagedBytes - replacedBytes + bytes > MAX_NAME_SAMPLE_BYTES) continue;
                samples.put(meta, new NameSample(snapshot, bytes));
                stagedBytes += bytes - replacedBytes;
            } catch (RuntimeException | LinkageError ignored) {
                // A diagnostic sample must never prevent subtype registration.
            }
        }
        if (samples.isEmpty()) NAME_SAMPLES.remove(item);
        else NAME_SAMPLES.put(item, samples);
        nameSampleCount = baseCount + samples.size();
        nameSampleBytes = baseBytes + stagedBytes;
    }

    private ItemBridge1122() {}

    public static synchronized Item itemOf(Block block) {
        Item item = BLOCK_ITEMS.get(block);
        if (item == null && block != null && block.getRegistryName() != null && "minecraft".equals(block.getRegistryName().getNamespace())) {
            // a vanilla block (Blocks.LOG): its item is the vanilla item of the same name
            Item vanilla = Registries1122.ITEMS.getValue(block.getRegistryName());
            if (vanilla != null && vanilla.mcc$vanillaModern != null) item = vanilla;
            else if (block.mcc$modern instanceof net.minecraft.world.level.block.Block mb && mb.asItem() != net.minecraft.world.item.Items.AIR) item = Vanilla1122.itemForModern(mb.asItem());
        }
        // Native block stand-ins have their own item registration (which may have a different ID).
        if (item == null && block != null && block.mcc$modern instanceof net.minecraft.world.level.block.Block nativeBlock
                && !(nativeBlock instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block)
                && nativeBlock.asItem() != net.minecraft.world.item.Items.AIR) {
            item = Vanilla1122.itemForModern(nativeBlock.asItem());
        }
        // an ItemBlock a mod already created (IC2 Classic's ItemBlockFluid for Blocks.WATER) is known before the registry event adds it
        if (item == null && block != null) {
            synchronized (legacyconnector.v1_12_2.net.minecraftforge.registries.GameData.getBlockItemMap()) {
                item = legacyconnector.v1_12_2.net.minecraftforge.registries.GameData.getBlockItemMap().get(block);
            }
        }
        return item;
    }

    public static synchronized List<Item> modItems() {
        return new ArrayList<>(MOD_ITEMS);
    }

    /** The modern item of a legacy item and metadata (the base variant when that subtype was never listed). */
    /** Whether this metadata is one of the item's registered subtypes. */
    public static synchronized boolean hasVariant(Item item, int meta) {
        Map<Integer, net.minecraft.world.item.Item> v = VARIANTS.get(item);
        return v != null && v.containsKey(meta);
    }

    /** The modern items of an item, by subtype (metadata). */
    public static synchronized Map<Integer, net.minecraft.world.item.Item> variants(Item item) {
        Map<Integer, net.minecraft.world.item.Item> v = VARIANTS.get(item);
        return v == null ? Map.of() : new java.util.LinkedHashMap<>(v);
    }

    /**
     * The metadata values to look at for an item's subtypes: every registered variant (they go past 15: Techguns' shared item has well over a
     * hundred), plus 0-15 for an item without listed variants (a vanilla item, whose subtypes are found per metadata).
     */
    public static synchronized java.util.SortedSet<Integer> subtypeMetas(Item item) {
        java.util.SortedSet<Integer> out = new java.util.TreeSet<>();
        Map<Integer, net.minecraft.world.item.Item> v = VARIANTS.get(item);
        if (v != null) out.addAll(v.keySet());
        for (int meta = 0; meta < 16; meta++) out.add(meta);
        return out;
    }

    public static synchronized net.minecraft.world.item.Item modern(Item item, int meta) {
        Map<Integer, net.minecraft.world.item.Item> v = VARIANTS.get(item);
        if (v == null) return item.mcc$vanillaModern == null ? null : Vanilla1122.modernVariant(item, meta);
        net.minecraft.world.item.Item i = v.get(meta);
        return i != null ? i : v.values().iterator().next();
    }

    /** ItemBlocks whose block is not registered yet (a mod that registers its items before its blocks), by block: registered once the block is. */
    private static final Map<Object, List<Item>> PENDING_BLOCK_ITEMS = new java.util.IdentityHashMap<>();
    private static boolean flushingPending;

    static synchronized void register(Item item) {
        if (!flushingPending && item instanceof ItemBlock ib && ib.getBlock() != null && BlockBridge1122.modern(ib.getBlock()) == null
                && Registries1122.BLOCKS.getKey(ib.getBlock()) == null) {
            PENDING_BLOCK_ITEMS.computeIfAbsent(ib.getBlock(), k -> new java.util.ArrayList<>()).add(item);
            return;
        }
        registerNow(item);
    }

    /** Registers the ItemBlocks that waited for this block. */
    static synchronized void blockRegistered(Object block) {
        var items = PENDING_BLOCK_ITEMS.remove(block);
        if (items != null) for (Item i : items) registerNow(i);
    }

    /** End of the registry events: ItemBlocks whose block never came are registered as they are (plain items). */
    public static synchronized void flushPendingBlockItems() {
        flushingPending = true;
        try {
            var all = new java.util.ArrayList<>(PENDING_BLOCK_ITEMS.values());
            PENDING_BLOCK_ITEMS.clear();
            for (var l : all) for (Item i : l) registerNow(i);
        } finally {
            flushingPending = false;
        }
    }

    private static void registerNow(Item item) {
        ResourceLocation base = BlockBridge1122.modernId(item.getRegistryName());
        if (item instanceof ItemBlock ib && ib.getBlock() != null && BlockBridge1122.modern(ib.getBlock()) != null) {
            var block = BlockBridge1122.modern(ib.getBlock());
            ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
            // an ItemBlock registered under its own name keeps it (BuildCraft's pipes: one pipe_holder block, an item per pipe type);
            // under the block's id they all collided and every one but the first was dropped, leaving unregistered items in the tabs
            ResourceLocation itemId = base != null && !base.equals(blockId) ? base : blockId;
            // known before the subtypes are listed: a block's getSubBlocks builds stacks of the block (new ItemStack(block, 1, meta)), which resolve to
            // this item only through here (BuildCraft's engines listed nothing but the first)
            if (itemId.equals(blockId) || !BLOCK_ITEMS.containsKey(ib.getBlock())) BLOCK_ITEMS.put(ib.getBlock(), item);
            // an ItemBlock with subtypes (Candy World's gummy, chocolate and candy cane blocks) is one modern item per metadata, as other items are
            Map<Integer, net.minecraft.world.item.Item> v = new LinkedHashMap<>();
            List<Integer> metas = hasSubtypes(item) ? metas(item) : List.of(0);
            for (int meta : metas) {
                var variant = new Legacy1122BlockItem(item, meta, block, properties(item));
                ResourceLocation id = v.isEmpty() ? itemId : ResourceLocation.fromNamespaceAndPath(itemId.getNamespace(), itemId.getPath() + "_" + meta);
                LegacyRegistrar.register(BuiltInRegistries.ITEM, id, variant);
                v.put(meta, variant);
            }
            var modern = v.values().iterator().next();
            // the block's own item is its first subtype (the last one registered won Item.byBlock)
            net.minecraft.world.item.Item.BY_BLOCK.put(block, modern);
            item.mcc$modern = modern;
            VARIANTS.put(item, v);
            MOD_ITEMS.add(item);
            Dispensers1122.onItemRegistered(item);
            return;
        }
        Map<Integer, net.minecraft.world.item.Item> variants = new LinkedHashMap<>();
        for (int meta : metas(item)) {
            var modern = new Legacy1122Item(item, meta, properties(item));
            ResourceLocation id = meta == 0 ? base : ResourceLocation.fromNamespaceAndPath(base.getNamespace(), base.getPath() + "_" + meta);
            LegacyRegistrar.register(BuiltInRegistries.ITEM, id, modern);
            variants.put(meta, modern);
        }
        item.mcc$modern = variants.values().iterator().next();
        VARIANTS.put(item, variants);
        MOD_ITEMS.add(item);
        Dispensers1122.onItemRegistered(item);
    }

    /**
     * Items are registered (and their subtypes listed) when Forge posts the item registry event, before mods' own registries: an item
     * whose {@code getSubItems} reads one (Electroblob's Wizardry spell books: one subtype per registered spell) listed nothing but meta 0
     * then. After postInit (when mods have filled their registries) the subtypes are listed again and the missing variants registered.
     * Also retry failed or empty listings, even for an item that did not set the subtype flag; some mods still list metadata variants.
     */
    private static boolean completingSubtypes;

    public static synchronized void completeSubtypes() {
        completingSubtypes = true;
        try {
            completeSubtypes0();
        } finally {
            completingSubtypes = false;
        }
    }

    private static void completeSubtypes0() {
        int added = 0;
        for (Item item : new ArrayList<>(MOD_ITEMS)) {
            if (!hasSubtypes(item) && !SUBTYPE_FAILURES.contains(item) && !DEFERRED_ENUMERATION.contains(item)) continue;
            Map<Integer, net.minecraft.world.item.Item> variants = VARIANTS.get(item);
            if (variants == null || item.getRegistryName() == null) continue;
            ResourceLocation base = BlockBridge1122.modernId(item.getRegistryName());
            var listed = metas(item);
            for (int meta : listed) {
                if (variants.containsKey(meta)) continue;
                net.minecraft.world.item.Item modern;
                ResourceLocation id;
                if (item instanceof ItemBlock) {
                    var first = variants.values().iterator().next();
                    if (!(first instanceof Legacy1122BlockItem firstItem)) continue;
                    ResourceLocation firstId = BuiltInRegistries.ITEM.getKey(first);
                    modern = new Legacy1122BlockItem(item, meta, firstItem.getBlock(), properties(item));
                    id = ResourceLocation.fromNamespaceAndPath(firstId.getNamespace(), firstId.getPath() + "_" + meta);
                } else {
                    modern = new Legacy1122Item(item, meta, properties(item));
                    id = meta == 0 ? base : ResourceLocation.fromNamespaceAndPath(base.getNamespace(), base.getPath() + "_" + meta);
                }
                LegacyRegistrar.register(BuiltInRegistries.ITEM, id, modern);
                variants.put(meta, modern);
                added++;
            }
        }
        DEFERRED_ENUMERATION.clear();
        if (added > 0) LOG.info("{} item subtype(s) that depend on mod registries registered after them", added);
    }

    /** Call mod code defensively; retry on the post-init subtype pass when its dependencies may be ready. */
    static boolean hasSubtypes(Item item) {
        try {
            return item.getHasSubtypes();
        } catch (RuntimeException | LinkageError e) {
            if (SUBTYPE_FAILURES.add(item)) LOG.warn("Could not inspect subtypes of {} (will retry after initialization): {}", item.getRegistryName(), e.toString());
            return item.mcc$rawHasSubtypes();
        }
    }

    private static final java.util.Set<String> PROPERTY_FAILURES = new java.util.HashSet<>();

    private static void propertyFailure(Item item, String property, Throwable error) {
        String key = item.getClass().getName() + "." + property;
        if (PROPERTY_FAILURES.add(key)) LOG.warn("Could not inspect {} of {} (using its stored default): {}", property, item.getRegistryName(), error.toString());
    }

    static int maxDamage(Item item) {
        try { return item.getMaxDamage(); }
        catch (RuntimeException | LinkageError e) { propertyFailure(item, "maxDamage", e); return item.mcc$rawMaxDamage(); }
    }

    static boolean damageable(Item item) {
        try { return item.isDamageable(); }
        catch (RuntimeException | LinkageError e) { propertyFailure(item, "damageable", e); return item.mcc$rawDamageable(); }
    }

    static int stackLimit(Item item) {
        try { return item.getItemStackLimit(); }
        catch (RuntimeException | LinkageError e) { propertyFailure(item, "stackLimit", e); return item.mcc$rawStackLimit(); }
    }

    /** The metadata values the creative inventory lists for this item (at least 0). */
    static List<Integer> metas(Item item) {
        List<Integer> out = new ArrayList<>();
        // an item that never called setHasSubtypes but lists stacks of several metadata values in the creative inventory is still one item per
        // value in 1.12 (Galacticraft's buggy: 0 to 3 are the storage sizes); an item with durability uses its damage as damage instead
        boolean subtypes = hasSubtypes(item);
        if (subtypes || (maxDamage(item) <= 0 && !damageable(item))) {
            try {
                NonNullList<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> list = NonNullList.create();
                int depth = SUBTYPE_DISCOVERY_DEPTH.get();
                SUBTYPE_DISCOVERY_DEPTH.set(depth + 1);
                try {
                    item.getSubItems(CreativeTabs.SEARCH, list);
                    // many items list their subtypes only for their own tab (Electroblob's Wizardry spell books: `if (tab == WizardryTabs.SPELLS)`)
                    var own = item.getCreativeTab();
                    if (own != null && own != CreativeTabs.SEARCH) item.getSubItems(own, list);
                } finally {
                    if (depth == 0) SUBTYPE_DISCOVERY_DEPTH.remove(); else SUBTYPE_DISCOVERY_DEPTH.set(depth);
                }
                // an item without setHasSubtypes whose listed stacks carry NBT (Forestry's cans: meta 1 plus the fluid in the tag) is one item with data, not subtypes
                boolean tagged = false;
                if (!subtypes) for (var s : list) if (!s.isEmpty() && s.getItem() == item && s.hasTagCompound()) tagged = true;
                if (!tagged) for (var s : list) if (!s.isEmpty() && s.getItem() == item && s.getMetadata() >= 0 && !out.contains(s.getMetadata())) out.add(s.getMetadata());
                // Empty listings may be waiting for a mod registry; an NBT-only item intentionally has no metadata variants.
                if (out.isEmpty() && !tagged) DEFERRED_ENUMERATION.add(item);
                else DEFERRED_ENUMERATION.remove(item);
                try {
                    rememberNameSamples(item, list);
                } catch (RuntimeException | LinkageError ignored) {
                    // Diagnostics cannot change the result of mod subtype discovery.
                }
            } catch (RuntimeException | LinkageError e) {
                DEFERRED_ENUMERATION.add(item);
                // an item registered from inside its own constructor (IC2 registers in ItemIC2's, before ItemMulti sets the property getSubItems reads) is
                // listed again once the mods are initialised: only that second listing is worth a warning
                if (completingSubtypes) LOG.warn("Could not list the subtypes of {}: {}", item.getRegistryName(), e.toString());
                else LOG.debug("Could not list the subtypes of {} yet (listed again after initialization): {}", item.getRegistryName(), e.toString());
            }
        }
        if (out.isEmpty() || (!subtypes && !out.contains(0))) out.add(0, 0);
        return out;
    }

    static net.minecraft.world.item.Item.Properties properties(Item item) {
        var p = org.kylepitcock.legacyconnector.core.host.HostProperties.item();
        int maxDamage = maxDamage(item);
        if (damageable(item) && maxDamage > 0) p.durability(maxDamage + 1); // 1.12 broke at damage > max (max + 1 uses), the modern game at damage >= max
        else p.stacksTo(Math.max(1, Math.min(99, stackLimit(item))));
        var songKey = Records1122.songKey(item);
        if (songKey != null) p.jukeboxPlayable(songKey);
        if (item instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFood food) {
            // Construction can precede a mod's other registrations; never query subclass callbacks with an empty stack here.
            var b = new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(food.mcc$rawHealAmount())
                    .saturationModifier(food.mcc$rawSaturationModifier());
            if (food.mcc$alwaysEdible()) b.alwaysEdible();
            if (food instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSoup) b.usingConvertsTo(net.minecraft.world.item.Items.BOWL);
            try {
                var effect = food.mcc$potionEffect() == null ? null : food.mcc$potionEffect().mcc$toModern();
                if (effect != null) b.effect(() -> new net.minecraft.world.effect.MobEffectInstance(effect), food.mcc$potionEffectProbability());
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Could not read the food effect of {}: {}", item.getRegistryName(), e.toString());
            }
            p.food(b.build());
        }
        return p;
    }
}
