package legacyconnector.v1_12_2.net.minecraftforge.fml.client;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.client.entity.EntityPlayerSP;
import legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreen;
import legacyconnector.v1_12_2.net.minecraft.client.multiplayer.WorldClient;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** FML's client side: the client, its player and world, screens, and texture error tracking. */
public class FMLClientHandler {
    private static final FMLClientHandler INSTANCE = new FMLClientHandler();
    /** Forge's resource packs, read reflectively by libraries such as GeckoLib. */
    @SuppressWarnings("unused")
    private final List<legacyconnector.v1_12_2.net.minecraft.client.resources.IResourcePack> resourcePackList = new ArrayList<>();
    private boolean mcc$resourcePackListInitialized;

    /** FML's records of textures that failed to load (private; mods read them by reflection to report broken textures: Blood Magic). They stay empty here. */
    @SuppressWarnings("unused")
    private final com.google.common.collect.SetMultimap<String, ResourceLocation> missingTextures = com.google.common.collect.HashMultimap.create();
    @SuppressWarnings("unused")
    private final java.util.Set<String> badTextureDomains = new java.util.HashSet<>();

    public static FMLClientHandler instance() {
        return INSTANCE;
    }

    public Minecraft getClient() {
        return Minecraft.getMinecraft();
    }

    public EntityPlayerSP getClientPlayerEntity() {
        return Minecraft.mcc$get$player(getClient());
    }

    public WorldClient getWorldClient() {
        return Minecraft.mcc$get$world(getClient());
    }

    /** OptiFine does not exist for this game; mods use this to switch off their workarounds. */
    /** Lines the title screen adds to its branding: none (the layer has no optifine container to name). */
    public java.util.List<String> getAdditionalBrandingInformation() {
        return java.util.Collections.emptyList();
    }

    public boolean hasOptifine() {
        return false;
    }

    /** Shows the screen when the player is the client's own player (FML ignored other players). */
    public void displayGuiScreen(EntityPlayer player, GuiScreen gui) {
        if (player == null || player == getClientPlayerEntity()) getClient().displayGuiScreen(gui);
    }

    public void showGuiScreen(Object clientGuiElement) {
        if (clientGuiElement instanceof GuiScreen gui) getClient().displayGuiScreen(gui);
    }

    public GuiScreen getCurrentScreen() {
        return Minecraft.mcc$get$currentScreen(getClient());
    }

    public boolean isGUIOpen(Class<? extends GuiScreen> gui) {
        GuiScreen current = getCurrentScreen();
        return current != null && gui != null && current.getClass() == gui;
    }

    public void trackMissingTexture(ResourceLocation resourceLocation) {
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/Textures").debug("Legacy mod texture missing: {}", resourceLocation);
    }

    public void trackBrokenTexture(ResourceLocation resourceLocation, String error) {
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/Textures").debug("Legacy mod texture broken: {} ({})", resourceLocation, error);
    }

    public boolean isLoading() {
        return net.minecraft.client.Minecraft.getInstance().getOverlay() != null;
    }

    public void refreshResources() {
        net.minecraft.client.Minecraft.getInstance().reloadResourcePacks();
    }

    public legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side getSide() {
        return legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side.CLIENT;
    }

    public legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side getEffectiveSide() {
        return net.minecraft.client.Minecraft.getInstance().isSameThread() ? legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side.CLIENT
                : legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side.SERVER;
    }

    public java.io.File getSavesDir() {
        return net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("saves").toFile();
    }

    public String getCurrentLanguage() {
        return net.minecraft.client.Minecraft.getInstance().options.languageCode;
    }
    /** The config screen factory of a mod (its {@code @Mod(guiFactory)}, or Forge's default screen for {@code @Config} mods). */
    public IModGuiFactory getGuiFactoryFor(legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer selectedMod) {
        return selectedMod == null ? null : org.kylepitcock.legacyconnector.v1_12_2.client.ConfigScreens1122.factoryFor(selectedMod.getModId());
    }

    /** Reloads the resource packs; the modern game reloads everything (Forge's selective reload has no counterpart). */
    public void refreshResources(legacyconnector.v1_12_2.net.minecraftforge.client.resource.IResourceType... inclusion) {
        refreshResources();
    }

    public legacyconnector.v1_12_2.net.minecraft.network.NetworkManager getClientToServerNetworkManager() {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        return connection == null ? null : legacyconnector.v1_12_2.net.minecraft.network.NetworkManager.mcc$of(connection.getConnection());
    }

