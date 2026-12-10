package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelBiped;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/**
 * The player renderer. The modern game draws players itself; this object is what legacy render handlers receive in
 * {@code RenderPlayerEvent} so they can reach the player models ({@link #modelBipedMain} and the two armour models) and pose them.
 */
public class RenderPlayer extends RendererLivingEntity {
    private static final ResourceLocation STEVE = new ResourceLocation("textures/entity/steve.png");

    public ModelBiped modelBipedMain;
    public ModelBiped modelArmorChestplate;
    public ModelBiped modelArmor;

    public RenderPlayer() {
        super(new ModelBiped(0.0F), 0.5F);
        this.modelBipedMain = (ModelBiped) this.mainModel;
        this.modelArmorChestplate = new ModelBiped(1.0F);
        this.modelArmor = new ModelBiped(0.5F);
    }

    /**
     * Draws the player's right arm in the current pose, as item renderers that hold their item in first person expect
     * (Thaumcraft's Thaumometer): the modern player renderer's own arm, with the player's skin.
     */
    public void renderFirstPersonArm(EntityPlayer player) {
        var pose = org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.pose();
        if (pose == null || player == null || !(player.mcc$entity instanceof net.minecraft.client.player.AbstractClientPlayer modern)) return;
        if (net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(modern)
                instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer) {
            renderer.renderRightHand(pose, org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.buffers(),
                    org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.light(), modern);
        }
    }

    /** Name tag with a scoreboard line under it: 1.7.10's overload for players (the one mods override). */
    protected void renderOffsetLivingLabel(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, double x, double y, double z,
            String text, float scale, double distance) {
        super.renderOffsetLivingLabel(player, x, y, z, text, scale, distance);
    }

