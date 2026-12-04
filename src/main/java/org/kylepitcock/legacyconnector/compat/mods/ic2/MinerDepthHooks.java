package org.kylepitcock.legacyconnector.compat.mods.ic2;

/** MOD-SPECIFIC FIX (IndustrialCraft 2): see the loader's {@code Ic2MinerDepth}, whose rewritten miner calls this. */
public final class MinerDepthHooks {
    private MinerDepthHooks() {}

    /** The saved target height: {@code -1} was "no target" before the miner could go below y=0. */
    public static int loadedTarget(int saved) {
        return saved == -1 ? Short.MIN_VALUE : saved;
    }
}
