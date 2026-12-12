package org.kylepitcock.legacyconnector.v1_7_10.client;

import legacyconnector.v1_7_10.net.minecraft.client.Minecraft;
import legacyconnector.v1_7_10.net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.kylepitcock.legacyconnector.v1_7_10.gui.LegacyMenu;

/**
 * Hosts a legacy GUI that is a plain {@link GuiScreen} with a container of its own (Tinkers' Construct's {@code NewContainerGui}: a copy of
 * GuiContainer that draws its slots and handles its clicks itself, through {@code playerController.windowClick}). The server still opens a modern
 * menu for the container; this screen leaves everything to the legacy code and only forwards input, so slots are not drawn or clicked twice.
 * <p>
 * The one thing it adds, for a 1.4.7 (or 1.2.5) mod's copy (Forestry's), is what the host's own containers have and that copy never had:
 * dragging a held stack over slots to split it, and double-clicking to gather it. The pickup click the GUI sends with a stack on the mouse
 * waits for the button's release, which then sends it as it was, as a drag split, or as a collect.
 */
public class LegacyHostedScreen extends AbstractContainerScreen<LegacyMenu> {
    private final GuiScreen legacy;
    private boolean failed;
    private final boolean addSlotGestures;
    /** The click waiting for the release, or null. */
    private HostSlotClicks.Held held;
    private boolean heldIsDoubleClick;
    /** The slots the held stack has been dragged over, the clicked one first. */
    private final java.util.Set<net.minecraft.world.inventory.Slot> draggedOver = new java.util.LinkedHashSet<>();
    private int lastClickSlot = -1;
    private long lastClickTime;
    private static final long DOUBLE_CLICK_MILLIS = 250;

    public LegacyHostedScreen(LegacyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.legacy = (GuiScreen) menu.clientGui();
        this.addSlotGestures = LegacyMenu.isPreDragEraClass(legacy.getClass());
    }