    @Override
    protected void renderOffsetLivingLabel(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, double x, double y, double z,
            String text, float scale, double distance) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) renderOffsetLivingLabel(p, x, y, z, text, scale, distance);
        else super.renderOffsetLivingLabel(entity, x, y, z, text, scale, distance);
    }

    public static boolean mcc$inRenderPlayerEvent;

    /**
     * Draws the player at (x, y, z) relative to the current matrix through this renderer's models ({@link #modelBipedMain} and the armour
     * models), with the player's own skin: what 1.7.10 mods call to draw a player or fake player somewhere (GUI previews, NPC and morph
     * renderers) and override to pose the models first. It runs the legacy model path rather than the modern PlayerRenderer so that a
     * subclass's changes to the models and its own texture and scale callbacks are honoured.
     */
    public void doRender(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, double x, double y, double z, float yaw,
            float partialTicks) {
        // 1.7.10 took the client player's eye-level posY back down to the feet here (0 for other players); mods drawing a
        // player into a GUI translate up by yOffset first (Galacticraft's extended inventory)
        double feet = y - player.yOffset;
        if (player.isSneaking() && !(player instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP)) feet -= 0.125;
        if (mcc$inRenderPlayerEvent) {
            super.doRender((legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase) player, x, feet, z, yaw, partialTicks);
            return;
        }
        boolean prev = mcc$inRenderPlayerEvent;
        mcc$inRenderPlayerEvent = true;
        try {
            var bus = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
            if (bus.mcc$hasListeners(legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Pre.class)) {
                if (bus.post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Pre(player, this, partialTicks, x, y, z))) {
                    return;
                }
            }
            super.doRender((legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase) player, x, feet, z, yaw, partialTicks);
            if (bus.mcc$hasListeners(legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Post.class)) {
                bus.post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Post(player, this, partialTicks, x, y, z));
            }
        } finally {
            mcc$inRenderPlayerEvent = prev;
        }
    }

    @Override
    public void doRender(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) doRender(p, x, y, z, yaw, partialTicks);
        else super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        // reached by legacy code drawing a player through the renderer table; routed like javac's bridge methods so overrides of the typed overload run
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) doRender(p, x, y, z, yaw, partialTicks);
        else super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    /** The player's position setup (a subclass moves the model here). */
    protected void renderLivingAt(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, double x, double y, double z) {
        super.renderLivingAt(player, x, y, z);
    }

    @Override
    protected void renderLivingAt(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, double x, double y, double z) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) renderLivingAt(p, x, y, z);
        else super.renderLivingAt(entity, x, y, z);
    }

    /** The cape, helmet and held item (the modern renderer's layers draw them; a subclass adds its own here). */
    protected void renderEquippedItems(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, float partialTicks) {
        super.renderEquippedItems(player, partialTicks);
    }

    @Override
    protected void renderEquippedItems(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) renderEquippedItems(p, partialTicks);
        else super.renderEquippedItems(entity, partialTicks);
    }

    protected ResourceLocation getEntityTexture(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player) {
        return player.getLocationSkin();
    }

    /**
     * The armour passes (0 helmet .. 3 boots): binds the worn piece's texture and shows the matching parts of the armour
     * model (leggings use the thinner one). 15 for an enchanted piece (1.7.10 drew the glint then), 1 otherwise, -1 for none.
     */
    protected int shouldRenderPass(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, int pass, float partialTicks) {
        legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack = player.inventory.armorItemInSlot(3 - pass);
        if (stack == null || !(stack.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemArmor)) return -1;
        bindTexture(RenderBiped.getArmorResource(player, stack, pass, null));
        ModelBiped model = pass == 2 ? modelArmor : modelArmorChestplate;
        model.bipedHead.showModel = pass == 0;
        model.bipedHeadwear.showModel = pass == 0;
        model.bipedBody.showModel = pass == 1 || pass == 2;
        model.bipedRightArm.showModel = pass == 1;
        model.bipedLeftArm.showModel = pass == 1;
        model.bipedRightLeg.showModel = pass == 2 || pass == 3;
        model.bipedLeftLeg.showModel = pass == 2 || pass == 3;
        model.onGround = mainModel.onGround;
        model.isRiding = mainModel.isRiding;
        model.isChild = mainModel.isChild;
        model.heldItemRight = modelBipedMain.heldItemRight;
        model.heldItemLeft = modelBipedMain.heldItemLeft;
        model.isSneak = modelBipedMain.isSneak;
        model.aimedBow = modelBipedMain.aimedBow;
        setRenderPassModel(model);
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColor3f(1.0F, 1.0F, 1.0F);
        return stack.isItemEnchanted() ? 15 : 1;
    }

    @Override
    protected int shouldRenderPass(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, int pass, float partialTicks) {
        return entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p ? shouldRenderPass(p, pass, partialTicks) : -1;
    }

    /** The second layer of an armour pass: the undyed overlay of dyed (leather) armour. */
    protected void func_82408_c(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, int pass, float partialTicks) {
        legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack = player.inventory.armorItemInSlot(3 - pass);
        if (stack != null && stack.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemArmor) {
            bindTexture(RenderBiped.getArmorResource(player, stack, pass, "overlay"));
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glColor3f(1.0F, 1.0F, 1.0F);
        }
    }

    @Override
    protected void func_82408_c(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, int pass, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) func_82408_c(p, pass, partialTicks);
    }

    /** Players are drawn at 15/16 of the model size. */
    protected void preRenderCallback(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, float partialTicks) {
        legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glScalef(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    protected void preRenderCallback(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) preRenderCallback(p, partialTicks);
    }

    /** A sleeping player lies along its bed; otherwise the living rotation (body yaw, death roll). */
    protected void rotateCorpse(legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer player, float age, float bodyYaw, float partialTicks) {
        var modern = player.mcc$entity instanceof net.minecraft.world.entity.LivingEntity l ? l : null;
        var bed = modern == null ? null : modern.getBedOrientation();
        if (player.isEntityAlive() && player.isPlayerSleeping() && bed != null) {
            float degrees = switch (bed) {
                case SOUTH -> 90.0F;
                case NORTH -> 270.0F;
                case EAST -> 180.0F;
                default -> 0.0F;
            };
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glRotatef(degrees, 0.0F, 1.0F, 0.0F);
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glRotatef(getDeathMaxRotation(player), 0.0F, 0.0F, 1.0F);
            legacyconnector.v1_7_10.org.lwjgl.opengl.GL11.glRotatef(270.0F, 0.0F, 1.0F, 0.0F);
        } else {
            super.rotateCorpse(player, age, bodyYaw, partialTicks);
        }
    }

    @Override
    protected void rotateCorpse(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, float age, float bodyYaw, float partialTicks) {
        if (entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p) rotateCorpse(p, age, bodyYaw, partialTicks);
        else super.rotateCorpse(entity, age, bodyYaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return entity instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.AbstractClientPlayer p ? getEntityTexture(p) : STEVE;
    }

    // Members125 batch 3

    /** 1.2.5 {@code renderSpecials(player, partialTicks)}: the cape, helmet and held item (1.3: {@code renderEquippedItems}). */
    public void renderSpecials(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, float partialTicks) {
        renderEquippedItems(player, partialTicks);
    }

    /** 1.2.5 {@code rotatePlayer(player, age, bodyYaw, partialTicks)} (1.3: {@code rotateCorpse}). */
    public void rotatePlayer(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, float age, float bodyYaw, float partialTicks) {
        rotateCorpse(player, age, bodyYaw, partialTicks);
    }

    /** 1.2.5 {@code renderPlayer(player, x, y, z, yaw, partialTicks)} (1.3: {@code doRender}). */
    public void renderPlayer(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, double x, double y, double z, float yaw, float partialTicks) {
        doRender(player, x, y, z, yaw, partialTicks);
    }

    /** 1.2.5 {@code renderPlayerSleep(player, x, y, z)}: moves the model to where the player lies in a bed (the bed offset is part of the modern pose). */
    public void renderPlayerSleep(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, double x, double y, double z) {
        renderLivingAt(player, x, y, z);
    }
}
