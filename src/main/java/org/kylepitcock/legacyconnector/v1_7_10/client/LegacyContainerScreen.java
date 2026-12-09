package org.kylepitcock.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.client.Minecraft;
import legacyconnector.v1_7_10.net.minecraft.client.gui.GuiButton;
import legacyconnector.v1_7_10.net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.kylepitcock.legacyconnector.v1_7_10.gui.LegacyMenu;

/**
 * Hosts a legacy {@link GuiContainer}. Modern code draws slots and items and handles clicking/dragging; the
 * legacy screen draws its background (usually one textured rect), foreground text and buttons.
 */
public class LegacyContainerScreen extends AbstractContainerScreen<LegacyMenu> {
    private final GuiContainer legacy;
    private final boolean customKeys;
    /** The legacy GUI overrides handleMouseClick: every slot click goes through it (it may send its own packet or rewrite the click). */
    private final boolean customSlotClick;
    /** The legacy GUI overrides the slot drawing (drawSlotInventory / func_146977_a; not a method that is merely named drawSlot): slots are drawn through it. */
    private final boolean customSlotDraw;
    /** The legacy GUI overrides the tooltip methods NEI added to GuiContainer. */
    private final boolean customTooltip, customItemTooltip;

    public LegacyContainerScreen(LegacyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.legacy = (GuiContainer) menu.clientGui();
        this.customSlotClick = legacy != null && ClientGui.overrides(legacy, "handleMouseClick",
                legacyconnector.v1_7_10.net.minecraft.inventory.Slot.class, int.class, int.class, int.class);
        Class<?> slotType = legacyconnector.v1_7_10.net.minecraft.inventory.Slot.class;
        this.customSlotDraw = legacy != null && (ClientGui.overrides(legacy, "drawSlotInventory", slotType)
                || ClientGui.overrides(legacy, "func_146977_a", slotType));
        this.customTooltip = legacy != null && ClientGui.overrides(legacy, "handleTooltip", int.class, int.class, java.util.List.class);
        this.customItemTooltip = legacy != null && ClientGui.overrides(legacy, "handleItemTooltip",
                legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class, int.class, int.class, java.util.List.class);
        this.customKeys = legacy != null && (ClientGui.overrides(legacy, "keyTyped", char.class, int.class) || ClientGui.overrides(legacy, "handleKeyboardInput"));
    }

    private boolean failed;

    public GuiContainer legacy() {
        return legacy;
    }

    @Override
    protected void init() {
        if (legacy != null) {
            imageWidth = legacy.mcc$xSize();
            imageHeight = legacy.mcc$ySize();
            legacy.mcc$hovered = () -> hoveredSlot instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls ? ls.legacy() : null;
        }
        super.init();
        if (legacy != null) {
            failed = !ScreenGuard.run(this, () -> {
                legacy.setWorldAndResolution(Minecraft.getMinecraft(), width, height);
                // a GUI that sets xSize/ySize in initGui (Mystcraft's writing desk: 409 wide, set in validate()) only has its real size
                // now; the modern origin was centred for the constructor's size, so the slots sat off the legacy elements
                if (imageWidth != legacy.mcc$xSize() || imageHeight != legacy.mcc$ySize()) {
                    imageWidth = legacy.mcc$xSize();
                    imageHeight = legacy.mcc$ySize();
                    leftPos = (width - imageWidth) / 2;
                    topPos = (height - imageHeight) / 2;
                }
                legacy.mcc$setOrigin(leftPos, topPos);
            });
        }
    }

