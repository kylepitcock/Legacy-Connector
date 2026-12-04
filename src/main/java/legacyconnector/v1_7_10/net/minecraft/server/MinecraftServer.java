package legacyconnector.v1_7_10.net.minecraft.server;

import java.util.Map;
import java.util.WeakHashMap;
import legacyconnector.v1_7_10.net.minecraft.command.ICommandSender;
import legacyconnector.v1_7_10.net.minecraft.network.ServerStatusResponse;
import legacyconnector.v1_7_10.net.minecraft.server.management.ServerConfigurationManager;
import legacyconnector.v1_7_10.net.minecraft.util.ChatComponentText;
import legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates;
import legacyconnector.v1_7_10.net.minecraft.util.IChatComponent;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.WorldServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.DimensionBridge;

/** View over the running modern server. */
public class MinecraftServer implements ICommandSender, Runnable {
    /**
     * Vanilla's {@code field_147145_h}, its FIRST declared field. Mods borrowed the game's log4j logger by walking
     * {@code MinecraftServer.class.getDeclaredFields()} and reading each with {@code get(null)} until one is a Logger; reading an
     * instance field that way throws, so the logger must come before every instance field or the mod's logger stays null (#245).
     */
    public static final org.apache.logging.log4j.Logger logger = org.apache.logging.log4j.LogManager.getLogger("Minecraft");
    public static final java.io.File USER_CACHE_FILE = new java.io.File("usercache.json");
    public final legacyconnector.v1_7_10.net.minecraft.profiler.Profiler theProfiler = legacyconnector.v1_7_10.net.minecraft.profiler.Profiler.INSTANCE;
    private static final Map<net.minecraft.server.MinecraftServer, MinecraftServer> VIEWS = new WeakHashMap<>();
    private final net.minecraft.server.MinecraftServer mcc$server;
    private final ServerConfigurationManager configurationManager;

    protected MinecraftServer(net.minecraft.server.MinecraftServer server) {
        this.mcc$server = server;
        this.configurationManager = mcc$createPlayerList();
    }

    /** Vanilla's public constructor; a mod's own server subclass (test servers) has no modern server behind it. */
    public MinecraftServer(java.io.File anvilFile, java.net.Proxy proxy) {
        this((net.minecraft.server.MinecraftServer) null);
    }

    /** The dedicated server answers with its {@code DedicatedPlayerList}. */
    protected ServerConfigurationManager mcc$createPlayerList() {
        return new ServerConfigurationManager(this);
    }

    public static synchronized MinecraftServer mcc$wrap(net.minecraft.server.MinecraftServer server) {
        return server == null ? null : org.kylepitcock.legacyconnector.core.LevelReleases.view(VIEWS, server,
                s -> s.isDedicatedServer() ? new legacyconnector.v1_7_10.net.minecraft.server.dedicated.DedicatedServer(s) : new legacyconnector.v1_7_10.net.minecraft.server.integrated.IntegratedServer(s));
    }

    static {
        // perf.releaseUnloadedLevels: the view holds its server, which held every level of a closed singleplayer world
        org.kylepitcock.legacyconnector.core.LevelReleases.onServerStopped(MinecraftServer::mcc$release);
    }

    private static synchronized void mcc$release(net.minecraft.server.MinecraftServer server) {
        org.kylepitcock.legacyconnector.core.LevelReleases.release(VIEWS, server);
    }

    public net.minecraft.server.MinecraftServer mcc$modern() {
        return mcc$server;
    }

    /** Stand-in while mods load: 1.7.10 mods see a server object in init and register commands on it. */
    private static final MinecraftServer PRESTART = new MinecraftServer(null);

    public static MinecraftServer getServer() {
        MinecraftServer running = mcc$wrap(ServerLifecycleHooks.getCurrentServer());
        return running != null ? running : legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.mcc$isLoading() ? PRESTART : null;
    }

