package org.kylepitcock.legacyconnector.v1_7_10.entity;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.monster.IMob;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.kylepitcock.legacyconnector.core.Ids;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy entity classes as modern entity types. Each registered legacy class gets an {@link EntityType} whose
 * factory creates a host ({@link LegacyEntityHost}, {@link LegacyMobHost} or {@link LegacyMonsterHost}, chosen from
 * the legacy class hierarchy) that constructs the legacy object through its {@code (World)} constructor.
 *
 * <p>The host is bound to the legacy object before the legacy constructor runs (legacy constructors immediately
 * call entityInit, setSize, applyEntityAttributes and add AI tasks). Legacy objects that mods construct themselves
 * ({@code new EntityFoo(world)}) are adopted: a host is created for them on the spot.</p>
 */
public final class LegacyHosts {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Entities");

    public enum Kind {
        ENTITY, MOB, MONSTER
    }

    /** {@code translationKey}: the legacy entity name key ("entity.Thaumcraft.Firebat.name"). */
    public record Info(Class<?> legacyClass, ResourceLocation id, EntityType<?> type, Kind kind, String translationKey, String fallbackName) {}

    private static final Map<Class<?>, Info> BY_CLASS = new ConcurrentHashMap<>();
    private static final Map<EntityType<?>, Info> BY_TYPE = new ConcurrentHashMap<>();
    private static final Map<Kind, EntityType<?>> FALLBACK = new ConcurrentHashMap<>();
    private static final ThreadLocal<LegacyHost> BINDING = new ThreadLocal<>();
    private static final Set<Class<?>> FAILED = ConcurrentHashMap.newKeySet();

    private LegacyHosts() {}

    private static final Set<Class<?>> NBT_FAILED = ConcurrentHashMap.newKeySet();

    /**
     * Legacy entity code throwing while its NBT is read or written (a rocket without its type, a projectile without its shooter)
     * must not take down the chunk save or the load: the entity keeps what it had, and the first failure per class is logged.
     */
    static void nbtFailure(net.minecraft.world.entity.Entity host, String what, Throwable e) {
        if (NBT_FAILED.add(host.getClass())) {
            LOG.warn("A legacy entity threw while {} its NBT ({}); its saved data may be incomplete: {}", what, host.getType().getDescriptionId(), e.toString());
        }
    }

    /**
     * Whether a tag handed to an entity's load never came from its save: a spawner or /summon entity {@code {id: ...}} (every saved entity has
     * the "Air" tag). Legacy {@code readEntityFromNBT} only ever read what the same entity wrote (Twilight Forest's Naga reads its "Home" list
     * unconditionally), so a tag like that is not read as legacy data; the entity keeps its constructor defaults.
     */
    static boolean bareTag(net.minecraft.nbt.CompoundTag tag) {
        return !tag.contains("Air");
    }

    // ------------------------------------------------------------------ registration

    /** Legacy {@code EntityRegistry.registerModEntity}. Must run while registries are open (legacy loading). */
    public static synchronized Info register(Class<?> cls, String name, String modId, int trackingRange, int updateFrequency, boolean velocityUpdates) {
        return register(cls, name, modId, name, trackingRange, updateFrequency, velocityUpdates);
    }

