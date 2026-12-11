package legacyconnector.v1_20_1.net.minecraftforge.versions.forge;

import net.neoforged.fml.ModList;

/** Forge 1.20.1's version holder, answered with the Forge 1.20.1 build the layer stands in for. */
public final class ForgeVersion {
    public static final String MOD_ID = "forge";

    private ForgeVersion() {
    }

    /** The Forge 1.20.1 release the shim stands in for (mods gate on "47.x or higher"; the running NeoForge's own 21.x would fail every such check). */
    public static final String FORGE_VERSION = "47.4.10";

    public static String getVersion() {
        return FORGE_VERSION;
    }

    public static int getMajor() {
        return Integer.parseInt(FORGE_VERSION.split("\\.")[0]);
    }

    /** The update-check status of the running NeoForge (Forge's {@code ForgeVersion.getStatus()}). */
    public static net.neoforged.fml.VersionChecker.Status getStatus() {
        return ModList.get().getModContainerById("neoforge")
                .map(c -> net.neoforged.fml.VersionChecker.getResult(c.getModInfo()).status())
                .orElse(net.neoforged.fml.VersionChecker.Status.UP_TO_DATE);
    }

    public static String getSpec() {
        return getVersion();
    }
}
