package legacyconnector.v1_12_2.net.minecraft.server.integrated;

/**
 * The single player server ({@code Minecraft.getIntegratedServer()}): like {@code MinecraftServer} a view answering from the modern server
 * that runs. On a client it is the {@code MinecraftServer} view itself.
 */
public class IntegratedServer extends legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer {
    public IntegratedServer() {
    }

    /** The settings the running world was opened with; mods read the field by reflection while the server is about to start (SkyGrid, #393). */
    public legacyconnector.v1_12_2.net.minecraft.world.WorldSettings worldSettings;

    /** Fills {@link #worldSettings} from the starting server (before its levels exist: the world type comes from the overworld's generator). */
    public void mcc$captureSettings(net.minecraft.server.MinecraftServer m) {
        var data = m.getWorldData();
        var stem = m.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.LEVEL_STEM).get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD);
        var type = legacyconnector.v1_12_2.net.minecraft.world.WorldType.DEFAULT;
        if (stem != null) {
            if (stem.generator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource) type = legacyconnector.v1_12_2.net.minecraft.world.WorldType.FLAT;
            else {
                var own = legacyconnector.v1_12_2.net.minecraft.world.WorldType.mcc$ofSettings(stem.generator());
                if (own != null) type = own;
            }
        }
        worldSettings = new legacyconnector.v1_12_2.net.minecraft.world.WorldSettings(data.worldGenOptions().seed(),
                legacyconnector.v1_12_2.net.minecraft.world.GameType.getByID(data.getGameType().getId()), data.worldGenOptions().generateStructures(),
                data.isHardcore(), type);
    }

    /** 1.12's constructor of the single player server; the game starts its own, so the arguments are not used. */
    public IntegratedServer(legacyconnector.v1_12_2.net.minecraft.client.Minecraft client, String folderName, String worldName,
            legacyconnector.v1_12_2.net.minecraft.world.WorldSettings settings, com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService auth,
            com.mojang.authlib.minecraft.MinecraftSessionService sessionService, com.mojang.authlib.GameProfileRepository profileRepository,
            legacyconnector.v1_12_2.net.minecraft.server.management.PlayerProfileCache profileCache) {
    }

    private static net.minecraft.server.MinecraftServer mcc$server() {
        return net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
    }

    /** The world's icon file (icon.png of the world folder). */
    public java.io.File getWorldIconFile() {
        var m = mcc$server();
        return m == null ? null : m.getWorldPath(net.minecraft.world.level.storage.LevelResource.ICON_FILE).toFile();
    }

    public boolean isWorldIconSet() {
        java.io.File f = getWorldIconFile();
        return f != null && f.isFile();
    }

    /** 1.12 opens the world folder here; the game loads its worlds itself before a mod can ask, so there is nothing to load. */
    public void loadAllWorlds(String saveName, String worldNameIn, long seed, legacyconnector.v1_12_2.net.minecraft.world.WorldType type, String generatorOptions) {
    }

    /** Whether the world is open to LAN. */
    public boolean getPublic() {
        var m = mcc$server();
        return m != null && m.isPublished();
    }

    /** The world's display name (the folder is {@code getFolderName}). */
    public String getWorldName() {
        var m = mcc$server();
        return m == null ? "" : m.getWorldData().getLevelName();
    }

    /** Whether the server has started and runs its tick loop (false before startup and after it stopped). */
    public boolean serverIsInRunLoop() {
        var m = mcc$server();
        return m != null && m.isRunning() && !m.isStopped();
    }

    @Override
    public boolean isDedicatedServer() {
        return false;
    }
}
