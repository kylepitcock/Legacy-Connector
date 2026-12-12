package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.kylepitcock.legacyconnector.core.Ids;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;

/** Mod-created legacy creative tabs become modern tabs; items in vanilla legacy tabs join the modern vanilla tabs. */
public final class CreativeTabBridge {
    private static final List<CreativeTabs> CUSTOM = new ArrayList<>();
    /** Modern id of the legacy mod that created each tab. */
    private static final java.util.Map<CreativeTabs, String> OWNER = new java.util.IdentityHashMap<>();

    /** The modern tab id of each legacy custom tab (filled by {@link #registerTabs}; tabs that share a label get numbered ids). */
    private static final java.util.Map<CreativeTabs, ResourceLocation> TAB_IDS = new java.util.IdentityHashMap<>();

    private CreativeTabBridge() {}

    /** The id of the modern creative tab of a legacy custom tab, or null for vanilla tabs and tabs not registered (yet). */
    public static synchronized ResourceLocation modernTabId(CreativeTabs tab) {
        return TAB_IDS.get(tab);
    }

    /** The ids of the modern tabs created for the tabs the mod with this modern id made. */
    public static synchronized java.util.List<ResourceLocation> modernTabIdsOf(String modernModId) {
        java.util.List<ResourceLocation> out = new ArrayList<>();
        for (var e : TAB_IDS.entrySet()) if (modernModId.equals(OWNER.get(e.getKey())) && !out.contains(e.getValue())) out.add(e.getValue());
        return out;
    }

    public static synchronized void onTabCreated(CreativeTabs tab) {
        CUSTOM.add(tab);
        org.kylepitcock.legacyconnector.v1_7_10.LegacyModContainer1710 owner = org.kylepitcock.legacyconnector.v1_7_10.LegacyModContainer1710.active();
        if (owner != null) OWNER.put(tab, owner.record().modernId);
    }

