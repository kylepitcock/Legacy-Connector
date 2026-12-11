package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureManager;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext;

/** Item rendering through the modern item renderer, into the active render context. */
public class RenderItem extends Render {
    public boolean renderWithColor = true;
    public float zLevel;
    public static boolean renderInFrame;

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof EntityItem item) doRender(item, x, y, z, yaw, partialTicks);
    }

    public void doRender(EntityItem entity, double x, double y, double z, float yaw, float partialTicks) {
        mcc$renderItem(entity, x, y, z, partialTicks, false);
    }

    public void mcc$renderIngredientPreview(EntityItem entity, double x, double y, double z, float yaw, float partialTicks) {
        mcc$renderItem(entity, x, y, z, partialTicks, true);
    }

    private void mcc$renderItem(EntityItem entity, double x, double y, double z, float partialTicks, boolean preview) {
        ItemStack stack = entity.getEntityItem();
        var pose = RenderContext.pose();
        if (stack == null || pose == null) return;
        var modern = stack.mcc$modern();
        if (modern.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var renderer = mc.getItemRenderer();
        var model = renderer.getModel(modern, (net.minecraft.world.level.Level) (Object) mc.level, null, 0);
        pose.pushPose();
        try {
            pose.translate(x, y, z);
            if (!renderInFrame && shouldBob()) pose.translate(0, Math.sin(((entity.mcc$entity == null ? 0 : entity.mcc$entity.tickCount) + partialTicks) / 10.0F) * 0.1F + 0.1F, 0);
            if (preview && !model.isGui3d()) pose.mulPose(mc.gameRenderer.getMainCamera().rotation());
            // The GROUND transform supplies the dropped size for both items and blocks.
            renderer.render(modern, ItemDisplayContext.GROUND, false, pose, RenderContext.buffers(), RenderContext.light(), RenderContext.overlay(), model);
        } finally {
            pose.popPose();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }

    public void renderItemIntoGUI(FontRenderer font, TextureManager tm, ItemStack stack, int x, int y) {
        raised(() -> drawInGui(stack, x, y, renderWithColor, zLevel));
    }

    /** A GUI drew its slot items at {@code zLevel} 100; anything it raised above that (the stack on the mouse: 200) goes in front of them. */
    private void raised(Runnable draw) {
        var gui = RenderContext.gui();
        float lift = zLevel - 100.0F;
        if (gui == null || lift <= 0.0F) {
            draw.run();
            return;
        }
        gui.pose().pushPose();
        try {
            gui.pose().translate(0.0F, 0.0F, lift);
            draw.run();
        } finally {
            gui.pose().popPose();
        }
    }

    /**
     * Draws a stack in the active screen. 1.7.10 set glColor to the item's colour first when drawing in colour, so the colour
     * left by earlier text does not tint it (Tinkers' manual drew its recipe items black after its black captions).
     */
    public static void drawInGui(ItemStack stack, int x, int y, boolean inColor) {
        drawInGui(stack, x, y, inColor, 0.0F);
    }

    private static void drawInGui(ItemStack stack, int x, int y, boolean inColor, float depth) {
        if (stack == null) return;
        if (inColor) RenderContext.color(1.0F, 1.0F, 1.0F, 1.0F);
        var gui = RenderContext.gui();
        if (gui != null) gui.renderItem(stack.mcc$displayStack(), x, y);
        else drawGuiIconInWorld(stack, x, y, depth);
    }

    /** Nesting of {@link #drawGuiIconInWorld}: an item renderer drawing its own stack this way must not recurse. */
    private static int mcc$worldIconDepth;

    /**
     * A GUI item drawn outside a screen: tile entity renderers scaled the matrix down to pixels and drew the slot icon flat onto a
     * block face (a cache block showing its contents, #293). The slot transform of a screen, applied to the current matrix; the model
     * is moved in front of the origin so a flattened block icon does not sink into the face.
     */
    private static void drawGuiIconInWorld(ItemStack stack, int x, int y, float depth) {
        var pose = RenderContext.pose();
        var buffers = RenderContext.buffers();
        if (pose == null || buffers == null || mcc$worldIconDepth > 1) return;
        var modern = stack.mcc$displayStack();
        if (modern.isEmpty()) return;
        pose.pushPose();
        mcc$worldIconDepth++;
        try {
            var minecraft = Minecraft.getInstance();
            var renderer = minecraft.getItemRenderer();
            var model = renderer.getModel(modern, (net.minecraft.world.level.Level) (Object) minecraft.level, null, 0);
            pose.translate(x + 8.0F, y + 8.0F, 8.5F + Math.max(0.0F, depth));
            pose.scale(16.0F, -16.0F, 16.0F);
            renderer.render(modern, ItemDisplayContext.GUI, false, pose, buffers, RenderContext.vertexLight(), RenderContext.overlay(), model);
        } finally {
            mcc$worldIconDepth--;
            pose.popPose();
        }
    }

    public void renderItemAndEffectIntoGUI(FontRenderer font, TextureManager tm, ItemStack stack, int x, int y) {
        renderItemIntoGUI(font, tm, stack, x, y);
    }

    public void renderItemOverlayIntoGUI(FontRenderer font, TextureManager tm, ItemStack stack, int x, int y) {
        var gui = RenderContext.gui();
        if (gui != null && stack != null) raised(() -> gui.renderItemDecorations(Minecraft.getInstance().font, stack.mcc$modern(), x, y));
    }

    public void renderItemOverlayIntoGUI(FontRenderer font, TextureManager tm, ItemStack stack, int x, int y, String text) {
        var gui = RenderContext.gui();
        if (gui != null && stack != null) raised(() -> gui.renderItemDecorations(Minecraft.getInstance().font, stack.mcc$modern(), x, y, text));
    }

    /** Forge hooks that custom renderers override. */
    public boolean shouldBob() {
        return true;
    }

    public boolean shouldSpreadItems() {
        return true;
    }

    public byte getMiniBlockCount(ItemStack stack, byte original) {
        return original;
    }

    public byte getMiniItemCount(ItemStack stack, byte original) {
        return original;
    }

    /** 1.6.4: how many copies of a dropped block are drawn for a stack (1 to 5, by its size). */
    public byte getMiniBlockCount(ItemStack stack) {
        int size = ItemStack.mcc$get$stackSize(stack);
        return (byte) (size > 40 ? 5 : size > 20 ? 4 : size > 5 ? 3 : size > 1 ? 2 : 1);
    }

    /** 1.6.4: how many copies of a dropped item are drawn for a stack (1 to 4, by its size). */
    public byte getMiniItemCount(ItemStack stack) {
        int size = ItemStack.mcc$get$stackSize(stack);
        return (byte) (size > 31 ? 4 : size > 15 ? 3 : size > 1 ? 2 : 1);
    }

    private static RenderItem mcc$instance;

    public static synchronized RenderItem getInstance() {
        if (mcc$instance == null) mcc$instance = new RenderItem();
        return mcc$instance;
    }

    public void renderIcon(int x, int y, legacyconnector.v1_7_10.net.minecraft.util.IIcon icon, int width, int height) {
        new legacyconnector.v1_7_10.net.minecraft.client.gui.Gui().drawTexturedModelRectFromIcon(x, y, icon, width, height);
    }

    /**
     * The enchantment glint over a GUI item at (x, y): a 20x20 quad (2 pixels of margin) in the modern glint render type,
     * which scrolls the glint texture and only touches pixels the item drew at this depth (1.7.10 drew it with depth EQUAL).
     */
    public void renderEffect(TextureManager manager, int x, int y) {
        var pose = RenderContext.pose();
        var buffers = RenderContext.buffers();
        if (pose == null || buffers == null) return;
        var vc = buffers.getBuffer(net.minecraft.client.renderer.RenderType.glint());
        var last = pose.last();
        float x0 = x - 2, y0 = y - 2, x1 = x0 + 20, y1 = y0 + 20;
        vc.addVertex(last, x0, y1, zLevel).setUv(0.0F, 1.0F);
        vc.addVertex(last, x1, y1, zLevel).setUv(1.0F, 1.0F);
        vc.addVertex(last, x1, y0, zLevel).setUv(1.0F, 0.0F);
        vc.addVertex(last, x0, y0, zLevel).setUv(0.0F, 0.0F);
    }

    public void renderItemIntoGUI(FontRenderer font, TextureManager tm, ItemStack stack, int x, int y, boolean renderEffect) {
        renderItemIntoGUI(font, tm, stack, x, y);
    }
}