    /** The integrated server while playing single player (null on a remote server). */
    public legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer getServer() {
        return net.minecraft.client.Minecraft.getInstance().hasSingleplayerServer() ? legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer.mcc$instance() : null;
    }

    /** FML drew its own loading or error screen here; the modern game has its own loading overlay, so nothing is drawn. */
    public boolean handleLoadingScreen(legacyconnector.v1_12_2.net.minecraft.client.gui.ScaledResolution scaledResolution) {
        return false;
    }

    /** Rebuilds the world's chunk meshes (after a mod changed how its blocks render). */
    public void reloadRenderers() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.levelRenderer != null) mc.levelRenderer.allChanged();
    }

    // ------------------------------------------------------------------ area R2b

    /** Connects to a server from a screen (the game's connecting screen; back to the screen when it fails). */
    public void connectToServer(GuiScreen guiMultiplayer, legacyconnector.v1_12_2.net.minecraft.client.multiplayer.ServerData serverEntry) {
        if (serverEntry == null) return;
        org.kylepitcock.legacyconnector.v1_12_2.client.Minecraft1122.connect(guiMultiplayer, serverEntry.serverIP, serverEntry);
    }

    /** Makes Forge's file-enumeration list available before legacy load-complete listeners register. */
    public void mcc$ensureResourcePackList() {
        if (mcc$resourcePackListInitialized) return;
        mcc$refreshResourcePackList();
    }

    /** Rebuilds Forge's mod resource-pack list for libraries that enumerate files outside the resource manager API. */
    public synchronized void mcc$refreshResourcePackList() {
        List<legacyconnector.v1_12_2.net.minecraft.client.resources.IResourcePack> packs =
                mcc$resourcePacks(legacyconnector.v1_12_2.net.minecraftforge.fml.common.Loader.instance().getIndexedModList().values());
        for (var pack : resourcePackList) {
            if (pack instanceof AutoCloseable closeable) {
                try {
                    closeable.close();
                } catch (Exception e) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Client")
                            .warn("Could not close a legacy mod resource pack", e);
                }
            }
        }
        resourcePackList.clear();
        resourcePackList.addAll(packs);
        mcc$resourcePackListInitialized = true;
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/Client").info("Registered {} Forge-compatible legacy resource pack(s)", packs.size());
    }

    static List<legacyconnector.v1_12_2.net.minecraft.client.resources.IResourcePack> mcc$resourcePacks(
            Iterable<legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer> containers) {
        List<legacyconnector.v1_12_2.net.minecraft.client.resources.IResourcePack> packs = new ArrayList<>();
        for (var container : containers) {
            try {
                File source = container.getSource();
                if (source == null || !source.exists()) continue;
                legacyconnector.v1_12_2.net.minecraft.client.resources.IResourcePack pack;
                if (source.isDirectory()) pack = new FMLFolderResourcePack(container);
                else if (source.isFile()) pack = new FMLFileResourcePack(container);
                else continue;
                pack.getResourceDomains();
                packs.add(pack);
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Client")
                        .warn("Could not expose the resource pack for legacy mod {}", container.getModId(), e);
            }
        }
        return packs;
    }

    /** The resource pack of a mod's files (its jar or folder), or null for an unknown mod. */
    public legacyconnector.v1_12_2.net.minecraft.client.resources.IResourcePack getResourcePackFor(String modId) {
        // a legacy mod: FML's pack over its jar or folder, which knows its mod container
        var legacy = modId == null ? null : legacyconnector.v1_12_2.net.minecraftforge.fml.common.Loader.instance().getIndexedModList().get(modId);
        if (legacy != null && legacy.getSource() != null && legacy.getSource().exists()) {
            return legacy.getSource().isDirectory() ? new FMLFolderResourcePack(legacy) : new FMLFileResourcePack(legacy);
        }
        var file = modId == null ? null : net.neoforged.fml.ModList.get().getModFileById(modId);
        if (file == null) return null;
        java.io.File path = file.getFile().getFilePath().toFile();
        return path.isDirectory() ? new legacyconnector.v1_12_2.net.minecraft.client.resources.FolderResourcePack(path)
                : new legacyconnector.v1_12_2.net.minecraft.client.resources.FileResourcePack(path);
    }
}
