package legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.internal;

import java.util.Map;
import java.util.Objects;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side;

/** FML's per-mod record. Mods may replace its private checker while configuring their protocol. */
public class NetworkModHolder {
    private final ModContainer container;
    private volatile NetworkChecker checker;
    private record Acceptance(NetworkChecker checker, boolean client, boolean server) {}
    private volatile Acceptance vanilla = new Acceptance(null, true, true);

    public NetworkModHolder() {
        this(null);
    }

    public NetworkModHolder(ModContainer container) {
        this.container = container;
    }

    public NetworkModHolder(ModContainer container, NetworkChecker checker) {
        this(container);
        this.checker = Objects.requireNonNull(checker);
    }

    public abstract class NetworkChecker {
        public abstract boolean check(Map<String, String> remoteVersions, Side remoteSide);

        public String checkCompatible(Map<String, String> remoteVersions, Side remoteSide) {
            // Forge 14.23's base checker returns its description on true. Custom checkers may override both methods.
            return check(remoteVersions, remoteSide) ? toString() : null;
        }
    }

    public boolean check(Map<String, String> remoteVersions, Side remoteSide) {
        return checkCompatible(remoteVersions, remoteSide) == null;
    }

    public String checkCompatible(Map<String, String> remoteVersions, Side remoteSide) {
        NetworkChecker current = checker;
        // The connector's optional payloads can be absent unless a mod has installed an explicit compatibility check.
        return current == null ? null : current.checkCompatible(remoteVersions, remoteSide);
    }

    public boolean acceptsVanilla(Side remoteSide) {
        NetworkChecker current = checker;
        Acceptance cached = vanilla;
        if (cached.checker() != current) cached = test(current);
        return remoteSide == Side.CLIENT ? cached.client() : cached.server();
    }

    // Earlier connector builds exposed a boolean result. The linker discards it for Forge's original void call.
    public boolean testVanillaAcceptance() {
        Acceptance result = test(checker);
        return result.client() && result.server();
    }

    private Acceptance test(NetworkChecker current) {
        Acceptance result = new Acceptance(current,
                current == null || current.checkCompatible(Map.of(), Side.CLIENT) == null,
                current == null || current.checkCompatible(Map.of(), Side.SERVER) == null);
        vanilla = result;
        return result;
    }

    public ModContainer getContainer() {
        return container;
    }

    public boolean acceptVersion(String version) {
        return container == null || Objects.equals(container.getVersion(), version);
    }

    public String getRemoteVersion() {
        return "";
    }
}