    private legacyconnector.v1_7_10.net.minecraft.command.ServerCommandManager commandManager;

    public synchronized legacyconnector.v1_7_10.net.minecraft.command.ICommandManager getCommandManager() {
        if (commandManager == null) commandManager = new legacyconnector.v1_7_10.net.minecraft.command.ServerCommandManager(mcc$server);
        return commandManager;
    }

    /** The server's listening endpoints (the host owns the sockets; see {@link legacyconnector.v1_7_10.net.minecraft.network.NetworkSystem}). */
    public legacyconnector.v1_7_10.net.minecraft.network.NetworkSystem getNetworkSystem() {
        return legacyconnector.v1_7_10.net.minecraft.network.NetworkSystem.INSTANCE;
    }

    public ServerConfigurationManager getConfigurationManager() {
        return configurationManager;
    }

    /** Phantom: redirected to {@link #mcc$get$worldServers} (the overworld first, as 1.7.10's array was indexed by dimension order). */
    @Deprecated
    public WorldServer[] worldServers;

    public static WorldServer[] mcc$get$worldServers(MinecraftServer s) {
        if (s.mcc$server == null) return new WorldServer[0];
        java.util.List<WorldServer> out = new java.util.ArrayList<>();
        ServerLevel overworld = s.mcc$server.overworld();
        out.add((WorldServer) WorldServer.mcc$wrap(overworld));
        for (ServerLevel level : s.mcc$server.getAllLevels()) {
            if (level != overworld) out.add((WorldServer) WorldServer.mcc$wrap(level));
        }
        return out.toArray(new WorldServer[0]);
    }

    public WorldServer worldServerForDimension(int dimension) {
        ServerLevel level = DimensionBridge.level(mcc$server, dimension);
        return level == null ? null : (WorldServer) WorldServer.mcc$wrap(level);
    }

    public java.io.File getFile(String name) {
        // before the server exists (mods asked during preInit, as FML had created the server by then) the game directory is the same folder
        return new java.io.File(mcc$server == null ? net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().toFile() : mcc$server.getServerDirectory().toAbsolutePath().toFile(), name);
    }

    /** The game's directory (the server directory; the client's game directory in single player). */
    public java.io.File getDataDirectory() {
        return mcc$server == null ? new java.io.File(".") : mcc$server.getServerDirectory().toAbsolutePath().toFile();
    }

    /** The saves folder holding the running world (its parent folder). */
    public legacyconnector.v1_7_10.net.minecraft.world.storage.ISaveFormat getActiveAnvilConverter() {
        java.io.File saves = mcc$server == null ? new java.io.File(".")
                : mcc$server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getParent().toFile();
        return new legacyconnector.v1_7_10.net.minecraft.world.chunk.storage.AnvilSaveConverter(saves);
    }

    /** The name of the world (the level name; the folder name if there is none). */
    public String getWorldName() {
        if (mcc$server == null) return "world";
        String name = mcc$server.getWorldData().getLevelName();
        return name == null || name.isEmpty() ? getFolderName() : name;
    }

    /** The world's folder ("world"): the root path is "world/.", so it is the normalised path's own name, not its parent's. */
    public String getFolderName() {
        if (mcc$server == null) return "world";
        var root = mcc$server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
        return root.getFileName() == null ? "world" : root.getFileName().toString();
    }

    public boolean isServerInOnlineMode() {
        return mcc$server != null && mcc$server.usesAuthentication();
    }

    public static long getSystemTimeMillis() {
        return System.nanoTime() / 1000000L;
    }

    public boolean isCommandBlockEnabled() {
        return mcc$server != null && mcc$server.isCommandBlockEnabled();
    }

    public com.mojang.authlib.minecraft.MinecraftSessionService getMinecraftSessionService() {
        return mcc$server.getSessionService();
    }

    public int getTickCounter() {
        return mcc$server == null ? 0 : mcc$server.getTickCount();
    }

