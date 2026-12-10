package org.kylepitcock.legacyconnector.v1_7_10.client;

import java.util.ArrayList;
import java.util.Map;
import legacyconnector.v1_7_10.net.minecraft.client.gui.ScaledResolution;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderGameOverlayEvent;
import legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The 1.7.10 HUD events: {@code ElementType.ALL} around the whole HUD and the per-element types around their vanilla GUI
 * layers; legacy overlays draw in the Post events through the emulated GL state.
 */
public final class HudEvents1710 {
    private static final Map<ResourceLocation, ElementType> LAYERS = Map.ofEntries(
            Map.entry(VanillaGuiLayers.CROSSHAIR, ElementType.CROSSHAIRS),
            Map.entry(VanillaGuiLayers.HOTBAR, ElementType.HOTBAR),
            Map.entry(VanillaGuiLayers.PLAYER_HEALTH, ElementType.HEALTH),
            Map.entry(VanillaGuiLayers.ARMOR_LEVEL, ElementType.ARMOR),
            Map.entry(VanillaGuiLayers.FOOD_LEVEL, ElementType.FOOD),
            Map.entry(VanillaGuiLayers.AIR_LEVEL, ElementType.AIR),
            Map.entry(VanillaGuiLayers.EXPERIENCE_BAR, ElementType.EXPERIENCE),
            Map.entry(VanillaGuiLayers.VEHICLE_HEALTH, ElementType.HEALTHMOUNT),
            Map.entry(VanillaGuiLayers.JUMP_METER, ElementType.JUMPBAR),
            Map.entry(VanillaGuiLayers.BOSS_OVERLAY, ElementType.BOSSHEALTH),
            Map.entry(VanillaGuiLayers.CHAT, ElementType.CHAT),
            Map.entry(VanillaGuiLayers.TAB_LIST, ElementType.PLAYER_LIST),
            Map.entry(VanillaGuiLayers.DEBUG_OVERLAY, ElementType.DEBUG),
            Map.entry(VanillaGuiLayers.CAMERA_OVERLAYS, ElementType.HELMET));

    private HudEvents1710() {}

    private static final Map<String, Integer> HUD_FAILURES = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean renderTickEndPosted;

    public static void register() {
        registerLayers();
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOW, (net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) -> {
            renderTickEndPosted = false;
            org.kylepitcock.legacyconnector.v1_7_10.bridge.EventBridge1710.renderTickStart(
                    e.getPartialTick().getGameTimeDeltaPartialTick(false));
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Pre e) -> {
            // GuiIngameForge started every frame with the rows above the hotbar at 39; handlers that draw their own rows add to them.
            legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.left_height = 39;
            legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.right_height = 39;
            if (wants(RenderGameOverlayEvent.Pre.class)) post(e.getGuiGraphics(), e.getPartialTick().getGameTimeDeltaPartialTick(false), ElementType.ALL, false);
        });
        // 1.7.10 posted RenderTickEvent END and the ALL overlay after the whole HUD: lowest priority and a raised depth keep legacy
        // overlays (ChromatiCraft's progress cards, Thaumcraft's warp text) above the HUD of modern mods (minimaps draw at a raised z).
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (RenderGuiEvent.Post e) -> {
            e.getGuiGraphics().pose().pushPose();
            e.getGuiGraphics().pose().translate(0, 0, LEGACY_OVERLAY_Z);
            try {
                postEnd(e);
            } finally {
                e.getGuiGraphics().pose().popPose();
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> {
            if (!renderTickEndPosted) {
                renderTickEndPosted = true;
                org.kylepitcock.legacyconnector.v1_7_10.bridge.EventBridge1710.renderTickEndNoGui(
                        e.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
        });
    }

    /** Depth of the legacy end-of-HUD overlays: above modern HUD layers (minimaps translate to 100-300), below screens (which clear depth). */
    private static final float LEGACY_OVERLAY_Z = 400.0F;

    private static void postEnd(RenderGuiEvent.Post e) {
        {
            renderTickEndPosted = true;
            org.kylepitcock.legacyconnector.v1_7_10.bridge.EventBridge1710.renderTick(legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.TickEvent.Phase.END,
                    e.getPartialTick().getGameTimeDeltaPartialTick(false), e.getGuiGraphics());
            float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
            if (wants(RenderGameOverlayEvent.Text.class)) post(e.getGuiGraphics(), partial, ElementType.TEXT, false);
            if (wants(RenderGameOverlayEvent.Post.class)) post(e.getGuiGraphics(), partial, ElementType.ALL, true);
        }
    }

    /**
     * A Pre listener may leave the GL matrix pushed and moved until its Post call: the element is drawn through it (Advanced Lightsabers raises
     * the experience bar by 6 to put its force bar under it). The legacy matrix ends with the event here, so the move is carried over to the
     * modern layer's pose and taken back when the layer is done.
     */
    private static org.joml.Matrix4f preTransform;
    /** The move of the experience element, also for the level number (a layer of its own now). */
    private static org.joml.Matrix4f experienceTransform;
    private static ResourceLocation transformed;

    private static void registerLayers() {
        // lowest priority: a layer another listener cancels gets no Post, which would leave the pose pushed
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (RenderGuiLayerEvent.Pre e) -> {
            ElementType type = LAYERS.get(e.getName());
            org.joml.Matrix4f move = null;
            if (type != null && wants(RenderGameOverlayEvent.Pre.class) && drawnForMode(type)) {
                preTransform = null;
                if (post(e.getGuiGraphics(), e.getPartialTick().getGameTimeDeltaPartialTick(false), type, false)) {
                    e.setCanceled(true);
                    return;
                }
                move = preTransform;
                if (type == ElementType.EXPERIENCE) experienceTransform = move;
            } else if (VanillaGuiLayers.EXPERIENCE_LEVEL.equals(e.getName())) {
                move = experienceTransform;
            }
            if (move != null) {
                e.getGuiGraphics().pose().pushPose();
                e.getGuiGraphics().pose().mulPose(move);
                transformed = e.getName();
            }
        });
        NeoForge.EVENT_BUS.addListener((RenderGuiLayerEvent.Post e) -> {
            if (e.getName().equals(transformed)) {
                e.getGuiGraphics().pose().popPose();
                transformed = null;
            }
            ElementType type = LAYERS.get(e.getName());
            if (type != null && drawnForMode(type)) advanceStack(type);
            if (type != null && wants(RenderGameOverlayEvent.Post.class) && drawnForMode(type)) post(e.getGuiGraphics(), e.getPartialTick().getGameTimeDeltaPartialTick(false), type, true);
        });
    }

    /**
     * GuiIngameForge raised {@code left_height}/{@code right_height} by the room each status row took before it posted that
     * row's Post event, and overlays stacked their own rows above the vanilla ones from them (Fisk's Heroes' armour protection
     * bar, Tinkers' Construct's hearts). The modern layers do not track it, so the rows are counted here.
     */
    private static void advanceStack(ElementType type) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        switch (type) {
            case HEALTH -> {
                float max = player.getMaxHealth();
                float absorb = player.getAbsorptionAmount();
                int rows = (int) Math.ceil((max + absorb) / 2.0F / 10.0F);
                int rowHeight = Math.max(10 - (rows - 2), 3);
                legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.left_height += rows * rowHeight;
                if (rowHeight != 10) legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.left_height += 10 - rowHeight;
            }
            case ARMOR -> legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.left_height += 10;
            case FOOD -> legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.right_height += 10;
            case AIR -> {
                if (player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply()) {
                    legacyconnector.v1_7_10.net.minecraftforge.client.GuiIngameForge.right_height += 10;
                }
            }
            default -> {
            }
        }
    }