    /** @param legacyName the entity's legacy name (FML prefixes mod entities with the legacy mod id: "Thaumcraft.Firebat") */
    public static synchronized Info register(Class<?> cls, String name, String modId, String legacyName, int trackingRange, int updateFrequency,
            boolean velocityUpdates) {
        Info existing = BY_CLASS.get(cls);
        if (existing != null) return existing;
        int[] override = trackingFor(cls);
        if (override != null) {
            trackingRange = override[0];
            updateFrequency = override[1];
            velocityUpdates = true;
        }
        if (!Entity.class.isAssignableFrom(cls) || EntityPlayer.class.isAssignableFrom(cls)) {
            LOG.warn("Not registering {} ({}): not a legacy entity class", name, cls.getName());
            return null;
        }
        registerFallbacks();
        Kind kind = kindOf(cls);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(modId, Ids.normalizePath(name).replace('/', '_'));
        if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            id = ResourceLocation.fromNamespaceAndPath(modId, id.getPath() + "_" + Integer.toHexString(cls.getName().hashCode()));
        }
        EntityType.Builder<?> builder = builder(kind, categoryOf(cls))
                .clientTrackingRange(Math.max(4, (trackingRange + 15) / 16))
                .updateInterval(Math.max(1, updateFrequency))
                .setShouldReceiveVelocityUpdates(velocityUpdates);
        EntityType<?> type = builder.build(id.toString());
        Info info = new Info(cls, id, type, kind, "entity." + legacyName + ".name", name);
        // Indexed before the registry callbacks so the type's factory can already resolve its class.
        BY_CLASS.put(cls, info);
        BY_TYPE.put(type, info);
        LegacyRegistrar.register(BuiltInRegistries.ENTITY_TYPE, id, type);
        return info;
    }

    /** Mod classes put into {@code EntityList} directly, waiting for the end of loading (FML's registrations come with more detail). */
    private static final Map<Class<?>, String[]> MAPPED = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>());

    /**
     * A mod called {@code EntityList.addMapping} itself (overhauls that take a vanilla name and id over for their subclass):
     * 1.7.10 saved and synced such an entity like any registered one.
     */
    public static void mapped(Class<?> cls, String name) {
        var mod = org.kylepitcock.legacyconnector.v1_7_10.LegacyModContainer1710.active();
        if (mod == null || cls == null || cls.getName().startsWith("legacyconnector.") || !Entity.class.isAssignableFrom(cls)) return;
        MAPPED.putIfAbsent(cls, new String[] {name, mod.record().modernId});
    }

    /** Registers the types of {@link #mapped} classes nothing else registered; runs at the end of loading, registries still open. */
    public static void registerMapped() {
        Map<Class<?>, String[]> pending;
        synchronized (MAPPED) {
            pending = new java.util.LinkedHashMap<>(MAPPED);
            MAPPED.clear();
        }
        for (var e : pending.entrySet()) {
            Class<?> cls = e.getKey();
            if (info(cls) != null || java.lang.reflect.Modifier.isAbstract(cls.getModifiers())) continue;
            if (register(cls, e.getValue()[0], e.getValue()[1], 80, 3, true) != null) {
                legacyconnector.v1_7_10.net.minecraft.entity.EntityList.mcc$registered(cls);
            }
        }
    }

    private static final Map<Class<?>, int[]> TRACKING_OVERRIDES = new ConcurrentHashMap<>();

    /** The override of the class itself, else of the first registered class it is an instance of ({@code handleEntityTrackers} used {@code isInstance}). */
    private static int[] trackingFor(Class<?> cls) {
        int[] own = TRACKING_OVERRIDES.get(cls);
        if (own != null) return own;
        for (Map.Entry<Class<?>, int[]> e : TRACKING_OVERRIDES.entrySet()) {
            if (e.getKey().isAssignableFrom(cls)) return e.getValue();
        }
        return null;
    }

    /**
     * ModLoaderMP's {@code registerEntityTracker(class, updateRange, updateInterval)}: the tracker settings of an entity class and its subclasses (velocity
     * updates on), which may arrive before or after the classes are registered. A type that exists already has its tracking fields rewritten (they are
     * fixed at construction); a subclass with a setting of its own keeps it.
     */
    public static synchronized void setTracking(Class<?> cls, int trackingRange, int updateFrequency) {
        TRACKING_OVERRIDES.put(cls, new int[] {trackingRange, updateFrequency});
        for (Info info : BY_CLASS.values()) {
            Class<?> c = info.legacyClass();
            if (!cls.isAssignableFrom(c) || (c != cls && TRACKING_OVERRIDES.containsKey(c))) continue;
            try {
                patchInt(info.type(), "clientTrackingRange", Math.max(4, (trackingRange + 15) / 16));
                patchInt(info.type(), "updateInterval", Math.max(1, updateFrequency));
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOG.warn("Could not change the tracker settings of {} after its registration: {}", c.getName(), e.toString());
            }
        }
    }

    private static void patchInt(EntityType<?> type, String field, int value) throws ReflectiveOperationException {
        java.lang.reflect.Field f = EntityType.class.getDeclaredField(field);
        f.setAccessible(true);
        f.setInt(type, value);
    }

    /** Untracked types for legacy entity classes no mod registered (not saved with the world). */
    public static synchronized void registerFallbacks() {
        if (!FALLBACK.isEmpty()) return;
        for (Kind kind : Kind.values()) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("legacyconnector", "legacy_" + kind.name().toLowerCase(java.util.Locale.ROOT));
            EntityType<?> type = builder(kind, kind == Kind.MONSTER ? MobCategory.MONSTER : MobCategory.MISC)
                    .noSave().clientTrackingRange(8).updateInterval(kind == Kind.ENTITY ? 10 : 3).build(id.toString());
            FALLBACK.put(kind, type);
            LegacyRegistrar.register(BuiltInRegistries.ENTITY_TYPE, id, type);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static EntityType.Builder<?> builder(Kind kind, MobCategory category) {
        return switch (kind) {
            case ENTITY -> EntityType.Builder.<LegacyEntityHost>of((t, l) -> new LegacyEntityHost((EntityType) t, l, null), category).sized(0.5F, 0.5F);
            case MOB -> EntityType.Builder.<LegacyMobHost>of((t, l) -> new LegacyMobHost((EntityType) t, l, null), category).sized(0.6F, 1.8F);
            case MONSTER -> EntityType.Builder.<LegacyMonsterHost>of((t, l) -> new LegacyMonsterHost((EntityType) t, l, null), category).sized(0.6F, 1.8F);
        };
    }

    public static Kind kindOf(Class<?> cls) {
        if (!EntityLivingBase.class.isAssignableFrom(cls)) return Kind.ENTITY;
        return IMob.class.isAssignableFrom(cls) ? Kind.MONSTER : Kind.MOB;
    }

    /** Spawn category from the legacy hierarchy (by name: most of these legacy classes are synthesized). */
    static MobCategory categoryOf(Class<?> cls) {
        if (IMob.class.isAssignableFrom(cls)) return MobCategory.MONSTER;
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            switch (c.getSimpleName()) {
                case "EntityWaterMob", "EntitySquid" -> {
                    return MobCategory.WATER_CREATURE;
                }
                case "EntityAmbientCreature", "EntityBat" -> {
                    return MobCategory.AMBIENT;
                }
                case "EntityAnimal", "EntityAgeable", "EntityTameable" -> {
                    return MobCategory.CREATURE;
                }
                default -> {
                }
            }
        }
        return MobCategory.MISC;
    }

    /** Display name of a legacy entity type: the mod's own translation of its legacy name. */
    public static net.minecraft.network.chat.Component displayName(EntityType<?> type) {
        Info i = BY_TYPE.get(type);
        if (i == null) return null;
        String translated = legacyconnector.v1_7_10.net.minecraft.util.StatCollector.translateToLocal(i.translationKey());
        return net.minecraft.network.chat.Component.literal(translated.equals(i.translationKey()) ? i.fallbackName() : translated);
    }

    public static Info info(EntityType<?> type) {
        return BY_TYPE.get(type);
    }

    public static Info info(Class<?> cls) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            Info i = BY_CLASS.get(c);
            if (i != null) return c == cls ? i : null;
        }
        return null;
    }

    public static Collection<Info> all() {
        return List.copyOf(BY_CLASS.values());
    }

    public static Collection<EntityType<?>> allTypes() {
        java.util.List<EntityType<?>> out = new java.util.ArrayList<>(FALLBACK.values());
        for (Info i : BY_CLASS.values()) out.add(i.type());
        return out;
    }

    // ------------------------------------------------------------------ construction and binding

    /** Called by the legacy Entity constructor: the host being constructed for it, if any (read once). */
    public static LegacyHost takeBinding() {
        LegacyHost h = BINDING.get();
        if (h != null) BINDING.remove();
        return h;
    }

    /** Constructs the legacy object for a host through its {@code (World)} constructor. */
    static Entity construct(Class<?> cls, LegacyHost host, Level level) {
        LegacyHost previous = BINDING.get();
        BINDING.set(host);
        try {
            Constructor<?> c = cls.getDeclaredConstructor(World.class);
            c.setAccessible(true);
            return (Entity) c.newInstance(World.mcc$wrap(level));
        } catch (InvocationTargetException e) {
            failed(cls, "construction", e.getCause());
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed(cls, "construction", e);
            return null;
        } finally {
            if (previous != null) BINDING.set(previous);
            else BINDING.remove();
        }
    }

    /** A host for a legacy object a mod constructed itself; null when the world is not a real level. */
    public static LegacyHost adopt(Entity legacy, World world) {
        Level level = world == null ? null : world.mcc$levelObject();
        if (level == null || isParticle(legacy.getClass())) return null;
        Info info = info(legacy.getClass());
        Kind kind = info != null ? info.kind() : kindOf(legacy.getClass());
        EntityType<?> type = info != null ? info.type() : FALLBACK.get(kind);
        if (type == null) return null;
        return create(type, kind, level, legacy);
    }

    /** Legacy particles (EntityFX) are client-side effects, never world entities (checked by name: client class). */
    private static boolean isParticle(Class<?> cls) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            if (c.getName().equals("legacyconnector.v1_7_10.net.minecraft.client.particle.EntityFX")) return true;
        }
        return false;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static LegacyHost create(EntityType<?> type, Kind kind, Level level, Entity legacy) {
        return switch (kind) {
            case ENTITY -> new LegacyEntityHost((EntityType) type, level, legacy);
            case MOB -> new LegacyMobHost((EntityType) type, level, legacy);
            case MONSTER -> new LegacyMonsterHost((EntityType) type, level, legacy);
        };
    }

    /** Legacy class for a host's type (null for the fallback types: the class comes with the spawn data). */
    static Class<?> classFor(EntityType<?> type) {
        Info i = BY_TYPE.get(type);
        return i == null ? null : i.legacyClass();
    }

    /**
     * The class a client builds for an unregistered legacy entity (a fallback type): the class itself, else its closest concrete
     * superclass with a {@code (World)} constructor, as 1.7.10 and older sent such a subclass of a vanilla entity as that vanilla
     * entity (an unregistered mod fireball arrived as a vanilla fireball and was drawn as one). Null when there is none (a mod's own
     * hook entity extending {@code Entity} directly, which was never sent).
     */
    static Class<?> clientClass(Class<?> cls) {
        return CLIENT_CLASS.get(cls).orElse(null);
    }

    private static final ClassValue<java.util.Optional<Class<?>>> CLIENT_CLASS = new ClassValue<>() {
        @Override
        protected java.util.Optional<Class<?>> computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class && Entity.class.isAssignableFrom(c); c = c.getSuperclass()) {
                if (java.lang.reflect.Modifier.isAbstract(c.getModifiers())) continue;
                try {
                    c.getDeclaredConstructor(World.class);
                    return java.util.Optional.of(c);
                } catch (NoSuchMethodException | LinkageError e) {
                    // keep looking up the hierarchy
                }
            }
            return java.util.Optional.empty();
        }
    };

    /**
     * Whether 1.7.10 and older sent an entity of this unregistered class to clients at all: only registered mod entities (and their subclasses), the
     * vanilla entities and their subclasses, and animals had a tracker entry. A mod's own direct {@code Entity} subclass that nothing registered stayed on
     * the side that spawned it, and such mods spawn one on each side (BuildCraft's quarry arm and its parts): a copy sent by the server joined the
     * client's own entities with default fields, took the client arm's place and never moved.
     */
    static boolean sentToClients(Class<?> cls) {
        if (trackingFor(cls) != null || legacyconnector.v1_7_10.net.minecraft.entity.passive.IAnimals.class.isAssignableFrom(cls)) return true;
        for (Class<?> c = cls; c != null && c != Entity.class; c = c.getSuperclass()) {
            if (BY_CLASS.containsKey(c) || c.getName().startsWith("legacyconnector.")
                    || legacyconnector.v1_7_10.net.minecraft.entity.EntityList.classToStringMapping.containsKey(c)) return true;
        }
        return false;
    }

    static boolean isFallback(EntityType<?> type) {
        return FALLBACK.containsValue(type);
    }

    static Class<?> loadLegacyClass(String name) {
        try {
            Class<?> c = Class.forName(name, false, Entity.class.getClassLoader());
            return Entity.class.isAssignableFrom(c) ? c : null;
        } catch (ClassNotFoundException | LinkageError e) {
            try {
                Class<?> c = Class.forName(name, false, Thread.currentThread().getContextClassLoader());
                return Entity.class.isAssignableFrom(c) ? c : null;
            } catch (ClassNotFoundException | LinkageError e2) {
                return null;
            }
        }
    }

    // ------------------------------------------------------------------ overrides

    private static final Map<Class<?>, Map<String, Boolean>> OVERRIDES = new ConcurrentHashMap<>();

    /**
     * Whether a mod class (not the shim's own legacy classes) declares the no-argument method {@code name} somewhere between
     * itself and the shim: hosts only hand a hook to the legacy object when a mod changed it, and keep the vanilla behaviour
     * otherwise.
     */
    public static boolean overrides(Class<?> cls, String name, Class<?>... params) {
        // perf.hookOverrideCache: asked every tick for some hooks; answered without building a key or a lambda
        if (org.kylepitcock.legacyconnector.core.perf.Perf.HOOK_OVERRIDE_CACHE) return OVERRIDE_CACHE.get(cls, name, params, LEGACY_SCAN);
        String key = params.length == 0 ? name : name + java.util.Arrays.toString(params);
        return OVERRIDES.computeIfAbsent(cls, c -> new ConcurrentHashMap<>()).computeIfAbsent(key, k -> scanOverrides(cls, name, params));
    }

    private static final org.kylepitcock.legacyconnector.core.perf.OverrideCache OVERRIDE_CACHE = new org.kylepitcock.legacyconnector.core.perf.OverrideCache();
    private static final org.kylepitcock.legacyconnector.core.perf.OverrideCache.Scan LEGACY_SCAN = LegacyHosts::scanOverrides;

    private static boolean scanOverrides(Class<?> cls, String name, Class<?>[] params) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            String cn = c.getName();
            if (cn.startsWith("legacyconnector.") || cn.startsWith("legacyconnector_synth.") || cn.startsWith("org.kylepitcock.")) return false;
            try {
                c.getDeclaredMethod(name, params);
                return true;
            } catch (NoSuchMethodException | LinkageError e) {
                // look further up
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ failures

    /** Construction failures (no legacy object can be made for this class). */
    public static boolean failed(Class<?> cls, String what, Throwable t) {
        if (FAILED.add(cls)) {
            LOG.error("Legacy entity {} failed during {}", cls.getName(), what, t);
            return true;
        }
        return false;
    }

    public static boolean hasFailed(Class<?> cls) {
        return FAILED.contains(cls);
    }

    private static final Set<String> LOGGED_TICK_FAILURES = ConcurrentHashMap.newKeySet();
    /** Whether entities of this class threw while ticking on the server (diagnostics). */
    public static boolean hadServerTickFailure(Class<?> cls) {
        String prefix = cls.getName() + "@server:";
        for (String k : LOGGED_TICK_FAILURES) if (k.startsWith(prefix)) return true;
        return false;
    }

    /** Consecutive failing server ticks after which an entity is removed (it would otherwise be stuck broken). */
    static final int MAX_FAILED_TICKS = 200;

    /**
     * A legacy entity threw while ticking. Logged once per class, side and exception type; never removes anything on
     * the client (where failures are usually particles or client-only effects), and on the server only removes an
     * entity that keeps failing.
     *
     * @return true when the entity should be removed
     */
    static boolean tickFailed(net.minecraft.world.entity.Entity host, Class<?> cls, Throwable t, int consecutive) {
        boolean client = host.level().isClientSide();
        if (LOGGED_TICK_FAILURES.add(cls.getName() + (client ? "@client:" : "@server:") + t.getClass().getName())) {
            LOG.error("Legacy entity {} failed while ticking on the {} (logged once)", cls.getName(), client ? "client" : "server", t);
        }
        if (!client && consecutive >= MAX_FAILED_TICKS) {
            LOG.warn("Removing {} at {}: it failed {} ticks in a row", cls.getName(), host.blockPosition().toShortString(), consecutive);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ spawn placements

    /**
     * Spawn placement of legacy mobs: what 1.7.10's natural spawner asked of the position (a block creatures can spawn on, and no
     * monsters in peaceful). Light and every other rule belong to the mob's own {@code getCanSpawnHere} (run from
     * {@code checkSpawnRules}): vanilla's darkness rule on top of it kept every monster that overrides that method from ever spawning in
     * light (mods' NPCs, glowing creatures, whole lit dimensions). Without a placement NeoForge lets them spawn inside blocks and in the air.
     */
    public static void onSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        for (EntityType<?> type : allTypes()) {
            Info i = BY_TYPE.get(type);
            if (i == null || i.kind() == Kind.ENTITY) continue;
            boolean monster = i.kind() == Kind.MONSTER;
            @SuppressWarnings({"unchecked", "rawtypes"})
            EntityType<? extends net.minecraft.world.entity.Mob> mobType = (EntityType) type;
            event.register(mobType, net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (t, level, reason, pos, random) -> (!monster || level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL)
                            && net.minecraft.world.entity.Mob.checkMobSpawnRules(t, level, reason, pos, random),
                    net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        }
    }

    // ------------------------------------------------------------------ attributes

    public static void onAttributeCreation(EntityAttributeCreationEvent event) {
        AttributeSupplier supplier = Monster.createMonsterAttributes()
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE)
                .add(Attributes.JUMP_STRENGTH)
                .add(Attributes.FLYING_SPEED, 0.4)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                .build();
        for (EntityType<?> type : allTypes()) {
            Info i = BY_TYPE.get(type);
            Kind kind = i != null ? i.kind() : FALLBACK.entrySet().stream().filter(e -> e.getValue() == type).map(Map.Entry::getKey).findFirst().orElse(Kind.ENTITY);
            if (kind == Kind.ENTITY) continue;
            @SuppressWarnings("unchecked")
            EntityType<? extends net.minecraft.world.entity.LivingEntity> living = (EntityType<? extends net.minecraft.world.entity.LivingEntity>) type;
            event.put(living, supplier);
        }
    }
}
