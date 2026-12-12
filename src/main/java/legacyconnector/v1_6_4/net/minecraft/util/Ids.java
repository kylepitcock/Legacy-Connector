package legacyconnector.v1_6_4.net.minecraft.util;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;

/**
 * The runtime id tables of 1.6.4 mods: one {@link IdRegistry} (filled with the vanilla ids on first use, then with what mods
 * construct) plus the typed arrays {@code Block.blocksList} / {@code Item.itemsList} the legacy code indexes. Mods write their
 * ids as constructor arguments; the facades of Block, Item, ItemStack and World (packages below
 * {@code legacyconnector.v1_6_4}) call in here.
 * <p>The arrays are mirrors kept in step with the registry at every claim. A mod that nulls an entry ({@code blocksList[id] = null}
 * to replace a vanilla block) frees the id for its own claim. Air is id 0 in the registry but {@code blocksList[0]} stays null, as in 1.6.4.
 * Objects that nobody claimed (blocks of 1.7.10 mods, modern blocks) get an id the first time one is asked for.
 */
public final class Ids {
    /**
     * One id space per legacy Minecraft version: 1.4.7, 1.5.2 and 1.6.4 mods each saw their own game, so a 1.4.7 mod's
     * {@code Item.itemsList} checks and configured ids must not meet another version's items (RedPower 1.4.7 next to Crafting Dead
     * 1.6.4 found its ids taken). The space used is the one of the mod whose lifecycle phase is running; outside a phase the caller
     * is found by class loader (only walked when more than one space exists). Modern ids stay unique: they come from the registries.
     */
    private static final class Space {
        IdRegistry registry;
        Block[] blocks;
        Item[] items;
        /** Block ids whose ItemBlock was not there yet when the block was claimed. */
        final List<Integer> pendingItemBlocks = new ArrayList<>();
    }

    private static final java.util.Map<String, Space> SPACES = new java.util.LinkedHashMap<>();
    private static final java.util.Map<Object, String> LOADER_VERSION = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile String phaseVersion;
    private static Space current;
    private static String currentVersion;

    private static IdRegistry registry;
    private static Block[] blocks;
    private static Item[] items;
    private static List<Integer> pendingItemBlocks = new ArrayList<>();

    /** A mod's lifecycle phase starts: its version's id space is the one in use. Returns the token for {@link #leave}. */
    public static String enter(String version, ClassLoader modLoader) {
        return enter(version, modLoader, null);
    }

    /** Like {@link #enter(String, ClassLoader)}; the mod's main class tells its module apart when several mods share one class loader. */
    public static String enter(String version, ClassLoader modLoader, Class<?> mainClass) {
        if (mainClass != null && mainClass.getModule().isNamed()) LOADER_VERSION.putIfAbsent(mainClass.getModule(), version);
        else if (modLoader != null) LOADER_VERSION.putIfAbsent(modLoader, version);
        String previous = phaseVersion;
        phaseVersion = version;
        return previous;
    }

    public static void leave(String previous) {
        phaseVersion = previous;
    }

