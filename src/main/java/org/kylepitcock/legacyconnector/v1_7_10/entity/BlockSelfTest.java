package org.kylepitcock.legacyconnector.v1_7_10.entity;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockEntity;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development check ({@code -Dlegacyconnector.entitySelfTest=true}, with the entity test): places every legacy block, 1.7.10 and 1.12.2 (two
 * metadata values) in a grid high above spawn, lets the world tick, right-clicks each with a fake player, and
 * reports blocks whose placement, tile entity, ticking or activation threw. Everything is removed afterwards.
 */
public final class BlockSelfTest {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/BlockTest");
    private static final int[] METAS = {0, 1};
    private static final Map<String, String> PROBLEMS = new LinkedHashMap<>();
    private static final List<BlockPos> PLACED = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static int ticks = -1;
    private static int placed;
    private static final Map<String, Integer> tilesWritten = new java.util.TreeMap<>();
    private static final Map<String, String> tilesWriteThrew = new java.util.TreeMap<>();
    private static int skipped;
    private static boolean stopping;

    private BlockSelfTest() {}

    public static void register() {
        if (!Flags.ENTITY_SELF_TEST.on()) return;
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> start(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        // Other dev fixtures stop the server early (the fixture mod after its own test): report what there is.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppingEvent e) -> {
            if (ticks >= 0 && ticks < 60) {
                stopping = true;
                ticks = 59;
                tick(e.getServer());
            }
        });
    }

    private static void start(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (TileRoundTrip.mode().equals("check")) {
            // second run over the saved world: nothing is placed, tick 60 looks the first run's tile entities up
            ticks = 0;
            return;
        }
        BlockPos spawn = level.getSharedSpawnPos();
        int i = 0;
        // Inside the spawn chunks (already loaded): generating chunks one by one from here would take minutes.
        int baseX = spawn.getX() - 40, baseZ = spawn.getZ() - 40, y0 = level.getMaxBuildHeight() - 60;
        List<net.minecraft.world.level.block.Block> blocks = new ArrayList<>();
        for (Block legacy : BlockBridge.modBlocks()) if (legacy.mcc$modern != null) blocks.add(legacy.mcc$modern);
        for (var b : BuiltInRegistries.BLOCK) if (b instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block) blocks.add(b);
        for (var modernBlock : blocks) {
            var key = BuiltInRegistries.BLOCK.getKey(modernBlock);
            if (key == null) continue;
            for (int meta : METAS) {
                int layer = i / 1600, cell = i % 1600;
                int x = baseX + (cell % 40) * 2, z = baseZ + (cell / 40) * 2, y = y0 + layer * 3;
                i++;
                BlockPos pos = new BlockPos(x, y, z);
                String name = key + (meta == 0 ? "" : "#" + meta);
                try {
                    if (!level.hasChunk(x >> 4, z >> 4)) {
                        skipped++;
                        continue;
                    }
                    BlockState state = modernBlock.defaultBlockState();
                    if (modernBlock instanceof LegacyBlockAdapter) {
                        state = state.setValue(LegacyBlockAdapter.META, meta);
                    } else if (modernBlock instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block) {
                        state = state.setValue(org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block.META, meta);
                    }
                    level.setBlock(pos, state, 3);
                    if (!level.getBlockState(pos).is(modernBlock)) {
                        // dropped at once for lack of support (torches, ladders, plants: as in 1.7.10, they need a face to stand on): give it a floor and place again
                        level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                        level.setBlock(pos, state, 3);
                    }
                    PLACED.add(pos);
                    NAMES.add(name);
                    placed++;
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be instanceof LegacyBlockEntity l && l.legacy() == null && l.createFailed()) PROBLEMS.putIfAbsent(name, "tile entity creation threw");
                    if (modernBlock instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block m1122) {
                        // 1.12.2: World.setBlockState creates the tile entity at once, so a block that has one must host it right after the placement
                        boolean wants;
                        try {
                            wants = m1122.legacy().hasTileEntity(m1122.legacy().getStateFromMeta(meta));
                            // (Forge's default hasTileEntity already answers true for an ITileEntityProvider; a mod that overrides it per state decides)
                        } catch (RuntimeException | LinkageError e) {
                            wants = false;
                        }
                        // a block that drops itself at once (no support under it: a tap, a wall receptacle) is checked by the "gone" list, not here
                        if (wants && level.getBlockState(pos).is(modernBlock) && !(be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity)) PROBLEMS.putIfAbsent(name, "has a tile entity but no host block entity");
                        else if (be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity h && h.legacy() == null) PROBLEMS.putIfAbsent(name, "host without a legacy tile entity");
                    }
                } catch (RuntimeException | LinkageError ex) {
                    PROBLEMS.putIfAbsent(name, "placement threw " + describe(ex));
                }
            }
        }
        startFluids(level, baseX, baseZ + 84, y0 + 20);
        biomeArrayTest(level, spawn);
        ticks = 0;
        LOG.info("Placed {} legacy blocks for the self test ({} outside the loaded area)", placed, skipped);
    }

    /**
     * What Biome Wand does: write a legacy biome id into {@code chunk.getBiomeArray()} and set {@code isModified}
     * (mod bytecode reaches the accessor). The modern chunk must report the new biome afterwards.
     */
    private static void biomeArrayTest(ServerLevel level, BlockPos spawn) {
        try {
            var world = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level);
            var chunk = world.getChunkFromBlockCoords(spawn.getX(), spawn.getZ());
            int index = (spawn.getZ() & 15) << 4 | (spawn.getX() & 15);
            byte[] biomes = chunk.getBiomeArray();
            byte before = biomes[index];
            byte target = (byte) (before == 2 ? 6 : 2); // desert, or swampland when it already is desert
            biomes[index] = target;
            legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk.mcc$set$isModified(chunk, true);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, spawn.getX(), spawn.getZ());
            // the biome cell itself (getBiome would blur the position across neighbouring cells)
            var now = level.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(spawn.getX()), net.minecraft.core.QuartPos.fromBlock(y),
                    net.minecraft.core.QuartPos.fromBlock(spawn.getZ())).unwrapKey().map(k -> k.location().toString()).orElse("?");
            String expected = target == 2 ? "minecraft:desert" : "minecraft:swamp";
            if (now.equals(expected)) LOG.info("Biome array write-back: ok ({} -> {})", before, now);
            else LOG.warn("Biome array write-back FAILED: wrote legacy id {} (expected {}), world now has {} (chunk view {})", target, expected, now,
                    chunk.mcc$modern() == null ? "detached" : chunk.mcc$modern().getClass().getSimpleName());
        } catch (RuntimeException | LinkageError ex) {
            LOG.warn("Biome array write-back test threw {}", describe(ex));
        }
    }

    private static final List<Object[]> FLUIDS = new ArrayList<>();

    /**
     * A stone floor and ceiling with a full source of each flowing legacy fluid on the surface it settles on (the floor; the ceiling for
     * gases, which have negative density and rise): the fluid must spread by its own block ticks. The source is a full one (classic
     * fluids: metadata 0; finite fluids: all their quanta, a single quantum cannot spread by definition) and sits on the surface because a
     * mod's own {@code canDisplace} may stop it falling through air (Traincraft's fluids only displace liquids, as in Forge 1.7.10).
     */
    private static void startFluids(ServerLevel level, int baseX, int z, int y) {
        int k = 0;
        for (Block legacy : BlockBridge.modBlocks()) {
            if (!(legacy instanceof legacyconnector.v1_7_10.net.minecraftforge.fluids.BlockFluidBase fluid) || legacy.mcc$modern == null) continue;
            if (k >= 6) break;
            int x = baseX + 4 + k * 12;
            k++;
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            try {
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    level.setBlock(new BlockPos(x + dx, y - 1, z + dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(new BlockPos(x + dx, y + 6, z + dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                    for (int dy = 0; dy < 6; dy++) {
                        level.setBlock(new BlockPos(x + dx, y + dy, z + dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                boolean rises = fluid.getDensity() < 0;
                int surface = rises ? y + 5 : y;
                int meta = fluid instanceof legacyconnector.v1_7_10.net.minecraftforge.fluids.BlockFluidFinite ? Math.max(0, fluid.getQuantaPerBlock() - 1) : 0;
                BlockPos pos = new BlockPos(x, surface, z);
                level.setBlock(pos, BlockBridge.toModern(legacy, meta), 3);
                FLUIDS.add(new Object[] {BuiltInRegistries.BLOCK.getKey(legacy.mcc$modern).toString(), legacy.mcc$modern, x, y, z, surface, fluid.getQuantaPerBlock()});
            } catch (RuntimeException | LinkageError ex) {
                PROBLEMS.putIfAbsent("fluid " + legacy, "placement threw " + describe(ex));
            }
        }
    }

    private static void checkFluids(ServerLevel level) {
        for (Object[] f : FLUIDS) {
            Object modern = f[1];
            net.minecraft.world.level.block.Block block = (net.minecraft.world.level.block.Block) modern;
            int x = (Integer) f[2], y = (Integer) f[3], z = (Integer) f[4], surface = (Integer) f[5], quanta = (Integer) f[6];
            int count = 0, floor = 0, bestFloor = 0;
            // (no player is near, so the world's own scheduled ticks do not run: tick the fluid blocks directly)
            try {
                for (int round = 0; round < 40; round++) {
                    for (int dy = 5; dy >= 0; dy--) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                        BlockPos p = new BlockPos(x + dx, y + dy, z + dz);
                        BlockState st = level.getBlockState(p);
                        if (st.is(block)) st.tick(level, p, level.random);
                    }
                    // a fluid that removes itself at random (Witchery's disease) is judged by the most it covered at any time
                    int now = 0;
                    for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                        if (level.getBlockState(new BlockPos(x + dx, surface, z + dz)).is(block)) now++;
                    }
                    bestFloor = Math.max(bestFloor, now);
                }
            } catch (RuntimeException | LinkageError ex) {
                PROBLEMS.putIfAbsent("fluid " + f[0], "tick threw " + describe(ex));
            }
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                if (level.getBlockState(new BlockPos(x + dx, surface, z + dz)).is(block)) floor++;
                for (int dy = 0; dy < 6; dy++) if (level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)).is(block)) count++;
            }
            floor = Math.max(floor, bestFloor);
            if (quanta < 2) LOG.info("Fluid {} has {} quantum per block and cannot spread ({} blocks)", f[0], quanta, count);
            else if (floor < 4) PROBLEMS.putIfAbsent("fluid " + f[0], "did not flow: " + count + " blocks, " + floor + " on its surface after 60 ticks");
            else LOG.info("Fluid {} flowed over {} surface blocks ({} blocks)", f[0], floor, count);
        }
    }

    private static String describe(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        StringBuilder where = new StringBuilder();
        int frames = 0;
        for (StackTraceElement e : root.getStackTrace()) {
            String c = e.getClassName();
            if (c.startsWith("net.minecraft.") || c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("com.mojang.")
                    || c.startsWith("net.neoforged.") || c.startsWith("legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer")) continue;
            where.append(frames == 0 ? " at " : " < ").append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(e.getMethodName())
                    .append(':').append(e.getLineNumber());
            if (++frames == 3) break;
        }
        return root + where.toString();
    }

    private static volatile String activationName;
    private static volatile long activationStart;
    private static volatile boolean watchdogStarted;

    /**
     * A legacy block's activation that never returns (a village spawner whose generator loops until it has found enough grass, which the test world
     * lacks) would freeze the whole test silently: after 30 s the stuck server thread's stack is logged once, naming the block.
     */
    private static void activationWatchdog(String name) {
        activationName = name;
        activationStart = System.currentTimeMillis();
        if (watchdogStarted) return;
        watchdogStarted = true;
        Thread server = Thread.currentThread();
        Thread t = new Thread(() -> {
            String reported = null;
            while (true) {
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException e) {
                    return;
                }
                String n = activationName;
                if (n != null && !n.equals(reported) && System.currentTimeMillis() - activationStart > 30_000) {
                    reported = n;
                    StringBuilder sb = new StringBuilder();
                    int frames = 0;
                    for (StackTraceElement e : server.getStackTrace()) {
                        sb.append("\n    at ").append(e);
                        if (++frames == 14) break;
                    }
                    LOG.error("BLOCK SELF TEST: the activation of {} has not returned after 30 s (a legacy loop that needs terrain the test world lacks?){}", n, sb);
                }
            }
        }, "legacyconnector-selftest-watchdog");
        t.setDaemon(true);
        t.start();
    }

    private static void tick(MinecraftServer server) {
        if (ticks < 0 || ++ticks != 60) return;
        ServerLevel level = server.overworld();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("legacyconnector-block-test".getBytes()), "[LegacyConnectorTest]"));
        legacyconnector.v1_7_10.net.minecraft.world.World.MCC_TEST_PLAYERS.add(player);
        checkFluids(level);
        int survived = 0, activated = 0;
        Map<String, Integer> vanished = new java.util.TreeMap<>();
        java.util.List<String> goneNames = new java.util.ArrayList<>();
        for (int i = 0; i < PLACED.size(); i++) {
            BlockPos pos = PLACED.get(i);
            String name = NAMES.get(i);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                vanished.merge(name.contains(":") ? name.substring(0, name.indexOf(':')) : name, 1, Integer::sum);
                goneNames.add(name);
                continue;
            }
            survived++;
            // a tile entity must be able to write its NBT: a failing write saves nothing (the chunk keeps its last good data at best)
            if (level.getBlockEntity(pos) instanceof LegacyBlockEntity l && l.legacy() != null) {
                try {
                    l.legacy().writeToNBT(new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound());
                    tilesWritten.merge(l.legacy().getClass().getSimpleName(), 1, Integer::sum);
                    if (TileRoundTrip.mode().equals("place")) TileRoundTrip.fill(pos, name, l.legacy());
                } catch (RuntimeException | LinkageError ex) {
                    // not a problem of the layer by itself: a tile placed by setBlock lacks the state its item's placement sets (a null facing)
                    tilesWriteThrew.putIfAbsent(name, describe(ex));
                }
            }
            pickCheck(level, player, pos, state, name);
            if (name.startsWith("ic2") && name.toLowerCase().contains("cable")) {
                try { // TEMPBREAK
                    player.setPos(pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
                    player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                    var box = new net.minecraft.world.phys.AABB(pos).inflate(1.0);
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).forEach(net.minecraft.world.entity.Entity::discard);
                    boolean ok = player.gameMode.destroyBlock(pos);
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box);
                    var lb = BlockBridge.legacyBlock(state);
                    LOG.info("TEMPBREAK {}: destroyed {} now {} drops {} meta {} legacy {}", name, ok, level.getBlockState(pos), drops.stream().map(d -> d.getItem().toString()).toList(),
                            state.getValue(LegacyBlockAdapter.META), lb.getDrops(legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level), pos.getX(), pos.getY(), pos.getZ(), state.getValue(LegacyBlockAdapter.META), 0));
                    level.setBlock(pos, state, 3);
                } catch (RuntimeException | LinkageError ex) {
                    LOG.info("TEMPBREAK threw", ex);
                }
            }
            try {
                player.setPos(pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                activationWatchdog(name);
                state.useWithoutItem(level, player, hit);
                activated++;
                player.closeContainer();
            } catch (RuntimeException | LinkageError ex) {
                PROBLEMS.putIfAbsent(name, "activation threw " + describe(ex));
            } finally {
                activationName = null;
            }
        }
        // (not while the server shuts down: mods' services are already stopped, and the world is discarded anyway)
        if (TileRoundTrip.mode().equals("place")) TileRoundTrip.idTest();
        if (TileRoundTrip.mode().equals("place")) TileRoundTrip.write(server.getServerDirectory());
        if (TileRoundTrip.mode().equals("check")) TileRoundTrip.check(level, server.getServerDirectory());
        if (!stopping && !TileRoundTrip.mode().equals("place")) {
            for (BlockPos pos : PLACED) {
                try {
                    level.removeBlock(pos, false);
                } catch (RuntimeException | LinkageError e) {
                    PROBLEMS.putIfAbsent("removal at " + pos.toShortString(), "threw " + describe(e));
                }
            }
        }
        LOG.info("PICK SELF TEST: {} placed mod block(s) pick a vanilla item instead of their own: {}", PICK_FOREIGN.size(), PICK_FOREIGN);
        if (Flags.NEI_DUMP.on()) org.kylepitcock.legacyconnector.compat.nei.NeiBridge.dump();
        LOG.info("Tile entities that wrote their NBT: {}; whose write threw: {}", tilesWritten, tilesWriteThrew);
        LOG.info("Blocks gone after 60 ticks, per mod: {}", vanished);
        LOG.info("Blocks gone after 60 ticks: {}", goneNames);
        Map<String, String> itemProblems = itemTest(level, player);
        StringBuilder sb = new StringBuilder();
        PROBLEMS.forEach((k, v) -> sb.append("\n  ").append(k).append(": ").append(v));
        LOG.info("BLOCK SELF TEST: {} placed, {} still there after 60 ticks, {} activated, {} with problems{}", placed, survived,
                activated, PROBLEMS.size(), sb);
        StringBuilder ib = new StringBuilder();
        itemProblems.forEach((k, v) -> ib.append("\n  ").append(k).append(": ").append(v));
        LOG.info("ITEM SELF TEST: {} items with problems{}", itemProblems.size(), ib);
        for (var it : BuiltInRegistries.ITEM) { // TEMPBREAK shears
            var k = BuiltInRegistries.ITEM.getKey(it);
            if (!k.getNamespace().equals("projecte") || !k.getPath().contains("shear")) continue;
            try {
                BlockPos p = new BlockPos(level.getSharedSpawnPos().getX() - 45, level.getMaxBuildHeight() - 80, level.getSharedSpawnPos().getZ() - 45);
                level.setBlock(p, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
                player.setPos(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
                player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(it));
                var box = new net.minecraft.world.phys.AABB(p).inflate(2.0);
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).forEach(net.minecraft.world.entity.Entity::discard);
                var lw = legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(level);
                var lb = lw.getBlock(p.getX(), p.getY(), p.getZ());
                boolean ok = player.gameMode.destroyBlock(p);
                LOG.info("TEMPBREAK shears {}: legacy leaves {} shearable {} destroyed {} drops {}", k, lb.getClass().getName(), lb instanceof legacyconnector.v1_7_10.net.minecraftforge.common.IShearable, ok,
                        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).stream().map(d -> d.getItem().toString()).toList());
            } catch (RuntimeException | LinkageError ex) {
                LOG.info("TEMPBREAK shears threw", ex);
            }
        }
        for (var it : BuiltInRegistries.ITEM) { // TEMPBREAK
            var k = BuiltInRegistries.ITEM.getKey(it);
            if (k.getNamespace().equals("lightsabers") && k.getPath().contains("slab")) {
                var st = new net.minecraft.world.item.ItemStack(it);
                LOG.info("TEMPBREAK item {} desc {} name {}", k, st.getDescriptionId(), st.getHoverName().getString());
            }
        }
        LOG.info("TAB SELF TEST:{}",org.kylepitcock.legacyconnector.v1_7_10.bridge.CreativeTabBridge.mcc$selfTest());
    }

    /** Placed blocks whose middle-click stack is a vanilla item (a mod's leaves picking stone): name -> picked item. */
    private static final Map<String, String> PICK_FOREIGN = new java.util.TreeMap<>();

    /** Middle click on a mod block must give the mod's item (or nothing), never a vanilla block's: an id or item lookup that fell back. */
    private static void pickCheck(ServerLevel level, net.minecraft.world.entity.player.Player player, BlockPos pos, BlockState state, String name) {
        try {
            var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            net.minecraft.world.item.ItemStack pick = state.getCloneItemStack(hit, level, pos, player);
            if (pick == null || pick.isEmpty()) return;
            var key = BuiltInRegistries.ITEM.getKey(pick.getItem());
            if (key.getNamespace().equals("minecraft") && !name.startsWith("minecraft:")) PICK_FOREIGN.put(name, key.toString());
        } catch (RuntimeException | LinkageError ex) {
            PICK_FOREIGN.put(name, "threw " + describe(ex));
        }
    }

    /** Names, tooltips and right clicks (in the air and on the ground) of every legacy item. */
    private static Map<String, String> itemTest(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        Map<String, String> problems = new LinkedHashMap<>();
        BlockPos ground = level.getSharedSpawnPos().above(2);
        for (var item : org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge.modItems()) {
            for (var modern : item.mcc$variants.values()) itemTest(level, player, modern, ground, problems);
        }
        for (var modern : BuiltInRegistries.ITEM) {
            if (modern instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Item
                    || modern instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockItem) {
                itemTest(level, player, modern, ground, problems);
            }
        }
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        return problems;
    }

    private static void itemTest(ServerLevel level, net.minecraft.server.level.ServerPlayer player, net.minecraft.world.item.Item modern, BlockPos ground,
            Map<String, String> problems) {
        String name = String.valueOf(BuiltInRegistries.ITEM.getKey(modern));
        if (problems.containsKey(name)) return;
        var stack = new net.minecraft.world.item.ItemStack(modern);
        String stage = "name";
        try {
            modern.getName(stack);
            stage = "tooltip";
            // tooltips are client-only: on a dedicated server a legacy addInformation legitimately touches client classes
            if (!net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer())
                stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(level), player, net.minecraft.world.item.TooltipFlag.ADVANCED);
            stage = "use";
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
            modern.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            stage = "useOn";
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.copy());
            var hit = new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false);
            modern.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    player.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND), hit));
            player.closeContainer();
        } catch (RuntimeException | LinkageError ex) {
            problems.put(name, stage + " threw " + describe(ex));
        }
    }
}