    public boolean isDedicatedServer() {
        // a mod asking before the server exists (preInit) gets the answer of the distribution it runs on
        return mcc$server == null ? net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer() : mcc$server.isDedicatedServer();
    }

    public int getCurrentPlayerCount() {
        return mcc$server == null ? 0 : mcc$server.getPlayerCount();
    }

    /** Radius (blocks) around the world spawn where only operators change blocks (spawn-protection). */
    public int getSpawnProtectionSize() {
        return mcc$server == null ? 16 : mcc$server.getSpawnProtectionRadius();
    }

    /** One server tick: the host game runs its own loop, so a mod calling it changes nothing. */
    public void tick() {
    }

    /** The build height limit (the level's maximum build height). */
    public int getBuildLimit() {
        if (mcc$buildLimit != null) return mcc$buildLimit;
        var overworld = mcc$server == null ? null : mcc$server.overworld();
        return overworld == null ? 256 : overworld.getMaxBuildHeight();
    }

    public boolean isFlightAllowed() {
        return mcc$server != null && mcc$server.isFlightAllowed();
    }

    public int getMaxPlayers() {
        return mcc$server == null ? 0 : mcc$server.getMaxPlayers();
    }

    public String[] getAllUsernames() {
        return mcc$server.getPlayerNames();
    }

    /** The permission level of operators (4: everything). */
    public int getOpPermissionLevel() {
        return 4;
    }

    public String getServerOwner() {
        return mcc$server.getSingleplayerProfile() == null ? null : mcc$server.getSingleplayerProfile().getName();
    }

    public String getMOTD() {
        return mcc$server == null ? "A Minecraft Server" : mcc$server.getMotd();
    }

    public boolean isServerRunning() {
        return mcc$server != null && mcc$server.isRunning();
    }

    public boolean isSinglePlayer() {
        return mcc$server != null && mcc$server.isSingleplayer(); // false while mods preInit (the dedicated/client split is not known yet)
    }

    public String getServerModName() {
        return "fml,forge,legacyconnector";
    }

    public String getMinecraftVersion() {
        return "1.7.10";
    }

    public void initiateShutdown() {
        mcc$server.halt(false);
    }

    @Override
    public void run() {
    }

    // ------------------------------------------------------------------ ICommandSender (the console)

    @Override
    public String getCommandSenderName() {
        return "Server";
    }

    @Override
    public IChatComponent getFormattedCommandSenderName() {
        return new ChatComponentText(getCommandSenderName());
    }

    @Override
    public void addChatMessage(IChatComponent message) {
        mcc$server.sendSystemMessage(message.mcc$toModern());
    }

    @Override
    public boolean canCommandSenderUseCommand(int level, String command) {
        return true;
    }

    @Override
    public ChunkCoordinates getPlayerCoordinates() {
        return new ChunkCoordinates(0, 0, 0);
    }

    @Override
    public World getEntityWorld() {
        return worldServerForDimension(0);
    }
    public boolean isPVPEnabled() {
        return mcc$server.isPvpAllowed();
    }

    public boolean getAllowNether() {
        return mcc$server.getLevel(net.minecraft.world.level.Level.NETHER) != null;
    }

    public boolean isServerStopped() {
        return mcc$server.isStopped();
    }

    public legacyconnector.v1_7_10.net.minecraft.server.management.PlayerProfileCache getPlayerProfileCache() {
        return new legacyconnector.v1_7_10.net.minecraft.server.management.PlayerProfileCache(mcc$modern());
    }

    /** Phantom: redirected to {@link #mcc$get$worldTickTimes} (dimension id to the last 100 tick times in nanoseconds). */
    @Deprecated
    public java.util.Hashtable worldTickTimes;

