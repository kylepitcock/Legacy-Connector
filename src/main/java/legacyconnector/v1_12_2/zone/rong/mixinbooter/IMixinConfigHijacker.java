package legacyconnector.v1_12_2.zone.rong.mixinbooter;

import java.util.Set;

public interface IMixinConfigHijacker {
    Set<String> getHijackedMixinConfigs();

    default Set<String> getHijackedMixinConfigs(Context context) {
        return getHijackedMixinConfigs();
    }
}
