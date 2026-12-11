package org.kylepitcock.legacyconnector.v1_7_10.client;

import net.minecraft.world.entity.player.Player;

/**
 * The local player typed as its common {@code Player} base. The shim's client GUI classes (GuiScreen, GuiContainer, Minecraft) are also loaded on a dedicated
 * server: legacy mods answer {@code IGuiHandler.getGuiElement} with a client Gui there (RedPower 2 builds a GuiContainer just to take its Container). The bytecode
 * verifier loads the class of every value passed where a base type is expected, and {@code net.minecraft.client.player.LocalPlayer} may not be loaded on the server
 * dist, so those call sites must not see the {@code LocalPlayer} type; this class is only ever loaded and verified on the client.
 */
public final class ClientPlayers {
    private ClientPlayers() {}

    public static Player local() {
        return net.minecraft.client.Minecraft.getInstance().player;
    }
}