    public static java.util.Hashtable mcc$get$worldTickTimes(MinecraftServer s) {
        java.util.Hashtable<Integer, long[]> out = new java.util.Hashtable<>();
        if (s.mcc$server == null) return out;
        for (ServerLevel level : s.mcc$server.getAllLevels()) {
            long[] times = s.mcc$server.getTickTime(level.dimension());
            if (times != null) out.put(legacyconnector.v1_7_10.net.minecraft.world.WorldProvider.dimensionId(level.dimension()), times);
        }
        return out;
    }

    public com.mojang.authlib.GameProfileRepository getGameProfileRepository() {
        return mcc$server == null ? null : mcc$server.getProfileRepository();
    }

    /** The address the server listens on ("" for all addresses and for the integrated server). */
    public String getHostname() {
        return mcc$server == null || mcc$server.getLocalIp() == null ? "" : mcc$server.getLocalIp();
    }

    /** Whether the player may not change the block because it is inside the spawn protection. */
    public boolean isBlockProtected(World world, int x, int y, int z, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        if (mcc$server == null || world == null || !(world.mcc$fullLevel() instanceof ServerLevel level)) return false;
        return mcc$server.isUnderSpawnProtection(level, new net.minecraft.core.BlockPos(x, y, z), player == null ? null : player.mcc$player());
    }

    public void logInfo(String message) {
        org.slf4j.LoggerFactory.getLogger("Minecraft").info(message);
    }

    public void setMOTD(String motd) {
        if (mcc$server != null) mcc$server.setMotd(motd);
    }

    /** The difficulty of every dimension (the dedicated server's setting too). */
    public void setDifficultyForAllWorlds(legacyconnector.v1_7_10.net.minecraft.world.EnumDifficulty difficulty) {
        if (mcc$server == null || difficulty == null) return;
        mcc$server.setDifficulty(net.minecraft.world.Difficulty.byId(difficulty.getDifficultyId()), true);
    }

    /** Whether players are put into the default game mode on every login. */
    public boolean getForceGamemode() {
        return mcc$server != null && mcc$server.getForcedGameType() != null;
    }

    /** The game mode new players start in. */
    public void setGameType(legacyconnector.v1_7_10.net.minecraft.world.WorldSettings.GameType type) {
        if (mcc$server != null && type != null && type.getID() >= 0) mcc$server.setDefaultGameType(net.minecraft.world.level.GameType.byId(type.getID()));
    }

    public void logSevere(String message) {
        org.slf4j.LoggerFactory.getLogger("Minecraft").error(message);
    }

    public void logWarning(String message) {
        org.slf4j.LoggerFactory.getLogger("Minecraft").warn(message);
    }

    public void setAllowPvp(boolean allow) {
        if (mcc$server != null) mcc$server.setPvpAllowed(allow);
    }

    /**
     * Ends a hardcore game (Hardcore Questing Mode when the last life is lost): the server stops. The world folder is
     * kept; the modern client offers to delete a hardcore world itself.
     */
    public void deleteWorldAndStopServer() {
        org.slf4j.LoggerFactory.getLogger("LegacyConnector").warn("A legacy mod ended the game (deleteWorldAndStopServer); stopping the server, the world is kept");
        initiateShutdown();
    }

    private ServerStatusResponse mcc$status;

    /** What the server list shows (the description is the MOTD, the counts are live). */
    public synchronized ServerStatusResponse getServerStatusResponse() {
        if (mcc$status == null) mcc$status = new ServerStatusResponse(this);
        return mcc$status;
    }

    /** The proxy the server connects through (none). */
    public java.net.Proxy getServerProxy() {
        return java.net.Proxy.NO_PROXY;
    }

    /** Whether this is the demo version of the game (it never is). */
    public boolean isDemo() {
        return false;
    }

    /** Whether players are checked against the account servers (the dedicated server's {@code online-mode}). */
    public void setOnlineMode(boolean online) {
        if (mcc$server != null) mcc$server.setUsesAuthentication(online);
    }

    /** Whether players may fly in survival without being kicked. */
    public void setAllowFlight(boolean allow) {
        if (mcc$server != null) mcc$server.setFlightAllowed(allow);
    }