    /** The container a screen keeps in its own field (not a GuiContainer's {@code inventorySlots}), or null. */
    public static legacyconnector.v1_7_10.net.minecraft.inventory.Container containerOf(GuiScreen screen) {
        for (Class<?> c = screen.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())
                        || !legacyconnector.v1_7_10.net.minecraft.inventory.Container.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object value = f.get(screen);
                    if (value instanceof legacyconnector.v1_7_10.net.minecraft.inventory.Container container) return container;
                } catch (ReflectiveOperationException | RuntimeException e) {
                    // the next field
                }
            }
        }
        return null;
    }

    @Override
    protected void init() {
        super.init();
        failed = !ScreenGuard.run(this, () -> legacy.setWorldAndResolution(Minecraft.getMinecraft(), width, height));
        // the copy of GuiContainer keeps its own size under the same field names: recipe viewers place their panels around it
        int w = ownSize("xSize"), h = ownSize("ySize");
        if (w > 0 && h > 0) {
            imageWidth = w;
            imageHeight = h;
            leftPos = (width - w) / 2;
            topPos = (height - h) / 2;
        }
    }

    /** The value of the screen's own int field of that name, or 0. */
    private int ownSize(String name) {
        for (Class<?> c = legacy.getClass(); c != null && c != GuiScreen.class; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(name);
                if (f.getType() != int.class || java.lang.reflect.Modifier.isStatic(f.getModifiers())) return 0;
                f.setAccessible(true);
                return f.getInt(legacy);
            } catch (NoSuchFieldException e) {
                // the superclass
            } catch (ReflectiveOperationException | RuntimeException e) {
                return 0;
            }
        }
        return 0;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (failed) {
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        GuiScreen.mcc$beginFrame();
        RenderContext.beginGui(graphics);
        RenderContext.mcc$beginScreenDepth(); // 1.7.10's screen depth state: cleared depth, depth test on
        sidePanels.begin(leftPos, imageWidth, width);
        // the legacy GUI draws the stack on the mouse with its full count: during a drag split it shows what stays in hand (63 dragged over
        // five slots showed 63, not 3). The container's stack is swapped for the remainder for the length of the draw.
        net.minecraft.world.item.ItemStack realCarried = menu.getCarried();
        boolean swapped = false;
        if (held != null && draggedOver.size() > 1 && !realCarried.isEmpty()) {
            menu.setCarried(realCarried.copyWithCount(dragRemainder(realCarried)));
            swapped = true;
        }
        try {
            failed = !ScreenGuard.run(this, () -> legacy.drawScreen(mouseX, mouseY, partialTick));
        } finally {
            if (swapped) menu.setCarried(realCarried);
            sidePanels.end();
            RenderContext.end();
            com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        }
        // what AbstractContainerScreen.render does besides drawing: the slot under the mouse (recipe viewers look it up) and the container
        // screen events, which JEI draws its panels from (it was missing in Forestry's own container screens, #382)
        hoveredSlot = null;
        for (var slot : menu.slots) {
            if (slot.isActive() && isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)) hoveredSlot = slot;
        }
        // the legacy GUI draws its own slots and knows nothing of the drag: show what each slot will hold, as the modern screen does
        if (held != null && draggedOver.size() > 1) renderDragSplit(graphics);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Background(this, graphics, mouseX, mouseY));
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0.0F);
        try {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground(this, graphics, mouseX, mouseY));
        } finally {
            graphics.pose().popPose();
        }
    }

    private final SidePanels sidePanels = new SidePanels();

    /** What the legacy GUI drew beside its window (Forestry's ledgers) in the last frame, as {x, y, width, height}. */
    public java.util.List<int[]> sidePanelAreas() {
        return sidePanels.areas();
    }

    /** What stays in hand while the held stack is dragged over the slots (the modern screen's quickCraftingRemainder). */
    private int dragRemainder(net.minecraft.world.item.ItemStack carried) {
        if (held.button() == 2) return carried.getMaxStackSize();
        int remainder = carried.getCount();
        int place = net.minecraft.world.inventory.AbstractContainerMenu.getQuickCraftPlaceCount(draggedOver, held.button(), carried);
        for (var slot : draggedOver) {
            int have = slot.getItem().isEmpty() ? 0 : slot.getItem().getCount();
            int max = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
            remainder -= Math.min(place + have, max) - have;
        }
        return Math.max(remainder, 0);
    }

    /** The slots of a drag split: highlighted, each with the item and the count it gets when the button is released. */
    private void renderDragSplit(GuiGraphics graphics) {
        var carried = menu.getCarried();
        if (carried.isEmpty()) return;
        graphics.pose().pushPose();
        // above the slot items the legacy GUI drew (items at 150, their counts at 200) but below the stack on the mouse, which the legacy
        // GUI draws raised (itemRender.zLevel 200: item at 250), so the stack in hand stays in front of the slots it is split over
        graphics.pose().translate(0.0F, 0.0F, 30.0F);
        for (var slot : draggedOver) {
            int x = leftPos + slot.x, y = topPos + slot.y;
            int max = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
            int count = net.minecraft.world.inventory.AbstractContainerMenu.getQuickCraftPlaceCount(draggedOver, held.button(), carried)
                    + slot.getItem().getCount();
            graphics.fill(x, y, x + 16, y + 16, 0x80FFFFFF);
            var shown = carried.copyWithCount(Math.min(count, max));
            graphics.renderItem(shown, x, y);
            graphics.renderItemDecorations(font, shown, x, y, count > max ? net.minecraft.ChatFormatting.YELLOW.toString() + max : null);
        }
        graphics.pose().popPose();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // the legacy drawScreen draws the background, the slots and the labels
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (failed) return super.mouseClicked(x, y, button);
        Runnable dispatch = () -> failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseClicked((int) x, (int) y, button));
        if (!addSlotGestures) {
            dispatch.run();
            return true;
        }
        if (held != null) release(); // a second button pressed during a drag
        if (menu.getCarried().isEmpty()) {
            dispatch.run();
            var slot = slotAt(x, y);
            rememberClick(button == 0 && slot != null ? slot.index : -1);
            return true;
        }
        HostSlotClicks.Held click = HostSlotClicks.holdPickup(menu.containerId, dispatch);
        if (click == null || click.slot() >= menu.slots.size()) return true;
        held = click;
        heldIsDoubleClick = click.button() == 0 && click.slot() == lastClickSlot
                && net.minecraft.Util.getMillis() - lastClickTime < DOUBLE_CLICK_MILLIS;
        rememberClick(click.button() == 0 ? click.slot() : -1);
        draggedOver.clear();
        addDragged(menu.getSlot(click.slot()));
        return true;
    }

    private void rememberClick(int slot) {
        lastClickSlot = slot;
        lastClickTime = net.minecraft.Util.getMillis();
    }

    private net.minecraft.world.inventory.Slot slotAt(double x, double y) {
        for (var slot : menu.slots) {
            if (slot.isActive() && isHovering(slot.x, slot.y, 16, 16, x, y)) return slot;
        }
        return null;
    }

    /** The conditions of the modern screen's drag: the slot takes the held item, and there is one left for it. */
    private void addDragged(net.minecraft.world.inventory.Slot slot) {
        var carried = menu.getCarried();
        if (carried.getCount() > draggedOver.size() && net.minecraft.world.inventory.AbstractContainerMenu.canItemQuickReplace(slot, carried, true)
                && slot.mayPlace(carried) && menu.canDragTo(slot)) draggedOver.add(slot);
    }

    /** Sends the held click: as a drag split over several slots, as a collect after a double click, else unchanged. */
    private void release() {
        HostSlotClicks.Held click = held;
        held = null;
        if (draggedOver.size() > 1) {
            int kind = click.button();
            send(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(0, kind), net.minecraft.world.inventory.ClickType.QUICK_CRAFT);
            for (var slot : draggedOver) {
                send(slot.index, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(1, kind), net.minecraft.world.inventory.ClickType.QUICK_CRAFT);
            }
            send(-999, net.minecraft.world.inventory.AbstractContainerMenu.getQuickcraftMask(2, kind), net.minecraft.world.inventory.ClickType.QUICK_CRAFT);
            lastClickSlot = -1;
        } else if (heldIsDoubleClick) {
            send(click.slot(), 0, net.minecraft.world.inventory.ClickType.PICKUP_ALL);
            lastClickSlot = -1;
        } else {
            send(click.slot(), click.button(), net.minecraft.world.inventory.ClickType.PICKUP);
        }
        draggedOver.clear();
    }

    private void send(int slot, int button, net.minecraft.world.inventory.ClickType type) {
        if (minecraft != null && minecraft.gameMode != null && minecraft.player != null) {
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slot, button, type, minecraft.player);
        }
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (held != null && held.button() == button) release();
        if (failed) return super.mouseReleased(x, y, button);
        failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseReleased((int) x, (int) y, button));
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (held != null && held.button() == button) {
            var slot = slotAt(x, y);
            if (slot != null) addDragged(slot);
        }
        if (failed) return super.mouseDragged(x, y, button, dx, dy);
        failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseDragged((int) x, (int) y, button));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!failed) failed = !ScreenGuard.run(this, () -> legacy.mcc$mouseScrolled((int) x, (int) y, scrollY));
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scanCode, int modifiers) {
        int legacyKey = LegacyKeys.toLegacy(key);
        if (legacyKey != 0 && !failed) failed = !ScreenGuard.run(this, () -> legacy.mcc$keyReleased(legacyKey));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (failed) return super.keyPressed(key, scanCode, modifiers);
        int legacyKey = LegacyKeys.toLegacy(key);
        if (legacyKey != 0) failed = !ScreenGuard.run(this, () -> legacy.mcc$keyTyped('\0', legacyKey));
        // the base GuiScreen.keyTyped closes on escape through displayGuiScreen(null), which would leave the container open on the server
        if (key == 256 && minecraft != null && minecraft.screen == this) onClose();
        return true;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!failed) failed = !ScreenGuard.run(this, () -> legacy.mcc$keyTyped(c, 0));
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!failed) failed = !ScreenGuard.run(this, legacy::updateScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return legacy.doesGuiPauseGame();
    }

    @Override
    public void removed() {
        if (!failed) failed = !ScreenGuard.runQuiet(this, legacy::onGuiClosed);
        super.removed();
    }
}
