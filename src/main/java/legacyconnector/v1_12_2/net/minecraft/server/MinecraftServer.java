package legacyconnector.v1_12_2.net.minecraft.server;

import com.google.common.util.concurrent.ListenableFuture;
import legacyconnector.v1_12_2.net.minecraft.command.ServerCommandManager;
import legacyconnector.v1_12_2.net.minecraft.command.ICommandManager;

/**
 * The running server as 1.12 mods see it: one object for the game's life, answering from the modern server that is running
 * (worlds are reached through {@code DimensionManager}).
 */
public class MinecraftServer implements legacyconnector.v1_12_2.net.minecraft.command.ICommandSender,
        legacyconnector.v1_12_2.net.minecraft.util.IThreadListener {
    /** The view: a {@code DedicatedServer} on a dedicated server, an {@code IntegratedServer} on a client (mods cast to them). */
    private static final MinecraftServer INSTANCE = net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.DEDICATED_SERVER
            ? new legacyconnector.v1_12_2.net.minecraft.server.dedicated.DedicatedServer()
            : new legacyconnector.v1_12_2.net.minecraft.server.integrated.IntegratedServer();
    public final ICommandManager commandManager = new ServerCommandManager();
    private legacyconnector.v1_12_2.net.minecraft.server.management.PlayerList playerList =
            new legacyconnector.v1_12_2.net.minecraft.server.management.PlayerList(this);
    private final legacyconnector.v1_12_2.net.minecraft.server.management.PlayerProfileCache profileCache =
            new legacyconnector.v1_12_2.net.minecraft.server.management.PlayerProfileCache();
    /** The section profiler mods report to (it records nothing until enabled). */
    public final legacyconnector.v1_12_2.net.minecraft.profiler.Profiler profiler = new legacyconnector.v1_12_2.net.minecraft.profiler.Profiler();

    /** Phantom fields: accesses are redirected to the accessors below. */
    @Deprecated
    public long[] tickTimeArray;
    @Deprecated
    public java.io.File anvilFile;
    /** The server's player-name cache file (1.12: {@code usercache.json} in the server directory). */
    public static final java.io.File USER_CACHE_FILE = new java.io.File("usercache.json");
    @Deprecated
    public java.util.Hashtable<Integer, long[]> worldTickTimes;

    public MinecraftServer() {
    }

    /**
     * 1.12's constructor (world folder, proxy, data fixer, authentication services, profile cache): a mod's own server class extends this one;
     * the game runs the real server, so the arguments are not used.
     */
    public MinecraftServer(java.io.File anvilFileIn, java.net.Proxy proxyIn, legacyconnector.v1_12_2.net.minecraft.util.datafix.DataFixer dataFixerIn,
            com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService authServiceIn, com.mojang.authlib.minecraft.MinecraftSessionService sessionServiceIn,
            com.mojang.authlib.GameProfileRepository profileRepoIn, legacyconnector.v1_12_2.net.minecraft.server.management.PlayerProfileCache profileCacheIn) {
    }

    public static MinecraftServer mcc$instance() {
        return INSTANCE;
    }

    private static net.minecraft.server.MinecraftServer modern() {
        return net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
    }

    /** The last 100 tick lengths in nanoseconds. */
    public static long[] mcc$get$tickTimeArray(MinecraftServer s) {
        var m = modern();
        return m == null ? new long[100] : m.getTickTimesNanos();
    }

    public static java.io.File mcc$get$anvilFile(MinecraftServer s) {
        var m = modern();
        return m == null ? new java.io.File("saves") : m.getServerDirectory().resolve("saves").toFile();
    }

    /** The tick lengths of each dimension (by legacy id) in nanoseconds. */
    public static java.util.Hashtable<Integer, long[]> mcc$get$worldTickTimes(MinecraftServer s) {
        java.util.Hashtable<Integer, long[]> out = new java.util.Hashtable<>();
        var m = modern();
        if (m == null) return out;
        for (var level : m.getAllLevels()) {
            long[] times = m.getTickTime(level.dimension());
            out.put(org.kylepitcock.legacyconnector.v1_12_2.bridge.EventBridge1122.dimensionId(level.dimension()), times == null ? new long[100] : times);
        }
        return out;
    }

    private legacyconnector.v1_12_2.net.minecraft.advancements.FunctionManager functionManager;

    /** The server's functions (a view of the modern function manager). */
    public synchronized legacyconnector.v1_12_2.net.minecraft.advancements.FunctionManager getFunctionManager() {
        if (functionManager == null) functionManager = new legacyconnector.v1_12_2.net.minecraft.advancements.FunctionManager(null, this);
        return functionManager;
    }

    /** The saves folder the running world is in (its worlds, level.dat and save handlers). */
    public legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveFormat getActiveAnvilConverter() {
        return legacyconnector.v1_12_2.net.minecraft.world.storage.SaveFormatOld.mcc$server();
    }

    public ICommandManager getCommandManager() {
        return commandManager;
    }

    public legacyconnector.v1_12_2.net.minecraft.server.management.PlayerList getPlayerList() {
        return playerList;
    }

    /** Replaces the player list the mods see (a mod's own list class; the game keeps its own list for the real work). */
    public void setPlayerList(legacyconnector.v1_12_2.net.minecraft.server.management.PlayerList list) {
        if (list != null) this.playerList = list;
    }

    /** Reloads the data packs (resources, recipes, functions) of the running server, like /reload. */
    public void reload() {
        var m = modern();
        if (m != null) m.reloadResources(m.getPackRepository().getSelectedIds());
    }

    public legacyconnector.v1_12_2.net.minecraft.server.management.PlayerProfileCache getPlayerProfileCache() {
        return profileCache;
    }

    // the main thread

    @Override
    public ListenableFuture<Object> addScheduledTask(Runnable runnableToSchedule) {
        var m = modern();
        if (m == null) {
            try {
                runnableToSchedule.run();
                return com.google.common.util.concurrent.Futures.immediateFuture(null);
            } catch (Throwable t) {
                return com.google.common.util.concurrent.Futures.immediateFailedFuture(t);
            }
        }
        return legacyconnector.v1_12_2.net.minecraft.util.IThreadListener.mcc$of(m).addScheduledTask(runnableToSchedule);
    }

    public <V> ListenableFuture<V> callFromMainThread(java.util.concurrent.Callable<V> callable) {
        com.google.common.util.concurrent.SettableFuture<V> f = com.google.common.util.concurrent.SettableFuture.create();
        Runnable task = () -> {
            try {
                f.set(callable.call());
            } catch (Throwable t) {
                f.setException(t);
            }
        };
        var m = modern();
        if (m == null || m.isSameThread()) task.run();
        else m.execute(task);
        return f;
    }

    @Override
    public boolean isCallingFromMinecraftThread() {
        var m = modern();
        return m == null || m.isSameThread();
    }

    // the server as a command sender (the console)

    @Override
    public String getName() {
        return "Server";
    }

    @Override
    public void sendMessage(legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent component) {
        if (component != null) org.slf4j.LoggerFactory.getLogger("LegacyConnector/1.12.2").info(component.getUnformattedText());
    }

    @Override
    public boolean canUseCommand(int permLevel, String commandName) {
        return true;
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.world.World getEntityWorld() {
        var server = modern();
        return server == null ? null : org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(server.overworld());
    }

    @Override
    public MinecraftServer getServer() {
        return this;
    }

    // state

    public boolean isDedicatedServer() {
        return !net.neoforged.fml.loading.FMLEnvironment.dist.isClient();
    }

    public boolean isSinglePlayer() {
        return net.neoforged.fml.loading.FMLEnvironment.dist.isClient();
    }

    public String getMinecraftVersion() {
        return "1.12.2";
    }

    public boolean isServerRunning() {
        var m = modern();
        return m != null && m.isRunning();
    }

    public int getTickCounter() {
        var m = modern();
        return m == null ? 0 : m.getTickCount();
    }

    public static long getCurrentTimeMillis() {
        return System.currentTimeMillis();
    }

    public boolean isHardcore() {
        var m = modern();
        return m != null && m.isHardcore();
    }

    public boolean isPVPEnabled() {
        var m = modern();
        return m == null || m.isPvpAllowed();
    }

    public void setAllowPvp(boolean allowPvp) {
        var m = modern();
        if (m != null) m.setPvpAllowed(allowPvp);
    }

    public void setOnlineMode(boolean online) {
        var m = modern();
        if (m != null) m.setUsesAuthentication(online);
    }

    public boolean isServerInOnlineMode() {
        var m = modern();
        return m != null && m.usesAuthentication();
    }

    public boolean isSnooperEnabled() {
        return false;
    }

    public int getOpPermissionLevel() {
        var m = modern();
        return m == null ? 4 : m.getOperatorUserPermissionLevel();
    }

    /** The single player world's owner (null on a dedicated server). */
    public String getServerOwner() {
        var m = modern();
        if (m == null || !m.isSingleplayer() || m.getSingleplayerProfile() == null) return null;
        return m.getSingleplayerProfile().getName();
    }

    public String[] getOnlinePlayerNames() {
        return playerList.getOnlinePlayerNames();
    }

    public String getFolderName() {
        var m = modern();
        if (m == null) return "world";
        // the world's folder, which need not be the level's name ("New World (1)")
        var root = m.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
        return root.getFileName() == null ? "world" : root.getFileName().toString();
    }

    public com.mojang.authlib.minecraft.MinecraftSessionService getMinecraftSessionService() {
        var m = modern();
        return m == null ? null : m.getSessionService();
    }

    /** Whether spawn protection stops the player from changing the block. */
    public boolean isBlockProtected(legacyconnector.v1_12_2.net.minecraft.world.World worldIn, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos,
            legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer playerIn) {
        var m = modern();
        if (m == null || worldIn == null || !(worldIn.mcc$level() instanceof net.minecraft.server.level.ServerLevel level) || playerIn == null
                || playerIn.mcc$player() == null) {
            return false;
        }
        return m.isUnderSpawnProtection(level, new net.minecraft.core.BlockPos(pos.getX(), pos.getY(), pos.getZ()), playerIn.mcc$player());
    }

    /** An entity in any loaded world by its UUID. */
    public legacyconnector.v1_12_2.net.minecraft.entity.Entity getEntityFromUuid(java.util.UUID uuid) {
        var m = modern();
        if (m == null || uuid == null) return null;
        for (var level : m.getAllLevels()) {
            var e = level.getEntity(uuid);
            if (e != null) return org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(e);
        }
        return null;
    }

    /** A file in the server's directory. */
    public java.io.File getFile(String fileName) {
        return new java.io.File(getDataDirectory(), fileName);
    }

    /** The game's directory (the server directory; the client's game directory in single player). */
    public java.io.File getDataDirectory() {
        var server = modern();
        return server == null ? net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().toFile() : server.getServerDirectory().toAbsolutePath().toFile();
    }

    private static net.minecraft.server.MinecraftServer mcc$modern() {
        return net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
    }

    public legacyconnector.v1_12_2.net.minecraft.world.WorldServer getWorld(int dimension) {
        var level = org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.levelOf(mcc$modern(), dimension);
        if (level == null) level = mcc$modern() == null ? null : mcc$modern().overworld();
        return (legacyconnector.v1_12_2.net.minecraft.world.WorldServer) org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(level);
    }

    public int getCurrentPlayerCount() {
        var server = mcc$modern();
        return server == null ? 0 : server.getPlayerCount();
    }

    public int getMaxPlayers() {
        var server = mcc$modern();
        return server == null ? 0 : server.getMaxPlayers();
    }

    public String getMOTD() {
        var server = mcc$modern();
        return server == null ? "" : server.getMotd();
    }

    public boolean getAllowNether() {
        var server = mcc$modern();
        return server == null || server.getLevel(net.minecraft.world.level.Level.NETHER) != null;
    }

    public boolean isFlightAllowed() {
        var server = mcc$modern();
        return server != null && server.isFlightAllowed();
    }


    // ---- area F: advancements and the worlds array

    public legacyconnector.v1_12_2.net.minecraft.advancements.AdvancementManager getAdvancementManager() {
        return legacyconnector.v1_12_2.net.minecraft.advancements.AdvancementManager.INSTANCE;
    }

    /** Phantom field: accesses are redirected to {@code mcc$get$worlds} (the loaded levels, overworld first, as 1.12's array). */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.WorldServer[] worlds;

    public static legacyconnector.v1_12_2.net.minecraft.world.WorldServer[] mcc$get$worlds(MinecraftServer s) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        // as in Forge 1.12 the array is empty while the server is about to start: its levels do not exist yet
        if (server == null || server.overworld() == null) return new legacyconnector.v1_12_2.net.minecraft.world.WorldServer[0];
        java.util.List<legacyconnector.v1_12_2.net.minecraft.world.WorldServer> out = new java.util.ArrayList<>();
        // Forge's server-about-to-start event runs before levels are made, when worlds is empty.
        var overworld = server.overworld();
        if (overworld != null && org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(overworld)
                instanceof legacyconnector.v1_12_2.net.minecraft.world.WorldServer w) out.add(w);
        for (var level : server.getAllLevels()) {
            if (level == overworld) continue;
            if (org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(level) instanceof legacyconnector.v1_12_2.net.minecraft.world.WorldServer w) out.add(w);
        }
        return out.toArray(new legacyconnector.v1_12_2.net.minecraft.world.WorldServer[0]);
    }

    // ---- area F: more of the server

    /**
     * Phantom field: accesses are redirected to {@code mcc$get$futureTaskQueue}, a queue whose {@code add} runs the task on the
     * server thread (mods queue FutureTasks into it directly instead of calling addScheduledTask).
     */
    @Deprecated
    public java.util.Queue<java.util.concurrent.FutureTask<?>> futureTaskQueue;

    private static final java.util.Queue<java.util.concurrent.FutureTask<?>> MCC$TASKS = new java.util.AbstractQueue<>() {
        @Override
        public boolean offer(java.util.concurrent.FutureTask<?> task) {
            if (task == null) return false;
            var server = mcc$modern();
            if (server == null || server.isSameThread()) task.run();
            else server.execute(task);
            return true;
        }

        @Override
        public java.util.concurrent.FutureTask<?> poll() {
            return null;
        }

        @Override
        public java.util.concurrent.FutureTask<?> peek() {
            return null;
        }

        @Override
        public java.util.Iterator<java.util.concurrent.FutureTask<?>> iterator() {
            return java.util.Collections.emptyIterator();
        }

        @Override
        public int size() {
            return 0;
        }
    };

    public static java.util.Queue<java.util.concurrent.FutureTask<?>> mcc$get$futureTaskQueue(MinecraftServer s) {
        return MCC$TASKS;
    }

    /** Phantom field: accesses are redirected to {@code mcc$get$currentTime} (the time of the last tick). */
    @Deprecated
    public long currentTime;

    public static long mcc$get$currentTime(MinecraftServer s) {
        return getCurrentTimeMillis();
    }

    public legacyconnector.v1_12_2.net.minecraft.util.datafix.DataFixer getDataFixer() {
        return legacyconnector.v1_12_2.net.minecraft.util.datafix.DataFixesManager.getDataFixer();
    }

    public boolean isCommandBlockEnabled() {
        var server = mcc$modern();
        return server != null && server.isCommandBlockEnabled();
    }

    public int getServerPort() {
        var server = mcc$modern();
        return server == null ? 25565 : server.getPort();
    }

    public String getServerHostname() {
        var server = mcc$modern();
        return server == null ? "" : server.getLocalIp();
    }

    public String getServerModName() {
        return "fml,forge";
    }

    public java.net.Proxy getServerProxy() {
        var server = mcc$modern();
        return server == null ? java.net.Proxy.NO_PROXY : server.getProxy();
    }

    public int getSpawnProtectionSize() {
        var server = mcc$modern();
        return server == null ? 16 : server.getSpawnProtectionRadius();
    }

    public int getSpawnRadius(legacyconnector.v1_12_2.net.minecraft.world.WorldServer worldIn) {
        var server = mcc$modern();
        if (server == null) return 10;
        var level = worldIn != null && worldIn.mcc$level() instanceof net.minecraft.server.level.ServerLevel l ? l : server.overworld();
        return server.getSpawnRadius(level);
    }

    public boolean isServerStopped() {
        var server = mcc$modern();
        return server == null || server.isStopped();
    }

    public void saveAllWorlds(boolean isSilent) {
        var server = mcc$modern();
        if (server != null) server.saveAllChunks(isSilent, false, false);
    }

    public void setAllowFlight(boolean allow) {
        var server = mcc$modern();
        if (server != null) server.setFlightAllowed(allow);
    }

    public boolean isAnvilFileSet() {
        return true;
    }

    public void initiateShutdown() {
        var server = mcc$modern();
        if (server != null) server.halt(false);
    }

    /** The largest world size (border radius) the server allows: the modern server limit. */
    public int getMaxWorldSize() {
        var server = mcc$modern();
        return server == null ? 29999984 : server.getAbsoluteMaxWorldSize();
    }

    /** Packets over this many bytes are compressed (-1: never). */
    public int getNetworkCompressionThreshold() {
        var server = mcc$modern();
        return server == null ? 256 : server.getCompressionThreshold();
    }

    /** Minutes without input before a player is kicked (0: never). */
    public void setPlayerIdleTimeout(int idleTimeout) {
        var server = mcc$modern();
        if (server != null) server.setPlayerIdleTimeout(idleTimeout);
    }

    public int getMaxPlayerIdleMinutes() {
        var server = mcc$modern();
        return server == null ? 0 : server.getPlayerIdleTimeout();
    }

    private String mcc$resourcePack = "";
    private String mcc$resourcePackHash = "";

    /** Remembers the resource pack the server would offer; the modern server reads its own setting. */
    public void setResourcePack(String url, String hash) {
        this.mcc$resourcePack = url == null ? "" : url;
        this.mcc$resourcePackHash = hash == null ? "" : hash;
    }

    public String getResourcePackUrl() {
        return mcc$resourcePack;
    }

    public String getResourcePackHash() {
        return mcc$resourcePackHash;
    }

    /** Stops the server (the modern server finishes its tick and saves first). */
    public void stopServer() {
        initiateShutdown();
    }

    public String getServerVersion() {
        return "1.12.2";
    }

    public void setMOTD(String motd) {
        var server = mcc$modern();
        if (server != null && motd != null) server.setMotd(motd);
    }

    /** The build height limit (the overworld's maximum build height). */
    public int getBuildLimit() {
        var server = mcc$modern();
        return server == null ? 256 : server.overworld().getMaxBuildHeight();
    }

    /** 1.12 stored a server-wide build limit; the modern game's is the dimension's height, so only mods' own reads of it are kept. */
    public void setBuildLimit(int maxBuildHeight) {
        mcc$buildLimit = Math.max(64, Math.min(256, maxBuildHeight));
    }

    private int mcc$buildLimit = 256;
    private static boolean mcc$spawnAnimals = true;

    /** Spawning of animals and npcs: the modern level's spawn settings (monsters keep the difficulty's setting). */
    public void setCanSpawnAnimals(boolean spawnAnimals) {
        mcc$spawnAnimals = spawnAnimals;
        var server = mcc$modern();
        if (server == null) return;
        for (var level : server.getAllLevels()) {
            level.setSpawnSettings(level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL, spawnAnimals);
        }
    }

    public boolean getCanSpawnAnimals() {
        return mcc$spawnAnimals;
    }

    /** Villagers (npcs) spawn with the animals in the modern level's settings. */
    public void setCanSpawnNPCs(boolean spawnNpcs) {
        setCanSpawnAnimals(spawnNpcs);
    }

    public boolean getCanSpawnNPCs() {
        return mcc$spawnAnimals;
    }

    public legacyconnector.v1_12_2.net.minecraft.world.GameType getGameType() {
        var server = mcc$modern();
        return server == null ? legacyconnector.v1_12_2.net.minecraft.world.GameType.SURVIVAL
                : legacyconnector.v1_12_2.net.minecraft.world.GameType.mcc$of(server.getDefaultGameType());
    }
}
