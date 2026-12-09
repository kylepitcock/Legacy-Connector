package org.kylepitcock.legacyconnector.core;

/** Opens the Realms screen for the legacy main menus. Outside the shim: a dedicated server must verify those without loading client screens. */
public final class RealmsMenu {
    private RealmsMenu() {}

    public static void open() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        mc.setScreen(new com.mojang.realmsclient.RealmsMainScreen(mc.screen));
    }
}