    /**
     * 1.7.10's GuiIngameForge only posted the survival elements (health, armour, food, air) when the HUD was drawn for the
     * game mode, and the experience bar in survival and adventure. The modern layers run in every mode and skip their drawing
     * themselves, so without this a handler that replaces the hearts (Tinkers' Construct) draws them in creative.
     */
    private static boolean drawnForMode(ElementType type) {
        var gameMode = Minecraft.getInstance().gameMode;
        if (gameMode == null) return true;
        return switch (type) {
            case HEALTH, ARMOR, FOOD, AIR -> gameMode.canHurtPlayer();
            case EXPERIENCE -> gameMode.hasExperience();
            default -> true;
        };
    }

    /**
     * Whether a legacy listener receives events of this kind (the bus counts listeners of superclasses, RenderGameOverlayEvent
     * itself, too): an overlay kind nobody listens to is neither built nor posted, each frame and HUD element.
     */
    private static boolean wants(Class<? extends RenderGameOverlayEvent> kind) {
        return MinecraftForge.EVENT_BUS.mcc$hasListeners(kind);
    }

    /** Posts one overlay event; returns whether a Pre listener cancelled it. */
    private static boolean post(GuiGraphics graphics, float partial, ElementType type, boolean after) {
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        int mouseX = (int) (mc.mouseHandler.xpos() * window.getGuiScaledWidth() / Math.max(1, window.getScreenWidth()));
        int mouseY = (int) (mc.mouseHandler.ypos() * window.getGuiScaledHeight() / Math.max(1, window.getScreenHeight()));
        RenderGameOverlayEvent root = new RenderGameOverlayEvent(partial, new ScaledResolution(legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft(),
                window.getWidth(), window.getHeight()), mouseX, mouseY);
        RenderContext.beginGui(graphics);
        try {
            if (type == ElementType.TEXT && !after) {
                return MinecraftForge.EVENT_BUS.post(new RenderGameOverlayEvent.Text(root, new ArrayList<>(), new ArrayList<>()));
            }
            if (after) {
                MinecraftForge.EVENT_BUS.post(new RenderGameOverlayEvent.Post(root, type));
                return false;
            }
            org.joml.Matrix4f start = new org.joml.Matrix4f(graphics.pose().last().pose());
            boolean canceled = MinecraftForge.EVENT_BUS.post(new RenderGameOverlayEvent.Pre(root, type));
            org.joml.Matrix4f now = RenderContext.pose().last().pose();
            if (!canceled && type != ElementType.ALL && !start.equals(now, 1.0e-4f)) preTransform = start.invert().mul(now);
            return canceled;
        } catch (RuntimeException | LinkageError ex) {
            if (HUD_FAILURES.merge(ex.toString(), 1, Integer::sum) == 1) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Hud").warn("A HUD overlay handler failed (reported once per kind of failure): {}", ex.toString());
            }
            return false;
        } finally {
            RenderContext.end();
        }
    }
}