    private Integer mcc$buildLimit;
    private Boolean mcc$spawnAnimals;
    private Boolean mcc$spawnNpcs;

    /** The build height mods read back (a mod may lower it; the host's world height itself is fixed by the dimension type). */
    public void setBuildLimit(int limit) {
        mcc$buildLimit = limit;
    }

    /** The difficulty of the world. */
    public legacyconnector.v1_7_10.net.minecraft.world.EnumDifficulty getDifficulty() {
        return mcc$server == null ? legacyconnector.v1_7_10.net.minecraft.world.EnumDifficulty.NORMAL
                : legacyconnector.v1_7_10.net.minecraft.world.EnumDifficulty.mcc$of(mcc$server.getWorldData().getDifficulty());
    }

    /** The game mode new players start in. */
    public legacyconnector.v1_7_10.net.minecraft.world.WorldSettings.GameType getGameType() {
        return mcc$server == null ? legacyconnector.v1_7_10.net.minecraft.world.WorldSettings.GameType.SURVIVAL
                : legacyconnector.v1_7_10.net.minecraft.world.WorldSettings.GameType.getByID(mcc$server.getDefaultGameType().getId());
    }

    public boolean isHardcore() {
        return mcc$server != null && mcc$server.getWorldData().isHardcore();
    }

    /** The port the server listens on (a singleplayer world not opened to the LAN: -1, as the host reports). */
    public int getServerPort() {
        return mcc$server == null ? -1 : mcc$server.getPort();
    }

    /** Whether the main loop is running (the server has started and is not shutting down). */
    public boolean serverIsInRunLoop() {
        return mcc$server != null && mcc$server.isRunning();
    }

    /** Whether an achievement is announced in chat (the host's {@code announceAdvancements} rule). */
    public boolean isAnnouncingPlayerAchievements() {
        return mcc$server == null || mcc$server.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_ANNOUNCE_ADVANCEMENTS);
    }

    public boolean getCanSpawnAnimals() {
        return mcc$spawnAnimals != null ? mcc$spawnAnimals : mcc$server == null || mcc$server.isSpawningAnimals();
    }

    public boolean getCanSpawnNPCs() {
        return mcc$spawnNpcs != null ? mcc$spawnNpcs : mcc$server == null || mcc$server.areNpcsEnabled();
    }

    /** Switches passive-animal spawning in every dimension that is loaded. */
    public void setCanSpawnAnimals(boolean allow) {
        mcc$spawnAnimals = allow;
        if (mcc$server == null) return;
        for (ServerLevel level : mcc$server.getAllLevels()) {
            level.setSpawnSettings(mcc$server.isSpawningMonsters(), allow);
        }
    }

    /** Villager spawning (kept for {@link #getCanSpawnNPCs}; the host spawns villagers through structures, not a per-server switch). */
    public void setCanSpawnNPCs(boolean allow) {
        mcc$spawnNpcs = allow;
    }

    /** The commands (and the arguments the command offers) that complete a typed command line. */
    public java.util.List getPossibleCompletions(ICommandSender sender, String line) {
        java.util.List out = new java.util.ArrayList();
        if (line == null) return out;
        boolean slash = line.startsWith("/");
        if (slash) line = line.substring(1);
        String[] words = line.split(" ", -1);
        if (words.length <= 1) {
            for (Object name : getCommandManager().getPossibleCommands(sender, words.length == 0 ? "" : words[0])) out.add(slash ? "/" + name : name);
        } else {
            Object command = getCommandManager().getCommands().get(words[0]);
            if (command instanceof legacyconnector.v1_7_10.net.minecraft.command.ICommand c) {
                java.util.List options = c.addTabCompletionOptions(sender, java.util.Arrays.copyOfRange(words, 1, words.length));
                if (options != null) out.addAll(options);
            }
        }
        return out;
    }
}
