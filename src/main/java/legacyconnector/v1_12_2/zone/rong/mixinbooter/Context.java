package legacyconnector.v1_12_2.zone.rong.mixinbooter;

import java.util.Collection;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.FMLLaunchHandler;

/** Values supplied to a MixinBooter configuration callback. */
public final class Context {
    private final String mixinConfig;
    private final Collection<String> presentMods;

    public Context(String mixinConfig, Collection<String> presentMods) {
        this.mixinConfig = mixinConfig;
        this.presentMods = presentMods;
    }

    public enum ModLoader { FORGE, CLEANROOM }

    public ModLoader modLoader() {
        return ModLoader.FORGE;
    }

    public boolean inDev() {
        return FMLLaunchHandler.isDeobfuscatedEnvironment();
    }

    public String mixinConfig() {
        return mixinConfig;
    }

    public boolean isModPresent(String id) {
        return presentMods.contains(id);
    }
}
