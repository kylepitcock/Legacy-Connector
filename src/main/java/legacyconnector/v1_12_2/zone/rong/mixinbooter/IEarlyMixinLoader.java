package legacyconnector.v1_12_2.zone.rong.mixinbooter;

import java.util.List;

public interface IEarlyMixinLoader {
    List<String> getMixinConfigs();

    default boolean shouldMixinConfigQueue(Context context) {
        return shouldMixinConfigQueue(context.mixinConfig());
    }

    default boolean shouldMixinConfigQueue(String config) {
        return true;
    }

    default void onMixinConfigQueued(Context context) {
        onMixinConfigQueued(context.mixinConfig());
    }

    default void onMixinConfigQueued(String config) {
        // Optional notification for loaders that need to react to a queued config.
    }
}
