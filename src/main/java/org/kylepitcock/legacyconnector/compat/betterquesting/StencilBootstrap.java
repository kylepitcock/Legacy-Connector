package org.kylepitcock.legacyconnector.compat.betterquesting;

import net.minecraft.client.Minecraft;
import org.kylepitcock.legacyconnector.core.flags.Flags;

/** BetterQuesting requests a synchronous stencil buffer during the legacy registration phase. */
public final class StencilBootstrap {
    private StencilBootstrap() {}

    public static void prepare(Minecraft minecraft) {
        boolean present = java.util.Arrays.stream(Flags.PRESENT_LEGACY_MODS.get("").split(","))
                .anyMatch(id -> id.equalsIgnoreCase("betterquesting"));
        if (!present) return;
        try {
            var target = minecraft.getMainRenderTarget();
            if (target != null && !target.isStencilEnabled()) target.enableStencil();
            if (target != null && target.isStencilEnabled())
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Framebuffer")
                        .info("Prepared the legacy quest GUI stencil buffer");
        } catch (ThreadDeath | VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Framebuffer")
                    .warn("Could not prepare the legacy quest GUI stencil buffer", t);
        }
    }
}