    /** Registers modern tabs for every legacy custom tab; runs at the end of legacy loading. */
    public static synchronized void registerTabs() {
        for (CreativeTabs tab : CUSTOM) {
            // A mod that failed to load would crash the creative screen through its tab's callbacks.
            if (org.kylepitcock.legacyconnector.core.LegacyLifecycle.isFailed(OWNER.get(tab))) continue;
            ResourceLocation id = TAB_IDS.get(tab);
            if (id == null) {
                // every CreativeTabs instance was a tab of its own, also when two have one label (HEE's items and charms tabs)
                String path = "legacy_" + Ids.normalizePath(tab.getTabLabel()).replace('/', '_').replace('.', '_');
                id = ResourceLocation.fromNamespaceAndPath("legacyconnector", path);
                for (int n = 2; new java.util.HashSet<>(TAB_IDS.values()).contains(id); n++) id = ResourceLocation.fromNamespaceAndPath("legacyconnector", path + "_" + n);
                TAB_IDS.put(tab, id);
            }
            if (BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(id)) continue;
            CreativeModeTab modern = CreativeModeTab.builder()
                    .title(tabTitle(tab))
                    .icon(() -> icon(tab).copy())
                    .displayItems((params, output) -> {
                        for (net.minecraft.world.item.ItemStack s : contents(tab)) acceptWithTwin(output, s);
                    })
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .build();
            LegacyRegistrar.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, modern);
        }
        registerUnlistedTabs();
    }

    /** Source versions with numeric ids, whose mods' creative listings were read by NEI-era tools, not only by the tabs (1.4.7 to 1.6.4). */
    private static boolean numericIdVersion(String version) {
        return "1.4.7".equals(version) || "1.5.2".equals(version) || "1.6.4".equals(version);
    }

    /**
     * Whether the mod's own class (not the shim base) declares one of the creative-listing methods: {@code getSubBlocks},
     * {@code getSubItems} or the 1.4.7 Forge hook {@code addCreativeItems}. A mod that writes these means to list the stacks.
     */
    private static boolean modListsSubtypes(Class<?> c) {
        for (; c != null && c != Object.class && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                String n = m.getName();
                if (n.equals("getSubBlocks") || n.equals("getSubItems") || n.equals("addCreativeItems")) return true;
            }
        }
        return false;
    }

    /**
     * 1.4.7 to 1.6.4 mods (RedPower 2's world blocks) give a block no creative tab but list its subtypes through
     * {@code addCreativeItems}/{@code getSubBlocks}: NEI and the search list read that listing, no tab did. Those stacks get
     * one extra modern tab per mod, so they show in the creative inventory and in JEI. Items with no listing method of their
     * own (technical blocks: multiblock parents, lit machines) stay hidden, as in the original.
     */
    private static final java.util.Map<String, List<Item>> UNLISTED_GROUPS = new java.util.LinkedHashMap<>();

    private static void acceptWithTwin(CreativeModeTab.Output output, net.minecraft.world.item.ItemStack stack) {
        output.accept(stack);
        var twin = TwinOreItems1710.twinStack(stack);
        if (twin != null) output.accept(twin);
    }

    private static void registerUnlistedTabs() {
        java.util.Map<String, List<Item>> groups = new java.util.LinkedHashMap<>();
        for (Item item : ItemBridge.modItems()) {
            try {
                if (item.getCreativeTab() != null) continue;
                // a block whose mod never named it (IC2's placed cable block: the real item is ItemCable) is a technical block, not listed
                String unlocalized = item.getUnlocalizedName();
                if (unlocalized == null || unlocalized.equals("tile.null") || unlocalized.equals("item.null")) continue;
                net.minecraft.world.item.Item variant = item.mcc$variants.get(0);
                if (variant == null) continue;
                String ns = BuiltInRegistries.ITEM.getKey(variant).getNamespace();
                org.kylepitcock.legacyconnector.core.LegacyModRecord rec = org.kylepitcock.legacyconnector.core.LegacyMods.find(ns);
                boolean pre13 = rec != null && rec.metadata != null && rec.metadata.has("sourceVersion") && "1.2.5".equals(rec.metadata.get("sourceVersion").getAsString());
                if (rec == null || !(numericIdVersion(rec.version) || pre13)) continue;
                Class<?> listing = item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock ib && ib.mcc$block() != null ? ib.mcc$block().getClass() : item.getClass();
                // Minecraft 1.2.5 had no creative tabs for mods at all (NEI listed what the mod registered): every item of such a mod is findable
                if (!pre13 && !modListsSubtypes(listing) && !modListsSubtypes(item.getClass())) continue;
                groups.computeIfAbsent(ns, k -> new ArrayList<>()).add(item);
            } catch (RuntimeException | LinkageError e) {
                // an item whose tab or listing throws stays hidden
            }
        }
        UNLISTED_GROUPS.clear();
        UNLISTED_GROUPS.putAll(groups);
        if (!groups.isEmpty()) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Tabs").info("Creative tabs for items the mods list but give no tab (1.4.7 to 1.6.4): {}",
                    groups.entrySet().stream().map(g -> g.getKey() + "=" + g.getValue().size()).toList());
        }
        for (var e : groups.entrySet()) {
            String ns = e.getKey();
            List<Item> items = e.getValue();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("legacyconnector", "unlisted_" + Ids.normalizePath(ns).replace('/', '_').replace('.', '_'));
            if (BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(id)) continue;
            org.kylepitcock.legacyconnector.core.LegacyModRecord rec = org.kylepitcock.legacyconnector.core.LegacyMods.find(ns);
            String title = rec == null ? ns : rec.name();
            CreativeModeTab modern = CreativeModeTab.builder()
                    .title(Component.literal(title))
                    .icon(() -> {
                        for (net.minecraft.world.item.ItemStack s : unlistedContents(items)) return s.copy();
                        return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOK);
                    })
                    .displayItems((params, output) -> {
                        for (net.minecraft.world.item.ItemStack s : unlistedContents(items)) acceptWithTwin(output, s);
                    })
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .build();
            LegacyRegistrar.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, modern);
        }
    }

    private static boolean declaresAddCreativeItems(Class<?> c) {
        for (; c != null && c != Object.class && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) if (m.getName().equals("addCreativeItems")) return true;
        }
        return false;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<net.minecraft.world.item.ItemStack> unlistedContents(List<Item> items) {
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        for (Item item : items) {
            List raw = new ArrayList();
            try {
                if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock ib && ib.mcc$block() != null && declaresAddCreativeItems(ib.mcc$block().getClass())) {
                    // the mod's own 1.4.7 listing is authoritative (shim base classes such as BlockFlower list vanilla subtypes of their own)
                    java.util.ArrayList<Object> own = new java.util.ArrayList<>();
                    ib.mcc$block().addCreativeItems(own);
                    raw.addAll(own);
                } else {
                    item.getSubItems(item, null, raw);
                }
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            for (Object o : raw) {
                if (o instanceof ItemStack s && safeNonEmpty(s)) {
                    net.minecraft.world.item.ItemStack m = s.mcc$modern().copy();
                    m.setCount(1);
                    if (out.stream().noneMatch(x -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(x, m))) out.add(m);
                }
            }
        }
        return out;
    }

    /**
     * The title as 1.7.10's creative screen drew it: {@code I18n.format(tab.getTranslatedTabLabel())}. The base method gives
     * "itemGroup.<label>", but mods override it with a literal or already translated name (Railcraft's "Railcraft" for label
     * "railcraft", Ender Zoo's "EnderZoo", Nuclear Control's translated "nc.itemgroup.tab"), which I18n left as it was. A key
     * the lang files lack falls back to the label; a tab with no label (Nuclear Control 2) would read "itemGroup.", so it is
     * titled by its mod.
     */
    private static Component tabTitle(CreativeTabs tab) {
        String label = tab.getTabLabel();
        String key = null;
        try {
            key = tab.getTranslatedTabLabel();
        } catch (RuntimeException | LinkageError e) {
            // a client-only override that needs the game: use the base key
        }
        if (key == null || key.isEmpty()) key = label == null || label.isEmpty() ? null : "itemGroup." + label;
        if (key != null && !key.equals("itemGroup.")) {
            boolean baseKey = key.startsWith("itemGroup.");
            String fallback = baseKey && label != null && !label.isEmpty() ? label : key;
            return Component.translatableWithFallback(key, fallback);
        }
        String owner = OWNER.get(tab);
        return Component.literal(owner != null ? owner : "Legacy mod");
    }

    /** One line per mod-created tab: how many stacks it lists (the creative screen shows exactly these). */
    public static synchronized String mcc$selfTest() {
        StringBuilder sb = new StringBuilder();
        long total = System.nanoTime();
        for (CreativeTabs tab : CUSTOM) {
            int n;
            long start = System.nanoTime();
            try {
                n = contents(tab).size();
            } catch (RuntimeException | LinkageError e) {
                sb.append("\n  ").append(tab.getTabLabel()).append(": threw ").append(e);
                continue;
            }
            sb.append(diagnose(tab));
            sb.append("\n  ").append(tab.getTabLabel()).append(": ").append(n).append(" stacks in ").append((System.nanoTime() - start) / 1_000_000)
                    .append(" ms, owner ").append(OWNER.get(tab));
        }
        for (var e : UNLISTED_GROUPS.entrySet()) {
            sb.append("\n  unlisted ").append(e.getKey()).append(": ").append(unlistedContents(e.getValue()).size()).append(" stacks of ").append(e.getValue().size()).append(" items");
        }
        sb.append("\n  all tabs: ").append((System.nanoTime() - total) / 1_000_000).append(" ms");
        sb.append(modernSelfTest());
        return sb.toString();
    }

    /** The modern tabs as the creative screen builds them: one line per legacy tab with the number of stacks the screen shows. */
    private static String modernSelfTest() {
        StringBuilder sb = new StringBuilder();
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return "";
        try {
            CreativeModeTabs.tryRebuildTabContents(server.getWorldData().enabledFeatures(), true, server.registryAccess());
        } catch (RuntimeException | LinkageError e) {
            return "\n  modern tabs: rebuilding threw " + e;
        }
        for (var e : TAB_IDS.entrySet()) {
            CreativeModeTab modern = BuiltInRegistries.CREATIVE_MODE_TAB.get(e.getValue());
            sb.append("\n  modern ").append(e.getValue()).append(": ")
                    .append(modern == null ? "not registered" : modern.getDisplayItems().size() + " stacks shown, displayed " + modern.shouldDisplay());
        }
        return sb.toString();
    }

    /** Self test diagnostic: what the tab's legacy listing returned against what survives into the modern tab, and items naming the tab that list nothing. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String diagnose(CreativeTabs tab) {
        try {
            List raw = new ArrayList();
            tab.displayAllReleventItems(raw);
            int empty = 0, dup = 0, ok = 0;
            List<net.minecraft.world.item.ItemStack> seen = new ArrayList<>();
            List<String> samples = new ArrayList<>();
            for (Object o : raw) {
                if (!(o instanceof ItemStack s) || !safeNonEmpty(s)) {
                    empty++;
                    if (samples.size() < 12 && o instanceof ItemStack s2) samples.add("empty:" + s2.getItem());
                    continue;
                }
                net.minecraft.world.item.ItemStack m = s.mcc$modern().copy();
                m.setCount(1);
                if (seen.stream().anyMatch(x -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(x, m))) {
                    dup++;
                    if (samples.size() < 12) samples.add("dup:" + m.getItem());
                    continue;
                }
                seen.add(m);
                ok++;
            }
            java.util.Set<net.minecraft.world.item.Item> listed = new java.util.HashSet<>();
            for (net.minecraft.world.item.ItemStack m : seen) listed.add(m.getItem());
            List<String> missing = new ArrayList<>();
            int unlisted = 0;
            for (Item item : ItemBridge.modItems()) {
                try {
                    if (item.getCreativeTab() != tab) continue;
                    boolean any = false;
                    for (net.minecraft.world.item.Item v : item.mcc$variants.values()) if (v != null && listed.contains(v)) any = true;
                    if (!any) {
                        unlisted++;
                        if (missing.size() < 25) missing.add(item.getClass().getSimpleName() + "/" + item.mcc$variants.get(0));
                    }
                } catch (RuntimeException | LinkageError e) {
                    // skipped
                }
            }
            return "\n  " + tab.getTabLabel() + ": legacy listing " + raw.size() + " stacks, " + ok + " kept, " + empty + " empty, " + dup + " duplicate " + samples
                    + "; " + unlisted + " item(s) name the tab but list nothing " + missing;
        } catch (RuntimeException | LinkageError e) {
            return "";
        }
    }

    /** The icon of every tab, worked out once: the creative screen asks for it every frame and the fallback lists the whole tab. */
    private static final java.util.Map<CreativeTabs, net.minecraft.world.item.ItemStack> ICONS = new java.util.IdentityHashMap<>();

    /** The legacy icon, or the tab's first item if the legacy code throws or has none. */
    private static synchronized net.minecraft.world.item.ItemStack icon(CreativeTabs tab) {
        net.minecraft.world.item.ItemStack cached = ICONS.get(tab);
        if (cached != null) return cached;
        net.minecraft.world.item.ItemStack icon = null;
        try {
            ItemStack legacy = tab.getIconItemStack();
            if (legacy != null && !legacy.mcc$modern().isEmpty()) icon = legacy.mcc$modern().copy();
        } catch (RuntimeException | LinkageError e) {
            // fall through
        }
        if (icon == null) {
            List<net.minecraft.world.item.ItemStack> items = contents(tab);
            icon = items.isEmpty() ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOK) : items.get(0);
        }
        ICONS.put(tab, icon);
        return icon;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static List<net.minecraft.world.item.ItemStack> contents(CreativeTabs tab) {
        List raw = new ArrayList();
        try {
            tab.displayAllReleventItems(raw);
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Tabs").warn("Creative tab {} failed to list items", tab.getTabLabel(), e);
        }
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        for (Object o : raw) {
            if (o instanceof ItemStack s && safeNonEmpty(s)) {
                net.minecraft.world.item.ItemStack m = s.mcc$modern().copy();
                m.setCount(1);
                if (out.stream().noneMatch(x -> net.minecraft.world.item.ItemStack.isSameItemSameComponents(x, m))) out.add(m);
            }
        }
        return out;
    }

    private static boolean safeNonEmpty(ItemStack s) {
        try {
            if (s.mcc$count() <= 0 || s.mcc$modern().isEmpty()) return false;
            return !org.kylepitcock.legacyconnector.core.LegacyLifecycle.isFailed(BuiltInRegistries.ITEM.getKey(s.mcc$modern().getItem()).getNamespace());
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Adds legacy mod items whose legacy tab is a vanilla tab to the corresponding modern tab. */
    public static void onBuildContents(BuildCreativeModeTabContentsEvent event) {
        ResourceKey<CreativeModeTab> key = event.getTabKey();
        for (Item item : ItemBridge.modItems()) {
            CreativeTabs tab;
            try {
                tab = item.getCreativeTab();
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            if (tab == null || tab.mcc$vanillaTab() == null) continue;
            ResourceKey<CreativeModeTab> target = ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.withDefaultNamespace(tab.mcc$vanillaTab()));
            if (!target.equals(key)) continue;
            List<Object> list = new ArrayList<>();
            try {
                item.getSubItems(item, tab, list);
            } catch (RuntimeException | LinkageError e) {
                continue;
            }
            for (Object o : list) {
                if (o instanceof ItemStack s && safeNonEmpty(s)) {
                    net.minecraft.world.item.ItemStack m = s.mcc$modern().copy();
                    m.setCount(1);
                    var twin = TwinOreItems1710.twinStack(m);
                    try {
                        event.accept(m);
                    } catch (IllegalArgumentException | IllegalStateException duplicate) {
                        // Already present (e.g. two legacy items flattened to the same modern stack).
                    }
                    // a stone ore's deepslate item is listed next to it, as in the mod's own tab
                    if (twin != null) {
                        try {
                            event.accept(twin);
                        } catch (IllegalArgumentException | IllegalStateException duplicate) {
                            // already listed
                        }
                    }
                }
            }
        }
    }
}
