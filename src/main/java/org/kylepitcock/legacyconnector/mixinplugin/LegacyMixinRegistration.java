package org.kylepitcock.legacyconnector.mixinplugin;

import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigSource;

/** Maps runtime registration calls from LaunchWrapper plugins to the config NeoForge registered at startup. */
public final class LegacyMixinRegistration {
    private static final String PREFIX = "legacyconnector.legacy.";

    private LegacyMixinRegistration() {}

    @SuppressWarnings("deprecation")
    private static boolean alreadyRegistered(String original) {
        // getConfigs() contains only pending configs. The environment also retains those already applied.
        return containsOriginal(MixinEnvironment.getDefaultEnvironment().getMixinConfigs(), original);
    }

    static boolean containsOriginal(Iterable<String> registered, String original) {
        for (String config : registered) {
            if (!config.startsWith(PREFIX)) continue;
            int separator = config.indexOf('.', PREFIX.length());
            if (separator >= 0 && config.substring(separator + 1).equals(original)) return true;
        }
        return false;
    }

    public static void addConfiguration(String config) {
        if (!alreadyRegistered(config)) Mixins.addConfiguration(config);
    }

    public static void addConfiguration(String config, IMixinConfigSource source) {
        if (!alreadyRegistered(config)) Mixins.addConfiguration(config, source);
    }

    public static void addConfigurations(String... configs) {
        for (String config : configs) addConfiguration(config);
    }

    public static void addConfigurations(String[] configs, IMixinConfigSource source) {
        for (String config : configs) addConfiguration(config, source);
    }
}