    /** The legacy version ("1.6.4", "1.5.2", "1.4.7") of the mod whose code is on the stack, or null when none is registered. */
    public static String modVersionOnStack() {
        if (LOADER_VERSION.isEmpty()) return null;
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames
                .map(f -> versionOfClass(f.getDeclaringClass())).filter(java.util.Objects::nonNull).findFirst().orElse(null));
    }

    /** Whether a class belongs to a mod with a numeric id space (1.6.4 and older; 1.7.10 mods have none). */
    public static boolean idEraClass(Class<?> cls) {
        return cls.getClassLoader() != null && LOADER_VERSION.containsKey(spaceKey(cls));
    }

    /** The version of the mod a class belongs to, null for any other class (JDK frames have no class loader: the map takes no null key). */
    private static String versionOfClass(Class<?> cls) {
        Object key = spaceKey(cls);
        return key == null ? null : LOADER_VERSION.get(key);
    }

    /** The key a mod's classes are found by: their named module (one per translated jar), else the class loader. */
    private static Object spaceKey(Class<?> cls) {
        Module m = cls.getModule();
        if (m.isNamed() && LOADER_VERSION.containsKey(m)) return m;
        return cls.getClassLoader();
    }

    private static String versionOfCaller() {
        String v = phaseVersion;
        if (v != null) return v;
        if (SPACES.size() <= 1) return SPACES.isEmpty() ? "1.6.4" : SPACES.keySet().iterator().next();
        String found = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames
                .map(f -> versionOfClass(f.getDeclaringClass())).filter(java.util.Objects::nonNull).findFirst().orElse(null));
        return found != null ? found : SPACES.keySet().iterator().next();
    }

    /** Runs {@code action} once in every id space (global passes such as registering what mods constructed but never registered). */
    public static synchronized void inEachSpace(Runnable action) {
        for (String v : new ArrayList<>(SPACES.keySet())) {
            String previous = enter(v, null);
            try {
                action.run();
            } finally {
                leave(previous);
            }
        }
    }

    private Ids() {}

    private static synchronized IdRegistry reg() {
        String version = versionOfCaller();
        if (current != null && version.equals(currentVersion)) return registry;
        Space space = SPACES.computeIfAbsent(version, v -> new Space());
        if (space.registry == null) {
            IdRegistry r = IdRegistry.vanilla(new ShimResolver());
            Block[] b = new Block[IdRegistry.Kind.BLOCK.size];
            Item[] it = new Item[IdRegistry.Kind.ITEM.size];
            for (int id = 1; id < b.length; id++) b[id] = (Block) r.block(id);
            for (int id = 0; id < it.length; id++) it[id] = (Item) r.item(id);
            space.blocks = b;
            space.items = it;
            space.registry = r;
            // chunk generators that work on block ids (MapGenBase.recursiveGenerate with a byte[]) read the same tables
            legacyconnector.v1_7_10.net.minecraft.world.gen.MapGenBase.mcc$blockById = Ids::block;
            legacyconnector.v1_7_10.net.minecraft.world.gen.MapGenBase.mcc$idOfBlock = Ids::claimedBlockId;
        }
        current = space;
        currentVersion = version;
        registry = space.registry;
        blocks = space.blocks;
        items = space.items;
        pendingItemBlocks = space.pendingItemBlocks;
        return registry;
    }

    /** Test hook: replaces the tables (a registry without the game). */
    static synchronized void useForTest(IdRegistry r, Block[] b, Item[] i) {
        Space sp = new Space();
        sp.registry = r;
        sp.blocks = b;
        sp.items = i;
        SPACES.clear();
        SPACES.put("1.6.4", sp);
        phaseVersion = null;
        current = sp;
        currentVersion = "1.6.4";
        registry = r;
        blocks = b;
        items = i;
        pendingItemBlocks = sp.pendingItemBlocks;
    }

    // ------------------------------------------------------------------ blocks

    /** {@code Block.blocksList}, the live mirror. */
    public static synchronized Block[] blocksList() {
        reg();
        return blocks;
    }

    /** {@code Block.blocksList[id]}: null for air, an unused id or an id out of range. */
    public static synchronized Block block(int id) {
        reg();
        return id > 0 && id < blocks.length ? blocks[id] : null;
    }

    /**
     * The block a pre-1.7 mod means by an id it passes to a shim method: ids of this space (what {@code world.getBlockId} answers), not the host's
     * registry numbers of {@code Block.getBlockById}. Air for 0 and unused ids.
     */
    public static Block blockOrAir(int id) {
        Block b = block(id);
        return b != null ? b : legacyconnector.v1_7_10.net.minecraft.init.Blocks.air;
    }

    /**
     * {@code Block.blocksList[id]} looked up later, in the id space of the caller now. 1.6.4 world generators took block ids
     * ({@code new WorldGenFlowers(id)}) and read {@code blocksList[id]} only when generating: a mod may build its biome decorator
     * before it constructs the block. Never switches the global space (generation runs on worker threads).
     */
    public static java.util.function.Supplier<Block> lazyBlock(int id) {
        String version = versionOfCaller();
        return () -> {
            synchronized (Ids.class) {
                Space s = SPACES.get(version);
                if (s == null || s.blocks == null) return block(id);
                return id > 0 && id < s.blocks.length ? s.blocks[id] : null;
            }
        };
    }

    /** Id of a block (0 for null and air); a block nobody claimed gets the next free one. */
    public static synchronized int blockId(Block block) {
        if (block == null) return 0;
        IdRegistry r = reg();
        int id = r.blockId(block);
        if (id >= 0) return id;
        return claimBlockInternal(block, -1);
    }

    /** Id of a block that has one already, else -1 (never claims: for lookups on hot paths over every block). */
    public static synchronized int claimedBlockId(Block block) {
        if (block == null) return 0;
        return reg().blockId(block);
    }

    /**
     * Id of an item in the id space of the caller when it has one already (an ItemBlock has its block's), else -1; never claims.
     * What legacy NBT writes for an id-era mod ({@code new ItemStack(id, count, damage)} reads it back in the same space).
     */
    public static synchronized int claimedItemId(Item item) {
        if (item == null) return 0;
        IdRegistry r = reg();
        int id = r.itemId(item);
        if (id >= 0) return id;
        if (item instanceof ItemBlock ib && ib.mcc$block() != null) {
            int blockId = r.blockId(ib.mcc$block());
            if (blockId > 0 && blockId < items.length && items[blockId] == item) return blockId;
        }
        return -1;
    }

    /** The claim a Block constructor makes: {@code super(id, material)}. */
    public static synchronized void claimBlock(Block block, int requestedId) {
        reg();
        if (r().blockId(block) >= 0) return;
        noteConstructor(block);
        claimBlockInternal(block, requestedId);
    }

    /** The mod whose loading phase constructed each block/item of a shim class itself ({@code new Item(id)}, {@code new ItemFood(...)}). */
    private static final java.util.Map<Object, org.kylepitcock.legacyconnector.core.LegacyModRecord> SHIM_CLASS_OWNERS = new java.util.IdentityHashMap<>();

    /**
     * A mod may build its content from the shim's own classes ({@code new Item(id).setItemName("paste")}: ExtrabiomesXL's cactus paste): the class
     * names no mod package, so the mod is the one whose phase is running.
     */
    private static void noteConstructor(Object obj) {
        if (!obj.getClass().getName().startsWith("legacyconnector.")) return;
        var active = org.kylepitcock.legacyconnector.v1_7_10.LegacyModContainer1710.active();
        if (active != null && active.record() != null) SHIM_CLASS_OWNERS.put(obj, active.record());
    }

    /** The mod that constructed a block/item of a shim class (see {@link #noteConstructor}); null for any other object or vanilla content. */
    public static synchronized org.kylepitcock.legacyconnector.core.LegacyModRecord constructedBy(Object obj) {
        return SHIM_CLASS_OWNERS.get(obj);
    }

    private static IdRegistry r() {
        return registry;
    }

    private static int claimBlockInternal(Block block, int requested) {
        // a mod that cleared the entry (to replace a vanilla block) frees its id
        if (requested > 0 && requested < blocks.length && blocks[requested] == null && registry.release(IdRegistry.Kind.BLOCK, requested)) {
            items[requested] = null; // its ItemBlock leaves with it
        }
        String owner = ownerLabel(block);
        String holder = requested > 0 ? registry.holderOf(IdRegistry.Kind.BLOCK, requested) : null;
        int id = registry.claimBlock(block, requested, owner);
        if (holder != null && id >= 0 && id != requested) noteConflict("block", requested, id, block, owner, holder);
        if (id >= 0) {
            blocks[id] = block;
            pendingItemBlocks.add(id);
        }
        return id;
    }

    // ------------------------------------------------------------------ items

    /** {@code Item.itemsList}, the live mirror (ItemBlocks of blocks registered since the last call are filled in). */
    public static synchronized Item[] itemsList() {
        reg();
        resolvePendingItemBlocks();
        return items;
    }

    public static Item item(int id) {
        Item own = ownItem(id);
        if (own != null || id < 4096) return own;
        // Saved stacks of two formats reach a numeric reader (Railcraft's new ItemStack(id, ...)): the id of this id space (found above) and
        // the host's bridge id that 0.5.2 and earlier wrote (mod items 4096 and up, modern-only items 20000 and up); an id nobody
        // claimed here is read as the bridge id, outside the lock (ItemBridge has its own)
        try {
            return ItemBridge.byId(id);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static synchronized Item ownItem(int id) {
        reg();
        if (id < 0 || id >= items.length) return null;
        if (items[id] == null && id < blocks.length && id > 0) resolvePendingItemBlocks();
        return items[id];
    }

    /** Id of an item (0 for null); an ItemBlock has its block's id, any other unclaimed item gets a free one. */
    public static synchronized int itemId(Item item) {
        if (item == null) return 0;
        IdRegistry r = reg();
        int id = r.itemId(item);
        if (id >= 0) return id;
        if (item instanceof ItemBlock ib && ib.mcc$block() != null) {
            int blockId = blockId(ib.mcc$block());
            if (blockId > 0 && r.claimBlockItem(blockId, item)) {
                items[blockId] = item;
                return blockId;
            }
        }
        return claimItemInternal(item, -1);
    }

    /** The claim an Item constructor makes: {@code super(id)} puts the item at {@code 256 + id} (an ItemBlock at its block's id). */
    public static synchronized void claimItem(Item item, int constructorId) {
        IdRegistry r = reg();
        if (r.itemId(item) >= 0) return;
        noteConstructor(item);
        int requested = constructorId + 256;
        if (requested < blocks.length && r.isTaken(IdRegistry.Kind.BLOCK, requested) && item instanceof ItemBlock) {
            if (r.claimBlockItem(requested, item)) {
                items[requested] = item;
                return;
            }
        }
        claimItemInternal(item, requested);
    }

    private static int claimItemInternal(Item item, int requested) {
        if (requested > 0 && requested < items.length && items[requested] == null) {
            // a mod that cleared a vanilla item's entry and takes its id replaces that item (recipes follow, see VanillaReplacements)
            Object vanilla = requested >= 256 && "minecraft".equals(registry.ownerOf(IdRegistry.Kind.ITEM, requested)) ? registry.get(IdRegistry.Kind.ITEM, requested) : null;
            if (registry.release(IdRegistry.Kind.ITEM, requested) && vanilla instanceof Item replaced) {
                org.kylepitcock.legacyconnector.v1_6_4.bridge.VanillaReplacements.note(replaced, item);
            }
        }
        String owner = ownerLabel(item);
        String holder = requested > 0 ? registry.holderOf(IdRegistry.Kind.ITEM, requested) : null;
        int id = registry.claimItem(item, requested, owner);
        if (holder != null && id >= 0 && id != requested) noteConflict("item", requested, id, item, owner, holder);
        if (id >= 0) items[id] = item;
        return id;
    }

    /** ItemBlocks of blocks claimed since the last call: the bridge creates them when the block is registered, after the claim. */
    private static void resolvePendingItemBlocks() {
        if (pendingItemBlocks.isEmpty()) return;
        List<Integer> still = new ArrayList<>();
        for (int blockId : pendingItemBlocks) {
            if (items[blockId] != null && registry.get(IdRegistry.Kind.ITEM, blockId) != null) continue;
            Block b = blocks[blockId];
            Item ib = null;
            try {
                ib = b == null ? null : ItemBridge.fromBlock(b);
            } catch (RuntimeException ignored) {
                // not registered yet
            }
            if (ib != null && registry.claimBlockItem(blockId, ib)) items[blockId] = ib;
            else if (ib == null) still.add(blockId);
        }
        pendingItemBlocks.clear();
        pendingItemBlocks.addAll(still);
    }

    private static String ownerLabel() {
        return "a 1.6.4 mod";
    }

    /** The mod that built {@code obj} ("mod xycraft"), for the id conflict messages. */
    private static String ownerLabel(Object obj) {
        try {
            String mod = obj == null ? null : org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.modIdOf(obj.getClass());
            return mod != null ? "mod " + mod : ownerLabel();
        } catch (RuntimeException | LinkageError e) {
            return ownerLabel();
        }
    }

    /**
     * A numeric id that two legacy mods asked for (default ids of old mods collide; players fixed them in the configs). Forge threw
     * "Slot N is already occupied"; the layer moves the later one to a free id and says so in the log and the degraded report, naming both
     * mods. A mod that reads its own id again (a config key it wrote, a hard-coded {@code blocksList[220]}) may still fail: raise the id in that
     * mod's config file.
     */
    private static void noteConflict(String kind, int requested, int movedTo, Object obj, String owner, String holder) {
        String message = "numeric " + kind + " id " + requested + " is wanted by " + owner + " (" + obj + ") and already held by " + holder
                + ": moved to " + movedTo + ". Change the " + kind + " id in the config of one of the two mods (config/<mod>.cfg, the key named after the "
                + kind + ") if the mod fails to load or misbehaves";
        try {
            org.kylepitcock.legacyconnector.core.degraded.Degraded.note(org.kylepitcock.legacyconnector.core.degraded.Degraded.Category.ID_CONFLICT,
                    owner.startsWith("mod ") ? owner.substring(4) : owner, kind + " " + requested, message);
        } catch (RuntimeException | LinkageError e) {
            // no runtime collector (unit tests)
        }
    }

    // ------------------------------------------------------------------ config ids

    /** Whether a block id is unused (Forge's {@code Configuration.getBlock} avoids taken ids). A mod that nulled the entry counts as free. */
    public static synchronized boolean blockIdFree(int id) {
        IdRegistry r = reg();
        if (id <= 0 || id >= blocks.length) return false;
        return r.isFreeId(IdRegistry.Kind.BLOCK, id) || (blocks[id] == null && r.get(IdRegistry.Kind.BLOCK, id) != null && id != 0);
    }

    public static synchronized boolean itemIdFree(int id) {
        IdRegistry r = reg();
        if (id <= 0 || id >= items.length) return false;
        return r.isFreeId(IdRegistry.Kind.ITEM, id);
    }

    public static int blockTableSize() {
        return IdRegistry.Kind.BLOCK.size;
    }

    public static int itemTableSize() {
        return IdRegistry.Kind.ITEM.size;
    }

    // ------------------------------------------------------------------ misc

    /** A vanilla block by 1.7.10 registry name, for the statics the shim's {@code Blocks} lacks; null if unknown. */
    public static Object vanillaBlock(String name) {
        try {
            return org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.byName(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static Object vanillaItem(String name) {
        try {
            return ItemBridge.byName(name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The object when it is an instance of {@code type}, else null (a vanilla wrapper of another class than the 1.6.4 field type). */
    public static <T> T as(Class<T> type, Object value) {
        return type.isInstance(value) ? type.cast(value) : null;
    }
}
