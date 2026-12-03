package legacyconnector.v1_12_2.net.minecraft.client.gui;

/**
 * The create-world screen. Displaying it opens the modern world creation screen. Mods' world type customisation screens get one as
 * their parent and write their settings into {@link #chunkProviderSettingsJson}, as 1.12's customize button expected; the selected
 * world type index is {@link #selectedIndex}.
 */
public class GuiCreateWorld extends GuiScreen {
    public static final String[] DISALLOWED_FILENAMES = new String[] {"CON", "COM", "PRN", "AUX", "CLOCK$", "NUL", "COM1", "COM2", "COM3",
            "COM4", "COM5", "COM6", "COM7", "COM8", "COM9", "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"};
    public GuiScreen parentScreen;
    public String chunkProviderSettingsJson = "";
    public int selectedIndex;
    // the screen's state: a mod's own create-world screen is a subclass that fills and draws these itself (Topography)
    public GuiTextField worldNameField;
    public GuiTextField worldSeedField;
    public String saveDirName;
    public String gameMode = "survival";
    public String savedGameMode;
    public boolean generateStructuresEnabled = true;
    public boolean allowCheats;
    public boolean allowCheatsWasSetByUser;
    public boolean bonusChestEnabled;
    public boolean hardCoreMode;
    public boolean alreadyGenerated;
    public boolean inMoreWorldOptionsDisplay;
    public GuiButton btnGameMode;
    public GuiButton btnMapFeatures;
    public GuiButton btnBonusItems;
    public GuiButton btnMapType;
    public GuiButton btnAllowCommands;
    public GuiButton btnCustomizeType;
    public String gameModeDesc1;
    public String gameModeDesc2;
    public String worldSeed = "";
    public String worldName;

    public GuiCreateWorld(GuiScreen parent) {
        this.parentScreen = parent;
        this.worldName = legacyconnector.v1_12_2.net.minecraft.client.resources.I18n.format("selectWorld.newWorld");
    }

    /** Fills the screen with an existing world's settings (the world list's "re-create"). */
    public void recreateFromExistingWorld(legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo original) {
        worldName = legacyconnector.v1_12_2.net.minecraft.client.resources.I18n.format("selectWorld.newWorld.copyOf", original.getWorldName());
        worldSeed = Long.toString(original.getSeed());
        chunkProviderSettingsJson = original.getGeneratorOptions();
        if (original.getTerrainType() != null) selectedIndex = original.getTerrainType().getId();
        generateStructuresEnabled = original.isMapFeaturesEnabled();
        allowCheats = original.areCommandsAllowed();
        hardCoreMode = original.isHardcoreModeEnabled();
        gameMode = hardCoreMode ? "hardcore" : original.getGameType().getName();
    }

    public GuiScreen mcc$parent() {
        return parentScreen;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /** A save folder name for a world name: unsafe characters and reserved device names escaped, then "-" added until it is free. */
    public static String getUncollidingSaveDirName(legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveFormat saveLoader, String name) {
        name = name.replaceAll("[\\./\"]", "_");
        for (String s : DISALLOWED_FILENAMES) {
            if (name.equalsIgnoreCase(s)) name = "_" + name + "_";
        }
        while (saveLoader != null && saveLoader.getWorldInfo(name) != null) name = name + "-";
        return name;
    }
}
