package legacyconnector.v1_12_2.net.minecraftforge.fml.common;

import java.util.AbstractMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * FML's loading state machine. Its master bus receives each state event once, and {@code eventChannels} maps a mod id to the Guava bus
 * that delivers that mod's lifecycle events (preInit, init, ...), and libraries reach it by reflection through
 * {@code Loader.modController} to register their own lifecycle handlers for a mod (SuperMartijn642's Core Lib).
 */
public class LoadController {
    /** Forge's package-to-container index, also read reflectively by legacy libraries. */
    private final com.google.common.collect.ListMultimap<String, ModContainer> packageOwners =
            com.google.common.collect.ArrayListMultimap.create();

    void mcc$buildPackageOwners() {
        mcc$buildPackageOwners(Loader.instance().getModList());
    }

    void mcc$buildPackageOwners(Iterable<ModContainer> containers) {
        packageOwners.clear();
        for (ModContainer container : containers) {
            if (!container.isImmutable() && container.getMod() != null) {
                for (String name : container.getOwnedPackages()) packageOwners.put(name, container);
            }
        }
    }
    /** Mod id to the container's lifecycle bus, read live (containers are created while mods are discovered). */
    private final Map<String, com.google.common.eventbus.EventBus> eventChannels = new AbstractMap<>() {
        @Override
        public com.google.common.eventbus.EventBus get(Object key) {
            ModContainer c = key instanceof String id ? Loader.instance().getIndexedModList().get(id) : null;
            return c instanceof org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122 legacy ? legacy.mcc$bus() : null;
        }

        @Override
        public Set<Entry<String, com.google.common.eventbus.EventBus>> entrySet() {
            Map<String, com.google.common.eventbus.EventBus> out = new LinkedHashMap<>();
            for (ModContainer c : Loader.instance().getModList()) {
                if (c instanceof org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122 legacy) out.put(c.getModId(), legacy.mcc$bus());
            }
            return out.entrySet();
        }
    };

    private final com.google.common.eventbus.EventBus masterChannel = new com.google.common.eventbus.EventBus();

    /** Forge's global phase entry point. The platform separately dispatches per-mod events with each mod's metadata. */
    public void distributeStateMessage(LoaderState state, Object... eventData) {
        if (state.hasEvent()) masterChannel.post(state.getEvent(eventData));
    }

    /** The container whose event is being delivered. */
    public ModContainer activeContainer() {
        return Loader.instance().activeModContainer();
    }

    public LoaderState getState() {
        return Loader.instance().getLoaderState();
    }
}
