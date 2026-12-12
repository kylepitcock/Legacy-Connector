package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The 1.12.2 Forge registries mods register into from {@code RegistryEvent.Register}: each keeps the legacy objects by name
 * and hands a new entry to a bridge that creates and registers the modern block or item.
 */
public final class Registries1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Registry");

    /** Namespaces of modern mods that stand in for a legacy library (see LibraryBridges): their items can be looked up in the legacy item registry. */
    private static final java.util.Set<String> BRIDGED_NAMESPACES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Makes the items of a modern mod visible to legacy code by name (wrapped on first lookup). */
    public static void bridgeModernItems(String namespace) {
        BRIDGED_NAMESPACES.add(namespace);
    }

    public static final Reg<Block> BLOCKS =new Reg<>(Block.class, BlockBridge1122::register);
    public static final Reg<Item> ITEMS = new Reg<>(Item.class, ItemBridge1122::register);
    public static final Reg<legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe> RECIPES =
            new Reg<>(legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe.class, RecipeBridge1122::add);
    /** Registries whose entry classes only the synthesizer provides (biomes, entities, villager professions, potion types): typed when their event is posted. */
    public static final Reg<legacyconnector.v1_12_2.net.minecraft.world.biome.Biome> BIOMES =
            new Reg<>(legacyconnector.v1_12_2.net.minecraft.world.biome.Biome.class, b -> {});
    public static final Reg<legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry> ENTITIES =
            new Reg<>(legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry.class, e -> org.kylepitcock.legacyconnector.v1_12_2.entity.Hosts1122.register(e));

    static {
        RECIPES.trailing = ModernRecipes1122::iterated;
        ENTITIES.vanilla = Registries1122::vanillaEntities;
        // the vanilla biomes register themselves when the constants class loads: a mod walking Biome.REGISTRY (BiomeDictionary spawn setups) must see them
        BIOMES.vanilla = reg -> {
            try {
                Class.forName("legacyconnector.v1_12_2.net.minecraft.init.Biomes", true, Registries1122.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                // only the mods' biomes then
            }
        };
    }

    /** The 1.12 registry names of the vanilla biomes that differ from the lower-case name of their {@code Biomes} constant. */
    private static final Map<String, String> BIOME_REGISTRY_NAMES = Map.of("beaches", "beach", "taiga_cold", "cold_taiga", "taiga_cold_hills", "cold_taiga_hills",
            "smaller_extreme_hills", "extreme_hills_edge", "ice_flats", "ice_plains", "savanna_rock", "savanna_plateau");

    /** 1.12 entity ids the 1.13+ renames changed (legacy -> modern). */
    private static final Map<String, String> ENTITY_RENAMES = Map.ofEntries(
            Map.entry("zombie_pigman", "zombified_piglin"), Map.entry("snowman", "snow_golem"),
            Map.entry("villager_golem", "iron_golem"), Map.entry("commandblock_minecart", "command_block_minecart"),
            Map.entry("xp_orb", "experience_orb"), Map.entry("xp_bottle", "experience_bottle"),
            Map.entry("ender_crystal", "end_crystal"), Map.entry("evocation_illager", "evoker"),
            Map.entry("vindication_illager", "vindicator"), Map.entry("illusion_illager", "illusioner"),
            Map.entry("evocation_fangs", "evoker_fangs"), Map.entry("fireworks_rocket", "firework_rocket"),
            Map.entry("eye_of_ender_signal", "eye_of_ender"));

    /** The modern id of a 1.12 entity id (mods' ids and unchanged ones are returned as they are). */
    static String modernEntityId(String id) {
        String path = id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id.indexOf(':') < 0 ? id : null;
        String renamed = path == null ? null : ENTITY_RENAMES.get(path);
        return renamed == null ? id : "minecraft:" + renamed;
    }

    /** The registry key of a native entity as exposed by the legacy entity registry. */
    public static ResourceLocation legacyEntityKey(net.minecraft.world.entity.EntityType<?> type) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null) return null;
        String path = id.getPath();
        if ("minecraft".equals(id.getNamespace())) {
            for (var rename : ENTITY_RENAMES.entrySet()) {
                if (rename.getValue().equals(path)) { path = rename.getKey(); break; }
            }
        }
        return new ResourceLocation(id.getNamespace(), path);
    }

    private static final java.util.Set<String> MISC_MOBS = java.util.Set.of("villager", "iron_golem", "snow_golem", "wandering_trader");

    /** Use the same concrete 1.12 class as the view of a modern vanilla entity. */
    static Class<? extends legacyconnector.v1_12_2.net.minecraft.entity.Entity> vanillaEntityClass(net.minecraft.world.entity.EntityType<?> type) {
        var name = org.kylepitcock.legacyconnector.v1_12_2.entity.VanillaEntities1122.mcc$legacyNameOf(type);
        return vanillaEntityClassByName(name);
    }

    static Class<? extends legacyconnector.v1_12_2.net.minecraft.entity.Entity> vanillaEntityClassByName(String name) {
        if (name == null) return null;
        Class<?> cls = org.kylepitcock.legacyconnector.v1_12_2.entity.VanillaEntities1122.mcc$legacyClass(name);
        return cls == null ? null : cls.asSubclass(legacyconnector.v1_12_2.net.minecraft.entity.Entity.class);
    }

    /** Fallback when no concrete 1.12 shim exists: mobs are EntityLiving (EnderIO lists mobs by it). */
    @SuppressWarnings("unchecked")
    private static Class<? extends legacyconnector.v1_12_2.net.minecraft.entity.Entity> entityBase(net.minecraft.world.entity.EntityType<?> type) {
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        boolean mob = type.getCategory() != net.minecraft.world.entity.MobCategory.MISC || MISC_MOBS.contains(path)
                || path.equals("ender_dragon") || path.equals("wither");
        if (mob) {
            for (String prefix : new String[] {"legacyconnector.v1_12_2.", "legacyconnector_synth.v1_12_2."}) {
                try {
                    return (Class<? extends legacyconnector.v1_12_2.net.minecraft.entity.Entity>) Class.forName(prefix + "net.minecraft.entity.EntityLiving",
                            false, Thread.currentThread().getContextClassLoader());
                } catch (ClassNotFoundException | LinkageError | ClassCastException e) {
                    // next
                }
            }
            return legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase.class;
        }
        return legacyconnector.v1_12_2.net.minecraft.entity.Entity.class;
    }

    /** Vanilla entity types as legacy entries (Bountiful lists them by name), under their 1.12 ids. */
    private static void vanillaEntities(Reg<legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry> reg) {
        Map<String, String> legacyName = new java.util.HashMap<>();
        ENTITY_RENAMES.forEach((legacy, modern) -> legacyName.put(modern, legacy));
        for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!"minecraft".equals(id.getNamespace())) continue;
            String path = legacyName.getOrDefault(id.getPath(), id.getPath());
            var concrete = vanillaEntityClass(type);
            var entry = new legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry(
                    concrete != null ? concrete : entityBase(type), path);
            entry.mcc$setConcreteVanillaClass(concrete != null);
            entry.setRegistryName(new ResourceLocation("minecraft", path));
            reg.registerVanilla(entry);
        }
    }
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static final Reg VILLAGER_PROFESSIONS = new Reg(null, o -> {});
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static final Reg POTION_TYPES = new Reg(null, o -> {});
    public static final Reg<legacyconnector.v1_12_2.net.minecraft.potion.Potion> POTIONS = new Reg<>(legacyconnector.v1_12_2.net.minecraft.potion.Potion.class, org.kylepitcock.legacyconnector.v1_12_2.entity.Effects1122::register);
    public static final Reg<legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment> ENCHANTMENTS =
            new Reg<>(legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment.class, e -> {});

    static {
        POTIONS.vanillaIds(1, "speed slowness haste mining_fatigue strength instant_health instant_damage jump_boost nausea regeneration resistance "
                + "fire_resistance water_breathing invisibility blindness night_vision hunger weakness poison wither health_boost absorption "
                + "saturation glowing levitation luck unluck");
        ENCHANTMENTS.vanillaIds(0, "protection fire_protection feather_falling blast_protection projectile_protection respiration aqua_affinity thorns "
                + "depth_strider frost_walker binding_curse - - - - - sharpness smite bane_of_arthropods knockback fire_aspect looting sweeping - - - - - - - - - "
                + "efficiency silk_touch unbreaking fortune - - - - - - - - - - - - power punch flame infinity - - - - - - - - - luck_of_the_sea lure "
                + "- - - - - - - mending vanishing_curse");
    }
    public static final Reg<legacyconnector.v1_12_2.net.minecraft.util.SoundEvent> SOUND_EVENTS =
            new Reg<>(legacyconnector.v1_12_2.net.minecraft.util.SoundEvent.class, s -> {});

    /** ForgeRegistries.DATA_SERIALIZERS: a serializer is numbered when its entry is made (DataSerializerEntry), registering only records it. */
    public static final Reg<legacyconnector.v1_12_2.net.minecraftforge.registries.DataSerializerEntry> DATA_SERIALIZERS =
            new Reg<>(legacyconnector.v1_12_2.net.minecraftforge.registries.DataSerializerEntry.class, e -> {});

    private static final java.util.List<Reg<?>> CUSTOM =new java.util.ArrayList<>();

    /** A registry a mod made with RegistryBuilder. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static synchronized <V extends IForgeRegistryEntry<V>> Reg<V> custom(ResourceLocation name, Class<V> type) {
        return custom(name, type, null);
    }

    public static synchronized <V extends IForgeRegistryEntry<V>> Reg<V> custom(ResourceLocation name, Class<V> type,
            legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry.DummyFactory<V> factory) {
        Reg<V> reg = new Reg<>(type, v -> {}, factory);
        CUSTOM.add(reg);
        if (name != null) CUSTOM_NAMES.put(reg, name);
        return reg;
    }

    private static final Map<Reg<?>, ResourceLocation> CUSTOM_NAMES = new java.util.IdentityHashMap<>();

    /** The name a mod gave its own registry (RegistryManager.getName), or null. */
    public static synchronized ResourceLocation customName(Object registry) {
        return CUSTOM_NAMES.get(registry);
    }

    public static synchronized java.util.List<Reg<?>> customRegistries() {
        return new java.util.ArrayList<>(CUSTOM);
    }

    /** A legacy-style numbered view of a Forge registry (Item.REGISTRY, Block.REGISTRY, ...), live over the registered objects. */
    public static <V extends legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry<V>>
            legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespacedDefaultedByKey<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, V> view(Reg<V> reg, String defaultKey) {
        return new legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespacedDefaultedByKey<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, V>(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(defaultKey)) {
            @Override
            public synchronized V getObject(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation name) {
                V v = reg.find(name);
                if (v != null) return v;
                V fallback = super.getObject(name);
                return fallback != null ? fallback : reg.getValue(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(defaultKey));
            }

            @Override
            public synchronized legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation getNameForObject(V value) {
                return reg.getKey(value);
            }

            @Override
            public synchronized java.util.Set<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation> getKeys() {
                return reg.getKeys();
            }

            @Override
            public synchronized int getIDForObject(V value) {
                return reg.getID(value);
            }

            @Override
            public synchronized V getObjectById(int id) {
                return reg.getValue(id);
            }

            @Override
            public boolean containsKey(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation key) {
                return reg.containsKey(key);
            }

            @Override
            public java.util.Iterator<V> iterator() {
                return reg.walk();
            }
        };
    }

    private Registries1122() {}

    /** Registers Forge's legacy-only universal bucket before item registry events, outside registry locks. */
    public static void registerForgeBucket() {
        if (!legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.isUniversalBucketEnabled()) return;
        var bucket = legacyconnector.v1_12_2.net.minecraftforge.common.ForgeModContainer.mcc$get$universalBucket(null);
        ITEMS.registerVanilla(bucket);
    }


    /** The item registered for a block (its ItemBlock), or null. */
    public static Item itemOf(Block block) {
        return ItemBridge1122.itemOf(block);
    }

    public static final class Reg<V extends IForgeRegistryEntry<V>> extends legacyconnector.v1_12_2.net.minecraftforge.registries.ForgeRegistry<V> {
        private Class<V> type;
        private final Map<ResourceLocation, V> byName = new LinkedHashMap<>();
        private final Map<V, ResourceLocation> byValue = new IdentityHashMap<>();
        private final Consumer<V> onRegister;
        /** Adds the vanilla entries on first read, for registries whose vanilla objects nobody names through a constant. */
        Consumer<Reg<V>> vanilla;
        /** An entry that only a walk of the registry sees, after the registered ones; null from the supplier for none. */
        java.util.function.Supplier<V> trailing;

        private java.util.Iterator<V> walk() {
            java.util.List<V> values = getValues();
            V last = trailing == null ? null : trailing.get();
            if (last == null) return values.iterator();
            return java.util.stream.Stream.concat(values.stream(), java.util.stream.Stream.of(last)).iterator();
        }

        Reg(Class<V> type, Consumer<V> onRegister) {
            this(type, onRegister, null);
        }

        Reg(Class<V> type, Consumer<V> onRegister,
                legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry.DummyFactory<V> factory) {
            super(factory);
            this.type = type;
            this.onRegister = onRegister;
        }

        /** Adds a vanilla object so lookups by name find it; it is not registered with the modern registries. */
        private void ensureVanilla() {
            var fill = vanilla;
            if (fill == null) return;
            vanilla = null;
            fill.accept(this);
        }

        public synchronized void registerVanilla(V value) {
            ResourceLocation name = value.getRegistryName();
            byName.putIfAbsent(name, value);
            byValue.putIfAbsent(value, name);
            valuesSnapshot = null;
        }

        /** Types a registry whose entry class is synthesized: the class is looked up by its legacy name once. */
        @SuppressWarnings("unchecked")
        public void mcc$type(String legacyClass) {
            if (type != null) return;
            try {
                type = (Class<V>) Class.forName("legacyconnector_synth.v1_12_2." + legacyClass, false, Thread.currentThread().getContextClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                try {
                    type = (Class<V>) Class.forName("legacyconnector.v1_12_2." + legacyClass, false, Thread.currentThread().getContextClassLoader());
                } catch (ClassNotFoundException | LinkageError e2) {
                    // stays untyped: its event is not posted
                }
            }
        }

        /** The numbers 1.12 gave vanilla entries, by path (potions and enchantments, which mods name by number). */
        private Map<String, Integer> vanillaIds = Map.of();
        private int numbered;

        /** @param names the vanilla entries in id order from {@code first}, null or empty for a gap */
        void vanillaIds(int first, String names) {
            Map<String, Integer> ids = new java.util.HashMap<>();
            String[] split = names.split(" ", -1);
            for (int i = 0; i < split.length; i++) if (!split[i].equals("-")) ids.put(split[i], first + i);
            vanillaIds = ids;
        }

        /**
         * Numeric ids are registration order (after the vanilla numbers, where those are fixed); the numbering is rebuilt after the registry
         * grows, so lookups stay O(1).
         */
        private java.util.List<V> byId;
        private Map<V, Integer> idOf;
        /** The answer of {@link #getValues()} until the next change (cleared by every write to {@link #byName}). */
        private java.util.List<V> valuesSnapshot;

        private void numbering() {
            ensureVanilla();
            if (byId != null && numbered == byName.size()) return;
            numbered = byName.size();
            idOf = new IdentityHashMap<>();
            if (vanillaIds.isEmpty()) {
                byId = new ArrayList<>(byName.values());
                for (int i = 0; i < byId.size(); i++) idOf.putIfAbsent(byId.get(i), i);
                return;
            }
            int next = java.util.Collections.max(vanillaIds.values()) + 1;
            byId = new ArrayList<>(java.util.Collections.nCopies(next, (V) null));
            for (var e : byName.entrySet()) {
                Integer fixed = "minecraft".equals(e.getKey().getNamespace()) ? vanillaIds.get(e.getKey().getPath()) : null;
                if (fixed == null) {
                    fixed = byId.size();
                    byId.add(e.getValue());
                } else {
                    byId.set(fixed, e.getValue());
                }
                idOf.putIfAbsent(e.getValue(), fixed);
            }
        }

        @Override
        public int getID(V value) {
            int id = numberOf(value);
            // a stand-in for a modern-only item (kelp, smooth stone, a modern mod's item) joins the registry the first time its number is
            // asked: otherwise it read -1 until a later name lookup registered it, and hash keys built from the old number (CoFH's
            // ComparableItemStack, Item id << 16) stopped matching (a Thermal furnace lost its recipes after a world reload). Outside this
            // registry's lock: adopting takes Vanilla1122's lock, which registration paths hold before this one.
            if (id < 0 && type == Item.class && value instanceof Item item && Vanilla1122.adoptStandIn(item)) id = numberOf(value);
            return id;
        }

        private synchronized int numberOf(V value) {
            numbering();
            Integer id = idOf.get(value);
            return id == null ? -1 : id;
        }

        @Override
        public synchronized int getID(ResourceLocation name) {
            ensureVanilla();
            V v = byName.get(name);
            return v == null ? -1 : getID(v);
        }

        @Override
        public synchronized V getValue(int id) {
            numbering();
            return id >= 0 && id < byId.size() ? byId.get(id) : null;
        }

        @Override
        public boolean isLocked() {
            return false;
        }

        @Override
        public void unfreeze() {
        }

        @Override
        public synchronized V remove(ResourceLocation key) {
            V v = byName.remove(key);
            if (v != null) byValue.remove(v);
            byId = null;
            valuesSnapshot = null;
            return v;
        }

        @Override
        public Class<V> getRegistrySuperType() {
            return type;
        }

        @Override
        public synchronized void register(V value) {
            if (value == null) return; // a synthesized builder that produced nothing
            ResourceLocation name = value.getRegistryName();
            if (name == null) {
                LOG.warn("Ignoring an unnamed {} registration: {}", type.getSimpleName(), value);
                return;
            }
            // A lookup may have exposed a native block before the legacy registration event arrived.
            // Keep the original registration callback and its position in the legacy registry.
            V seen = byName.get(name);
            boolean replacesStandIn = seen instanceof Vanilla1122.VanillaBlock && !"minecraft".equals(name.getNamespace());
            if (replacesStandIn) {
                byValue.remove(seen);
                byId = null;
            } else if (seen != null) {
                V first = seen;
                // A mod's block under a vanilla name (Colored Redstone's dust, repeaters and comparators) replaced vanilla's in 1.12; the game's own cannot be
                // replaced, so the mod's block is registered in the mod's own namespace and the mod's items and code that use it work as they did.
                if (first != value && name.getNamespace().equals("minecraft") && value instanceof legacyconnector.v1_12_2.net.minecraft.block.Block
                        && value instanceof legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry.Impl<?> impl
                        && first.getClass().getName().startsWith("legacyconnector.v1_12_2.net.minecraft.")) {
                    String modId = legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry.Impl.mcc$activeModId();
                    ResourceLocation alias = new ResourceLocation(modId, name.getResourcePath());
                    if (!modId.equals("minecraft") && !byName.containsKey(alias)) {
                        LOG.info("Block {} of {} overrides the vanilla block of that name; registered as {}", value.getClass().getName(), modId, alias);
                        impl.mcc$overrideName(alias);
                        name = alias;
                    }
                }
            }
            if (!replacesStandIn && byName.containsKey(name)) {
                V first = byName.get(name);
                // the same object registered again (a mod that fills the event from two paths) is a no-op, as in Forge
                if (first != value) LOG.warn("{} {} registered twice; keeping the first (other instance of {}, first was {})", type.getSimpleName(), name, value.getClass().getName(), first.getClass().getName());
                return;
            }
            byName.put(name, value);
            byValue.put(value, name);
            valuesSnapshot = null;
            onRegister.accept(value);
            mcc$added(value);
            if (value instanceof legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry entry) entry.mcc$registered();
        }

        @SafeVarargs
        @Override
        public final void registerAll(V... values) {
            for (V v : values) register(v);
        }

        @Override
        public synchronized boolean containsKey(ResourceLocation key) {
            return find(key) != null;
        }

        @Override
        public synchronized boolean containsValue(V value) {
            return byValue.containsKey(value);
        }

        /** The block registry has a default: an unknown name gave air in 1.12, never null (Bonsai Trees builds states from missing blocks). */
        @Override
        public synchronized V getValue(ResourceLocation key) {
            V v = find(key);
            return v == null && key != null && type == Block.class ? find(new ResourceLocation("minecraft", "air")) : v;
        }

        /** What is registered under the name, or null. */
        @SuppressWarnings("unchecked")
        public synchronized V find(ResourceLocation key) {
            ensureVanilla();
            Vanilla1122.ensureLoaded();
            V v = byName.get(key);
            if (v == null && key != null && "minecraft".equals(key.getNamespace()) && type == legacyconnector.v1_12_2.net.minecraft.world.biome.Biome.class) {
                // the vanilla biomes are registered under their constant's name; 1.12 registered six of them under another (Open Terrain Generator asks for "ice_flats")
                String constant = BIOME_REGISTRY_NAMES.get(key.getPath());
                if (constant != null) v = byName.get(new ResourceLocation("minecraft", constant));
            }
            if (v == null && key != null && "minecraft".equals(key.getNamespace()) && (type == Block.class || type == Item.class)) {
                // a vanilla name nobody asked for through Blocks/Items yet
                Object made = type == Block.class ? Vanilla1122.blockByName(key.getPath()) : Vanilla1122.itemByName(key.getPath());
                v = (V) made;
            }
            if (v == null && key != null && type == Block.class && !"minecraft".equals(key.getNamespace())) {
                var id = net.minecraft.resources.ResourceLocation.tryBuild(key.getNamespace(), key.getPath());
                var host = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
                if (id != null && host.containsKey(id)) {
                    var modern = org.kylepitcock.legacyconnector.core.host.HostRegistries.get(host, id);
                    // Reading a native registry entry must not register its wrapper back into the host.
                    if (!(modern instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block)) {
                        v = (V) Vanilla1122.standInBlock(modern);
                        registerVanilla(v);
                    }
                }
            }
            if (v == null && key != null && type == Item.class && !BRIDGED_NAMESPACES.isEmpty() && BRIDGED_NAMESPACES.contains(key.getNamespace())) {
                // an item of a modern mod a bridge stands in for a legacy library with (Patchouli's guide book): wrapped like a vanilla one
                var id = net.minecraft.resources.ResourceLocation.tryBuild(key.getNamespace(), key.getPath());
                var modern = id == null ? java.util.Optional.<net.minecraft.world.item.Item>empty() : net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id);
                if (modern.isPresent()) v = (V) Vanilla1122.itemForModern(modern.get());
            }
            if (v == null && key != null && "minecraft".equals(key.getNamespace()) && type == legacyconnector.v1_12_2.net.minecraft.util.SoundEvent.class) {
                // a vanilla sound nobody asked for through SoundEvents yet (a packet names it): wrap the modern event
                var id = net.minecraft.resources.ResourceLocation.tryBuild("minecraft", key.getPath());
                var modern = id == null ? null : org.kylepitcock.legacyconnector.core.host.HostRegistries.get(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT, id);
                if (modern != null) {
                    var legacy = new legacyconnector.v1_12_2.net.minecraft.util.SoundEvent(key);
                    legacy.mcc$modern = modern;
                    legacy.setRegistryName(key);
                    v = (V) legacy;
                    registerVanilla(v);
                }
            }
            return v;
        }

        @Override
        public synchronized ResourceLocation getKey(V value) {
            ensureVanilla();
            ResourceLocation key = byValue.get(value);
            // a stand-in for a modern vanilla item 1.12.2 never had (copper ingot) is named but joins the registry only once its numeric id is
            // asked: mods that hash their stacks by registry name (NTM's ComparableStack) would otherwise swap it for a stick
            if (key == null && value instanceof Item item && item.mcc$vanillaModern != null) return item.getRegistryName();
            return key;
        }

        @Override
        public synchronized Set<ResourceLocation> getKeys() {
            ensureVanilla();
            return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(byName.keySet()));
        }

        @Override
        public synchronized java.util.List<V> getValues() {
            ensureVanilla();
            // one immutable snapshot per change of the registry: mods scan it per call (EntityList.getKey per entity per tick), and a copy per call
            // was a fifth of the server thread of a 1.12.2 pack
            var s = valuesSnapshot;
            if (s == null) valuesSnapshot = s = Collections.unmodifiableList(new ArrayList<>(byName.values()));
            return s;
        }

        @Override
        public java.util.Iterator<V> iterator() {
            return walk();
        }

        @Override
        public synchronized Set<Map.Entry<ResourceLocation, V>> getEntries() {
            ensureVanilla();
            return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(byName.entrySet()));
        }
    }
}
