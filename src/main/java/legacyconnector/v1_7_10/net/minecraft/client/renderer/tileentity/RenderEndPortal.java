package legacyconnector.v1_7_10.net.minecraft.client.renderer.tileentity;

import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;

/** 1.7.10's end portal renderer (mods subclass it to draw their own portal surface): the modern game draws vanilla portals, so the base draws nothing. */
public class RenderEndPortal extends TileEntitySpecialRenderer {
    @Override
    public void renderTileEntityAt(TileEntity te, double x, double y, double z, float partialTicks) {
    }
}