    /** Legacy GUIs move their slots at run time (CoFH's tabs slide the augment slots in and out): the modern slot only copied the position at creation. */
    private void syncSlotPositions() {
        for (var slot : menu.slots) {
            if (slot instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls) {
                var l = ls.legacy();
                if (ls.x != l.xDisplayPosition) ls.x = l.xDisplayPosition;
                if (ls.y != l.yDisplayPosition) ls.y = l.yDisplayPosition;
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (legacy != null) {
            syncSlotPositions();
            java.util.List<legacyconnector.v1_7_10.net.minecraft.inventory.Slot> dragged = new java.util.ArrayList<>();
            for (var slot : quickCraftSlots) {
                if (slot instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls) dragged.add(ls.legacy());
            }
            legacy.mcc$setDragSplitting(isQuickCrafting, dragged);
        }
        sidePanels.begin(leftPos, imageWidth, width);
        // The slot tooltip waits until the legacy screen has drawn: its drawScreen draws on top of the slots (ProjectE's menus showed none).
        deferTooltip = legacy != null && !failed;
        try {
            super.render(graphics, mouseX, mouseY, partialTick);
        } finally {
            deferTooltip = false;
        }
        if (legacy == null || failed) {
            sidePanels.end();
            return;
        }
        legacyconnector.v1_7_10.net.minecraft.client.gui.GuiScreen.mcc$beginFrame();
        // Items and slot decorations sit at z 150-200 in the modern GUI, legacy GUIs had no depth: what the mod draws now goes in front.
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z);
        RenderContext.beginGui(graphics);
        try {
            // Runs the mod's own drawScreen override (CoFH draws its tooltips and gauge hovers there); the base draws the buttons.
            failed = !ScreenGuard.run(this, () -> legacy.drawScreen(mouseX, mouseY, partialTick));
        } finally {
            RenderContext.end();
            graphics.pose().popPose();
            sidePanels.end();
        }
        if (!failed && modTooltip(graphics, mouseX, mouseY)) return;
        renderTooltip(graphics, mouseX, mouseY);
    }

    private final SidePanels sidePanels = new SidePanels();

    /** What the legacy GUI drew beside its window in the last frame, as {x, y, width, height}. */
    public java.util.List<int[]> sidePanelAreas() {
        return sidePanels.areas();
    }

    private boolean tooltipFailed;

    /** NEI's tooltip order: the screen's own lines for the pointer, else the stack's tooltip as the screen changes it. True when drawn. */
    private boolean modTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (tooltipFailed || !(customTooltip || customItemTooltip)) return false;
        try {
            java.util.List<?> lines = customTooltip ? legacy.handleTooltip(mouseX, mouseY, new java.util.ArrayList<>()) : null;
            if ((lines == null || lines.isEmpty()) && customItemTooltip && menu.getCarried().isEmpty() && hoveredSlot != null && hoveredSlot.hasItem()) {
                var stack = hoveredSlot.getItem();
                java.util.List<String> plain = getTooltipFromContainerItem(stack).stream().map(Component::getString).toList();
                java.util.List<?> changed = legacy.handleItemTooltip(legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack),
                        mouseX, mouseY, new java.util.ArrayList<>(plain));
                // unchanged lines keep the modern tooltip, with its colours and images
                if (changed != null && !changed.equals(plain)) lines = changed;
            }
            if (lines == null || lines.isEmpty()) return false;
            graphics.renderComponentTooltip(font, lines.stream().<Component>map(line -> Component.literal(String.valueOf(line))).toList(), mouseX, mouseY);
            return true;
        } catch (RuntimeException | LinkageError e) {
            tooltipFailed = true;
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").warn("The tooltip of the legacy GUI {} failed", legacy.getClass().getName(), e);
            return false;
        }
    }

    private boolean deferTooltip;
    private static final float FOREGROUND_Z = 250.0F;

    /** A slot drawing of the legacy GUI failed: the slots are drawn the modern way from then on (the screen stays open). */
    private boolean slotDrawFailed;
    /** The modern slot being drawn through the legacy GUI (its base drawing hands a plain stack back to {@link #renderModernSlot}). */
    private net.minecraft.world.inventory.Slot drawingSlot;
    private GuiGraphics drawingGraphics;

    /**
     * 1.7.10 drew every slot through GuiContainer's slot drawing, which GUIs override to tint slots or swap the item renderer for one with
     * its own overlay (Applied Energistics: craftable terminal entries are stacks of size 0, drawn with "Craft"; a modern slot reads a
     * size-0 stack as empty and drew nothing, #359). Such a GUI gets its override called; the rest keep the modern drawing.
     */
    @Override
    protected void renderSlot(GuiGraphics graphics, net.minecraft.world.inventory.Slot slot) {
        if (!customSlotDraw || slotDrawFailed || failed || !(slot instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls)) {
            super.renderSlot(graphics, slot);
            return;
        }
        drawingSlot = slot;
        drawingGraphics = graphics;
        legacy.mcc$modernSlotDrawer = this::renderModernSlot;
        RenderContext.beginGui(graphics);
        try {
            legacy.mcc$drawSlot(ls.legacy());
        } catch (RuntimeException | LinkageError e) {
            slotDrawFailed = true;
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").warn("Slot drawing of the legacy GUI {} failed; drawing slots the modern way", legacy.getClass().getName(), e);
        } finally {
            RenderContext.end();
            legacy.mcc$modernSlotDrawer = null;
            drawingSlot = null;
            drawingGraphics = null;
        }
    }

    /** The modern drawing of a legacy slot (the base slot drawing of a GUI that overrides it, for stacks modern code can show). */
    private void renderModernSlot(legacyconnector.v1_7_10.net.minecraft.inventory.Slot legacySlot) {
        net.minecraft.world.inventory.Slot target = drawingSlot instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls && ls.legacy() == legacySlot ? drawingSlot : null;
        if (target == null) {
            for (var s : menu.slots) {
                if (s instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls && ls.legacy() == legacySlot) target = s;
            }
        }
        if (target != null && drawingGraphics != null) super.renderSlot(drawingGraphics, target);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int x, int y) {
        if (!deferTooltip) super.renderTooltip(graphics, x, y);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (legacy == null || failed) return;
        RenderContext.beginGui(graphics);
        try {
            failed = !ScreenGuard.run(this, () -> legacy.mcc$drawBackground(partialTick, mouseX, mouseY));
        } finally {
            RenderContext.end();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (legacy == null || failed) return;
        // The foreground layer (text, tooltips such as Forestry's) was drawn over the slots; modern items would hide it at z 0.
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, FOREGROUND_Z);
        RenderContext.beginGui(graphics);
        try {
            failed = !ScreenGuard.run(this, () -> legacy.mcc$drawForeground(mouseX, mouseY));
        } finally {
            RenderContext.end();
            graphics.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (legacy != null) syncSlotPositions();
        if (legacy != null && !failed) {
            boolean[] onButton = {false};
            failed = !ScreenGuard.run(this, () -> {
                // a plain hit test, never mousePressed: the legacy mouseClicked below calls that itself, and buttons may act in it
                // (asked twice per click, a toggle that sends a packet there toggled back at once)
                for (Object o : legacy.mcc$buttons()) {
                    GuiButton b = (GuiButton) o;
                    if (b.enabled && b.visible && x >= b.xPosition && y >= b.yPosition && x < b.xPosition + b.width && y < b.yPosition + b.height) onButton[0] = true;
                }
                // on a button the host never clicks a slot (see below)
                HostSlotClicks.during(menu.containerId, onButton[0] ? HostSlotClicks.none() : clickedSlot(x, y, button),
                        () -> legacy.mcc$mouseClicked((int) x, (int) y, button));
            });
            if (onButton[0]) return true;
        }
        return super.mouseClicked(x, y, button);
    }

    /** The slot id the host's own click at this position has: a slot's, -999 outside the window, else none. */
    private int clickedSlot(double x, double y, int button) {
        for (var slot : menu.slots) {
            if (slot.isActive() && isHovering(slot.x, slot.y, 16, 16, x, y)) return slot.index;
        }
        return hasClickedOutside(x, y, leftPos, topPos, button) ? -999 : HostSlotClicks.none();
    }

    /**
     * Modern slot clicks never reached a legacy GUI's handleMouseClick override, so a GUI that turns a click into its own packet (Applied Energistics'
     * terminals: taking an item out of the network) only ever got the plain container click (#359). Plain clicks (not drags) go through the override.
     */
    @Override
    protected void slotClicked(net.minecraft.world.inventory.Slot slot, int slotId, int button, net.minecraft.world.inventory.ClickType type) {
        if (customSlotClick && !failed && type.ordinal() <= net.minecraft.world.inventory.ClickType.THROW.ordinal()) {
            var legacySlot = slot instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacySlot ls ? ls.legacy() : null;
            failed = !ScreenGuard.run(this, () -> legacy.mcc$handleMouseClick(legacySlot, slotId, button, type.ordinal()));
            if (!failed) return;
        }
        super.slotClicked(slot, slotId, button, type);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (legacy != null && !failed) failed = !ScreenGuard.run(this, () -> HostSlotClicks.during(menu.containerId,
                clickedSlot(x, y, button), () -> legacy.mcc$mouseReleased((int) x, (int) y, button)));
        return super.mouseReleased(x, y, button);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (legacy != null && !failed) failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseMoved((int) x, (int) y));
        super.mouseMoved(x, y);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (legacy != null && !failed) failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseDragged((int) x, (int) y, button));
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (legacy != null && !failed) failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseScrolled((int) x, (int) y, scrollY));
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    private int pendingLegacyKey;

    /** GLFW keys that produce a character event (printable ASCII block and the keypad). */
    private static boolean isCharacterKey(int key) {
        return key >= 32 && key <= 96 || key >= 320 && key <= 335;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (customKeys && !failed) {
            int legacyKey = LegacyKeys.toLegacy(key);
            pendingLegacyKey = 0;
            if (legacyKey != 0 && legacyKey != 1 && isCharacterKey(key)) {
                // 1.7.10 delivered key and character in ONE keyTyped(char, key); modern splits them (keyPressed, then charTyped).
                // Deliver at charTyped with the real character, so the GUI's own text elements see 'e' before the inventory key
                // check does (a Ctrl chord has no char event: deliver now as the control character).
                boolean ctrl = (modifiers & 2) != 0 && (modifiers & 4) == 0;
                if (ctrl) {
                    char control = key >= 65 && key <= 90 ? (char) (key - 64) : '\0';
                    failed = !ScreenGuard.run(this, () -> legacy.mcc$keyTyped(control, legacyKey));
                } else {
                    pendingLegacyKey = legacyKey;
                }
                return true;
            }
            if (legacyKey != 0 && legacyKey != 1) {
                boolean[] textInput = {false};
                failed = !ScreenGuard.run(this, () -> textInput[0] = legacy.mcc$keyPressed(legacyKey));
                if (textInput[0]) return true;
                // the legacy GuiContainer.keyTyped decides whether the inventory key closes (a text field of the GUI's own keeps it)
                if (!failed && this.minecraft != null && this.minecraft.options.keyInventory.matches(key, scanCode)) return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (customKeys && !failed) {
            int legacyKey = pendingLegacyKey;
            pendingLegacyKey = 0;
            failed = !ScreenGuard.run(this, () -> legacy.mcc$keyTyped(c, legacyKey));
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (legacy != null && !failed) failed = !ScreenGuard.run(this, legacy::updateScreen);
    }

    @Override
    public void removed() {
        if (legacy != null && !failed) failed = !ScreenGuard.runQuiet(this, legacy::onGuiClosed);
        super.removed();
    }
}
