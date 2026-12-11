package legacyconnector.v1_7_10.net.minecraft.entity.player;

import com.mojang.authlib.GameProfile;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates;
import legacyconnector.v1_7_10.net.minecraft.util.FoodStats;
import legacyconnector.v1_7_10.net.minecraft.util.IChatComponent;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.GuiBridge;

public abstract class EntityPlayer extends EntityLivingBase implements legacyconnector.v1_7_10.cpw.mods.fml.common.network.Player {
    /** Phantom: redirected to {@link #mcc$get$eyeHeight}/{@link #mcc$set$eyeHeight} (Forge's field; mods change it, Thermal Dynamics' ducts). */
    @Deprecated
    public float eyeHeight;
    /** An eye height a mod set through {@link #eyeHeight}, or NaN for the default. */
    protected float mcc$eyeHeightOverride = Float.NaN;

    public static float mcc$get$eyeHeight(EntityPlayer p) {
        return p.getEyeHeight();
    }

    public static void mcc$set$eyeHeight(EntityPlayer p, float v) {
        p.mcc$eyeHeightOverride = v;
        // The modern player takes the camera height from its dimensions. 1.7.10's field counts from the player's default (0.12 standing, set by
        // mods as default + change, Fisk's Heroes: (scale - 1) * 1.62 + getDefaultEyeHeight()); the modern height above the feet is 1.62 + that change.
        if (p.mcc$entity != null && !Float.isNaN(v)) {
            org.kylepitcock.legacyconnector.v1_7_10.entity.EntitySizes1710.setEyeHeight(p.mcc$entity, 1.62F + (v - p.getDefaultEyeHeight()));
        }
    }

    @Override
    public float getEyeHeight() {
        return Float.isNaN(mcc$eyeHeightOverride) ? super.getEyeHeight() : mcc$eyeHeightOverride;
    }
    /** The outcome of trying to sleep in a bed. */
    public enum EnumStatus {
        OK, NOT_POSSIBLE_HERE, NOT_POSSIBLE_NOW, TOO_FAR_AWAY, OTHER_PROBLEM, NOT_SAFE
    }

    public final InventoryPlayer inventory;
    public final PlayerCapabilities capabilities;
    /** Phantom: the legacy container behind the open menu (null for modern menus). */
    @Deprecated
    public legacyconnector.v1_7_10.net.minecraft.inventory.Container openContainer;
    /** The container a fake player was given by {@code openContainer = ...} (no menu hosts it). */
    public legacyconnector.v1_7_10.net.minecraft.inventory.Container mcc$unhostedContainer;
    /** Phantom: the container of the player's own inventory (redirected to {@code mcc$get$inventoryContainer}). */
    @Deprecated
    public legacyconnector.v1_7_10.net.minecraft.inventory.Container inventoryContainer;
    private legacyconnector.v1_7_10.net.minecraft.inventory.Container mcc$inventoryContainer;
    /** Phantom field {@code xpCooldown}: ticks before the player may pick up another orb. Backed by the modern {@code takeXpDelay}, which the game
     *  counts down every tick (a side-storage field would never decrease, so Thaumcraft vis orbs worked once). */
    @Deprecated
    public int xpCooldown;
    @Deprecated
    public int experienceLevel;
    @Deprecated
    public int experienceTotal;
    @Deprecated
    public float experience;
    private final FoodStats mcc$food;
    private ItemStack mcc$itemInUse;

    protected EntityPlayer(Player modern) {
        super(modern);
        this.inventory = new InventoryPlayer(this);
        this.capabilities = new PlayerCapabilities(modern);
        this.mcc$food = new FoodStats(modern.getFoodData());
    }

    /**
     * A player a mod subclasses directly as a stand-in actor ({@code new DummyChocolate(world, profile)} in Chocolate Quest,
     * which breaks blocks and fires events as a player): backed by NeoForge's fake player of that profile.
     */
    public EntityPlayer(World world, GameProfile profile) {
        this(mcc$fakeFor(world, profile));
    }

    private static Player mcc$fakeFor(World world, GameProfile profile) {
        if (world != null && world.mcc$fullLevel() instanceof net.minecraft.server.level.ServerLevel s) {
            return net.neoforged.neoforge.common.util.FakePlayerFactory.get(s, profile);
        }
        // A client level has no fake players: use the integrated server's overworld when there is one.
        net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) return net.neoforged.neoforge.common.util.FakePlayerFactory.get(server.overworld(), profile);
        throw new IllegalStateException("Cannot create a stand-in player without a server");
    }

    public Player mcc$player() {
        return (Player) mcc$entity;
    }

    public static legacyconnector.v1_7_10.net.minecraft.inventory.Container mcc$get$inventoryContainer(EntityPlayer p) {
        if (p.mcc$inventoryContainer == null) {
            p.mcc$inventoryContainer = new legacyconnector.v1_7_10.net.minecraft.inventory.ContainerPlayer(p.inventory, !p.mcc$player().level().isClientSide(), p);
        }
        return p.mcc$inventoryContainer;
    }

    public static legacyconnector.v1_7_10.net.minecraft.inventory.Container mcc$get$openContainer(EntityPlayer p) {
        // As 1.7.10: with nothing open (or a menu legacy code knows nothing about) it is the player's own container, never null.
        if (p.mcc$player().containerMenu instanceof org.kylepitcock.legacyconnector.v1_7_10.gui.LegacyMenu m) return m.legacy();
        // A player that cannot host a menu (a fake player) keeps the container the mod assigned, as the 1.7.10 field did.
        if (p.mcc$unhostedContainer != null) return p.mcc$unhostedContainer;
        // A container screen the client built itself from a mod's own packet (IC2's GUIs) is the open container until the server's menu id arrives.
        if (p.mcc$player().level().isClientSide && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            var detached = org.kylepitcock.legacyconnector.v1_7_10.client.ClientGui.detachedContainer(p.mcc$player());
            if (detached != null) return detached;
        }
        return mcc$get$inventoryContainer(p);
    }

    public static void mcc$set$openContainer(EntityPlayer p, legacyconnector.v1_7_10.net.minecraft.inventory.Container c) {
        // Legacy code assigned this when opening containers by hand (FML's openGui went through the GUI bridge): the server hosts it in a menu.
        if (p instanceof EntityPlayerMP mp && mp.mcc$entity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            org.kylepitcock.legacyconnector.v1_7_10.bridge.GuiBridge.openManual(sp, mp.currentWindowId, c);
            mp.mcc$unhostedContainer = sp instanceof net.neoforged.neoforge.common.util.FakePlayer
                    && c != null && !(c instanceof legacyconnector.v1_7_10.net.minecraft.inventory.ContainerPlayer) ? c : null;
        }
    }

    public static int mcc$get$experienceLevel(EntityPlayer p) {
        return p.mcc$player().experienceLevel;
    }

    public static void mcc$set$experienceLevel(EntityPlayer p, int v) {
        p.mcc$player().experienceLevel = v;
    }

    public static int mcc$get$experienceTotal(EntityPlayer p) {
        return p.mcc$player().totalExperience;
    }

    public static void mcc$set$experienceTotal(EntityPlayer p, int v) {
        p.mcc$player().totalExperience = v;
    }

    public static float mcc$get$experience(EntityPlayer p) {
        return p.mcc$player().experienceProgress;
    }

    public static void mcc$set$experience(EntityPlayer p, float v) {
        p.mcc$player().experienceProgress = v;
    }

    public GameProfile getGameProfile() {
        return mcc$player().getGameProfile();
    }

    public legacyconnector.v1_7_10.net.minecraft.scoreboard.Scoreboard getWorldScoreboard() {
        return mcc$entity == null ? null : legacyconnector.v1_7_10.net.minecraft.scoreboard.Scoreboard.mcc$wrap(mcc$entity.level().getScoreboard());
    }

    @Override
    public String getCommandSenderName() {
        String override = mcc$username;
        return override != null ? override : getGameProfile().getName();
    }

    /** A name a pre-1.7 mod assigned to {@code player.username} (custom and fake players name themselves that way); null leaves the profile's. */
    public String mcc$username;

    public String getDisplayName() {
        return mcc$player().getDisplayName().getString();
    }

    /** Forge: recomputes the name shown above the head and in chat (the modern player's display name is built on demand, so it is always current). */
    public void refreshDisplayName() {
        if (mcc$player() instanceof net.minecraft.world.entity.player.Player p) p.refreshDisplayName();
    }

    public void addChatComponentMessage(IChatComponent message) {
        mcc$player().sendSystemMessage(message.mcc$toModern());
    }

    public ItemStack getCurrentEquippedItem() {
        return inventory.getCurrentItem();
    }

    public void destroyCurrentEquippedItem() {
        mcc$player().getInventory().setItem(mcc$player().getInventory().selected, net.minecraft.world.item.ItemStack.EMPTY);
    }

    public ItemStack getCurrentArmor(int slot) {
        return inventory.armorItemInSlot(slot);
    }

    public FoodStats getFoodStats() {
        return mcc$food;
    }

    public boolean canEat(boolean ignoreHunger) {
        return mcc$player().canEat(ignoreHunger);
    }

    public boolean shouldHeal() {
        return getHealth() > 0 && getHealth() < getMaxHealth();
    }

    public void addExhaustion(float amount) {
        mcc$player().causeFoodExhaustion(amount);
    }

    public void addExperience(int amount) {
        mcc$player().giveExperiencePoints(amount);
    }

    public void addExperienceLevel(int levels) {
        mcc$player().giveExperienceLevels(levels);
    }

    public int xpBarCap() {
        return mcc$player().getXpNeededForNextLevel();
    }

    public void addScore(int score) {
        mcc$player().increaseScore(score);
    }

    public int getScore() {
        return mcc$player().getScore();
    }

    public void setScore(int score) {
        mcc$player().setScore(score);
    }

    /** Whether the player respawns at their spawn point even without a bed or anchor there (a server player only). */
    public boolean isSpawnForced(int dimension) {
        return mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.isRespawnForced();
    }

    /** The angle (degrees) the view is turned to while sleeping: the bed's side the head lies on (0 when not in bed). */
    public float getBedOrientationInDegrees() {
        var direction = mcc$player().getBedOrientation();
        if (direction == null) return 0.0F;
        return switch (direction) {
            case SOUTH -> 90.0F;
            case NORTH -> 270.0F;
            case EAST -> 180.0F;
            default -> 0.0F;
        };
    }

    /** Opens the anvil window for the block at the position (a mod's own anvil block is accepted too). */
    public void displayGUIAnvil(int x, int y, int z) {
        if (!(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> new net.minecraft.world.inventory.AnvilMenu(id, inventory,
                net.minecraft.world.inventory.ContainerLevelAccess.create(sp.level(), pos)) {
            @Override
            public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                return true;
            }
        }, net.minecraft.network.chat.Component.translatable("container.repair")));
    }

    public boolean canPlayerEdit(int x, int y, int z, int side, ItemStack stack) {
        Direction d = side >= 0 && side < 6 ? Direction.from3DDataValue(side) : Direction.UP;
        return mcc$player().mayUseItemAt(new BlockPos(x, y, z), d, ItemStack.mcc$toModern(stack));
    }

    public boolean canHarvestBlock(Block block) {
        return mcc$player().hasCorrectToolForDrops(BlockBridge.toModern(block, 0));
    }

    public float getCurrentPlayerStrVsBlock(Block block, boolean useTool) {
        return mcc$player().getDestroySpeed(BlockBridge.toModern(block, 0));
    }

    public float getBreakSpeed(Block block, boolean useTool, int meta, int x, int y, int z) {
        return mcc$breakSpeed(block, meta);
    }

    public float mcc$breakSpeed(Block block, int meta) {
        return mcc$player().getDestroySpeed(BlockBridge.toModern(block, meta));
    }

    public void setItemInUse(ItemStack stack, int duration) {
        mcc$itemInUse = stack;
        var p = mcc$player();
        // the hand that holds this stack (1.7.10 had only one); the main hand when it is in neither
        var modern = stack == null ? null : stack.mcc$modern();
        boolean off = modern != null && !modern.isEmpty() && p.getMainHandItem() != modern && p.getOffhandItem() == modern;
        p.startUsingItem(off ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    public ItemStack getItemInUse() {
        return mcc$player().isUsingItem() ? ItemStack.mcc$wrap(mcc$player().getUseItem()) : null;
    }

    public int getItemInUseCount() {
        return mcc$player().getUseItemRemainingTicks();
    }

    public boolean isUsingItem() {
        return mcc$player().isUsingItem();
    }

    public int getItemInUseDuration() {
        return mcc$player().getTicksUsingItem();
    }

    public void stopUsingItem() {
        mcc$player().releaseUsingItem();
    }

    public void clearItemInUse() {
        mcc$player().stopUsingItem();
    }

    /**
     * Finishes using the held item now (eats the food, drinks the potion): the item's result replaces it in the hand,
     * after the use-finish event (which the bridge also posts as the legacy {@code PlayerUseItemEvent.Finish}).
     */
    protected void updateItemUse(legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack, int particles) {
        // 1.6: the eating and drinking sound and item particles of a held use; the modern game plays them on its own while the item is in use
    }

    protected void onItemUseFinish() {
        var p = mcc$player();
        if (!p.isUsingItem()) return;
        var hand = p.getUsedItemHand();
        var using = p.getUseItem();
        if (!net.minecraft.world.item.ItemStack.isSameItemSameComponents(using, p.getItemInHand(hand))) {
            p.releaseUsingItem();
            return;
        }
        var copy = using.copy();
        var result = net.neoforged.neoforge.event.EventHooks.onItemUseFinish(p, copy, p.getUseItemRemainingTicks(), using.finishUsingItem(p.level(), p));
        if (result != using) p.setItemInHand(hand, result);
        p.stopUsingItem();
    }

    public boolean isBlocking() {
        return mcc$player().isBlocking();
    }

    /** Whether this player may be hurt by {@code other} (the server's player-versus-player setting). */
    public boolean canAttackPlayer(EntityPlayer other) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null || server.isPvpAllowed();
    }

    /** Plays the pickup animation of {@code entity} flying into this player. */
    public void onItemPickup(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int count) {
        if (entity != null && entity.mcc$entity != null) mcc$player().take(entity.mcc$entity, count);
    }

    public EntityItem dropPlayerItemWithRandomChoice(ItemStack stack, boolean randomly) {
        var dropped = mcc$player().drop(ItemStack.mcc$toModern(stack), randomly, false);
        return dropped == null ? null : (EntityItem) org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(dropped);
    }

    public EntityItem dropOneItem(boolean wholeStack) {
        return null;
    }

    public void openGui(Object mod, int id, World world, int x, int y, int z) {
        GuiBridge.openGui(this, mod, id, world, x, y, z);
    }

    /**
     * Shows a chest-style window over {@code inventory} (what a vanilla chest or a mod's storage calls on a player).
     * The window is the modern generic chest menu, so only sizes that are a multiple of nine up to 54 can be shown.
     */
    public void displayGUIChest(legacyconnector.v1_7_10.net.minecraft.inventory.IInventory inventory) {
        if (!(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp) || inventory == null) return;
        int size = inventory.getSizeInventory();
        if (size < 9 || size > 54 || size % 9 != 0) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").warn("displayGUIChest: cannot show an inventory of {} slots", size);
            return;
        }
        int rows = size / 9;
        var view = org.kylepitcock.legacyconnector.v1_7_10.gui.LegacyInventoryContainer.of(inventory);
        var type = switch (rows) {
            case 1 -> net.minecraft.world.inventory.MenuType.GENERIC_9x1;
            case 2 -> net.minecraft.world.inventory.MenuType.GENERIC_9x2;
            case 3 -> net.minecraft.world.inventory.MenuType.GENERIC_9x3;
            case 4 -> net.minecraft.world.inventory.MenuType.GENERIC_9x4;
            case 5 -> net.minecraft.world.inventory.MenuType.GENERIC_9x5;
            default -> net.minecraft.world.inventory.MenuType.GENERIC_9x6;
        };
        String name = inventory.getInventoryName();
        net.minecraft.network.chat.Component title = name == null ? net.minecraft.network.chat.Component.empty()
                : net.minecraft.network.chat.Component.translatableWithFallback(name, name);
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (windowId, inv, p) -> new net.minecraft.world.inventory.ChestMenu(type, windowId, inv, view, rows), title));
    }

    /**
     * Shows a horse's inventory (1.7.10 {@code displayGUIHorse}). The window is the modern generic chest menu, so the slots are padded
     * to a multiple of nine; the padding takes nothing, slot 0 takes a saddle only and slot 1 horse armor only.
     */
    public void displayGUIHorse(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityHorse horse,
            legacyconnector.v1_7_10.net.minecraft.inventory.IInventory inventory) {
        if (horse == null || inventory == null) return;
        displayGUIChest(new HorseWindow(inventory));
    }

    private static final class HorseWindow implements legacyconnector.v1_7_10.net.minecraft.inventory.IInventory {
        private final legacyconnector.v1_7_10.net.minecraft.inventory.IInventory real;
        private final int size;

        HorseWindow(legacyconnector.v1_7_10.net.minecraft.inventory.IInventory real) {
            this.real = real;
            this.size = Math.max(9, (real.getSizeInventory() + 8) / 9 * 9);
        }

        public int getSizeInventory() { return size; }
        public ItemStack getStackInSlot(int slot) { return slot < real.getSizeInventory() ? real.getStackInSlot(slot) : null; }
        public ItemStack decrStackSize(int slot, int n) { return slot < real.getSizeInventory() ? real.decrStackSize(slot, n) : null; }
        public ItemStack getStackInSlotOnClosing(int slot) { return slot < real.getSizeInventory() ? real.getStackInSlotOnClosing(slot) : null; }
        public void setInventorySlotContents(int slot, ItemStack stack) { if (slot < real.getSizeInventory()) real.setInventorySlotContents(slot, stack); }
        public String getInventoryName() { return real.getInventoryName(); }
        public boolean hasCustomInventoryName() { return real.hasCustomInventoryName(); }
        public int getInventoryStackLimit() { return real.getInventoryStackLimit(); }
        public void markDirty() { real.markDirty(); }
        public boolean isUseableByPlayer(EntityPlayer player) { return real.isUseableByPlayer(player); }
        public void openInventory() { real.openInventory(); }
        public void closeInventory() { real.closeInventory(); }

        public boolean isItemValidForSlot(int slot, ItemStack stack) {
            if (slot >= real.getSizeInventory() || stack == null) return false;
            var item = stack.getItem();
            if (slot == 0) return item == legacyconnector.v1_7_10.net.minecraft.init.Items.saddle;
            if (slot == 1) return legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityHorse.func_146085_a(item);
            return real.isItemValidForSlot(slot, stack);
        }
    }

    /** Shows the hopper window of a hopper cart (a vanilla one opens its own menu). */
    public void displayGUIHopperMinecart(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityMinecartHopper cart) {
        if (!(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp) || cart == null) return;
        if (cart.mcc$entity instanceof net.minecraft.world.entity.vehicle.MinecartHopper modern) {
            sp.openMenu(modern);
            return;
        }
        var view = org.kylepitcock.legacyconnector.v1_7_10.gui.LegacyInventoryContainer.of(cart);
        String name = cart.getInventoryName();
        net.minecraft.network.chat.Component title = net.minecraft.network.chat.Component.translatableWithFallback(name, name);
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((windowId, inv, p) -> new net.minecraft.world.inventory.HopperMenu(windowId, inv, view), title));
    }

    /** Spawns an item entity in this player's world (Forge: captured drops are joined to the world, as plain spawns). */
    public void joinEntityItemWithWorld(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem item) {
        if (item != null) mcc$world().spawnEntityInWorld(item);
    }

    /** Opens the written book in the main hand for reading (other items have no reading screen). */
    public void displayGUIBook(ItemStack book) {
        if (!(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp) || book == null) return;
        net.minecraft.world.item.ItemStack modern = ItemStack.mcc$toModern(book);
        if (modern.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) sp.openItemGui(modern, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /**
     * {@code func_146100_a} (MCP {@code displayGUIEditSign}): opens the sign editor (front text) of a vanilla sign. A mod's own sign block is hosted by a
     * block entity of its own type that the modern editor cannot edit, so nothing opens for those.
     */
    public void displayGUIEditSign(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity sign) {
        if (!(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp) || sign == null || sign.worldObj == null) return;
        var level = sign.worldObj.mcc$liveLevel();
        if (level == null) return;
        if (level.getBlockEntity(new net.minecraft.core.BlockPos(sign.xCoord, sign.yCoord, sign.zCoord)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity modern) {
            sp.openTextEdit(modern, true);
        }
    }

    /** Shows the beacon window of a vanilla beacon. */
    public void func_146104_a(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityBeacon beacon) {
        if (mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp && beacon != null
                && beacon.mcc$host instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity modern) {
            sp.openMenu(modern);
        }
    }

    public void closeScreen() {
        mcc$player().closeContainer();
    }

    /** Removes an effect on the client side only (the server tells the client). */
    public void removePotionEffectClient(int potionId) {
        removePotionEffect(potionId);
    }

    public ChunkCoordinates getBedLocation() {
        return null;
    }

    /** Ticks the player has been asleep (0 when awake). */
    public int getSleepTimer() {
        return mcc$player().getSleepTimer();
    }

    public boolean isPlayerFullyAsleep() {
        return mcc$player().isSleepingLongEnough();
    }

    public boolean isSpectator() {
        return mcc$player().isSpectator();
    }

    public void triggerAchievement(legacyconnector.v1_7_10.net.minecraft.stats.StatBase stat) {
        addStat(stat, 1);
    }

    private static final String ACHIEVEMENTS_TAG = "legacyconnector_achievements";

    /** Achievements earned are remembered in the player's persistent data; other stats count in the modern statistics. */
    public boolean hasAchievementUnlocked(legacyconnector.v1_7_10.net.minecraft.stats.Achievement achievement) {
        var data = mcc$player().getPersistentData();
        if (data.contains(ACHIEVEMENTS_TAG, 9)) {
            for (var tag : data.getList(ACHIEVEMENTS_TAG, 8)) if (tag.getAsString().equals(achievement.statId)) return true;
        }
        return mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp
                && Boolean.TRUE.equals(org.kylepitcock.legacyconnector.v1_7_10.bridge.Achievements1710.vanillaUnlocked(sp, achievement));
    }

    public void addStat(legacyconnector.v1_7_10.net.minecraft.stats.StatBase stat, int amount) {
        if (!(stat instanceof legacyconnector.v1_7_10.net.minecraft.stats.Achievement achievement)) {
            if (mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp) org.kylepitcock.legacyconnector.v1_7_10.bridge.StatBridge1710.award(sp, stat, amount);
            return;
        }
        // an achievement needs its parent first, and is only earned once
        if (achievement.parentAchievement != null && !hasAchievementUnlocked(achievement.parentAchievement)) return;
        if (hasAchievementUnlocked(achievement)) return;
        var data = mcc$player().getPersistentData();
        var list = data.getList(ACHIEVEMENTS_TAG, 8);
        list.add(net.minecraft.nbt.StringTag.valueOf(achievement.statId));
        data.put(ACHIEVEMENTS_TAG, list);
        String name = achievement.getStatName().getFormattedText();
        if (mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp) {
            // the advancement announces itself (toast and chat); one without an advancement (a vanilla step, a late registration) gets a notice
            if (org.kylepitcock.legacyconnector.v1_7_10.bridge.Achievements1710.award(sp, achievement)) return;
            if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient() && sp.getServer() != null && sp.getServer().isSingleplayer()
                    || net.neoforged.fml.loading.FMLEnvironment.dist.isClient() && org.kylepitcock.legacyconnector.v1_7_10.client.LegacyToasts.isLocal(sp.getUUID())) {
                org.kylepitcock.legacyconnector.v1_7_10.client.LegacyToasts.achievement(name);
            } else {
                sp.sendSystemMessage(net.minecraft.network.chat.Component.literal("Achievement get! " + name));
            }
        }
    }

    public float getDefaultEyeHeight() {
        return 0.12F;
    }

    /** Whether the player turned their cape off in the skin customisation options. */
    public boolean getHideCape() {
        return getHideCape(1);
    }

    /** Bit {@code bit} of 1.7.10's hidden-parts byte; only bit 1 (the cape) existed, read from the modern model-part settings. */
    protected boolean getHideCape(int bit) {
        return bit == 1 && mcc$entity != null && !mcc$player().isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.CAPE);
    }

    /** Players wait 80 ticks in a portal before travelling, or none when they cannot take damage (creative). */
    @Override
    public int getMaxInPortalTime() {
        return PlayerCapabilities.mcc$get$disableDamage(capabilities) ? 0 : 80;
    }

    public void setSpawnChunk(ChunkCoordinates coordinates, boolean forced, int dimension) {
        if (coordinates == null || !(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        var target = org.kylepitcock.legacyconnector.v1_7_10.bridge.DimensionBridge.level(sp.server, dimension);
        var key = target == null ? sp.level().dimension() : target.dimension();
        if (key != null) sp.setRespawnPosition(key, new BlockPos(coordinates.posX, coordinates.posY, coordinates.posZ), 0.0F, forced, false);
    }

    public void mcc$addStat(String name) {
    }

    public void sendPlayerAbilities() {
        mcc$player().onUpdateAbilities();
    }

    public boolean isCurrentToolAdventureModeExempt(int x, int y, int z) {
        return true;
    }

    /** Changes the player's game mode (server players; the client follows). */
    public void setGameType(legacyconnector.v1_7_10.net.minecraft.world.WorldSettings.GameType type) {
        if (type == null || !(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        var mode = net.minecraft.world.level.GameType.byId(type.getID());
        if (type.getID() >= 0) sp.setGameMode(mode);
    }

    // ------------------------------------------------------------------ fishing

    /** Phantom: the player's fishing hook (a mod's legacy hook, or the vanilla hook the player cast), redirected to the accessors. */
    @Deprecated
    public legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFishHook fishEntity;
    private legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFishHook mcc$fishEntity;

    public static legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFishHook mcc$get$fishEntity(EntityPlayer p) {
        if (p.mcc$fishEntity != null) return p.mcc$fishEntity;
        var hook = p.mcc$entity instanceof Player player ? player.fishing : null;
        return hook != null && org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(hook) instanceof legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFishHook h
                ? h : null;
    }

    public static void mcc$set$fishEntity(EntityPlayer p, legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityFishHook hook) {
        p.mcc$fishEntity = hook;
    }

    // ------------------------------------------------------------------ sleeping and respawning

    /** Tries to sleep in the bed at the position (the modern checks: dimension, time, distance, monsters nearby). */
    public EnumStatus sleepInBedAt(int x, int y, int z) {
        var pos = new BlockPos(x, y, z);
        if (!(mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp)) {
            mcc$player().startSleeping(pos);
            return EnumStatus.OK;
        }
        var result = sp.startSleepInBed(pos);
        if (result.right().isPresent()) return EnumStatus.OK;
        return switch (result.left().get()) {
            case NOT_POSSIBLE_HERE -> EnumStatus.NOT_POSSIBLE_HERE;
            case NOT_POSSIBLE_NOW -> EnumStatus.NOT_POSSIBLE_NOW;
            case TOO_FAR_AWAY -> EnumStatus.TOO_FAR_AWAY;
            case NOT_SAFE -> EnumStatus.NOT_SAFE;
            default -> EnumStatus.OTHER_PROBLEM;
        };
    }

    /**
     * Gets out of bed. {@code immediately}: no wake-up delay; {@code updateWorld}: the level re-checks whether everyone sleeps;
     * {@code setSpawn}: the bed becomes the spawn point (the modern game set it when the player lay down).
     */
    public void wakeUpPlayer(boolean immediately, boolean updateWorld, boolean setSpawn) {
        if (mcc$player().isSleeping()) mcc$player().stopSleepInBed(immediately, updateWorld);
    }

    /** Forge: the spawn point in the current dimension. */
    public void setSpawnChunk(ChunkCoordinates coordinates, boolean forced) {
        if (mcc$entity == null) return;
        setSpawnChunk(coordinates, forced, mcc$get$dimension(this));
    }

    /**
     * Where a player whose spawn point is {@code coordinates} respawns: beside the bed there, at the point itself when it is forced
     * and free (two blocks of non-solid, non-liquid space), or null.
     */
    public static ChunkCoordinates verifyRespawnCoordinates(World world, ChunkCoordinates coordinates, boolean forced) {
        if (world == null || coordinates == null) return null;
        var level = world.mcc$fullLevel();
        if (level == null) return null;
        var pos = new BlockPos(coordinates.posX, coordinates.posY, coordinates.posZ);
        var state = level.getBlockState(pos);
        if (state.isBed(level, pos, null)) {
            var spot = state.getRespawnPosition(net.minecraft.world.entity.EntityType.PLAYER, level, pos, 0.0F);
            if (spot.isEmpty()) return null;
            var v = spot.get().position();
            return new ChunkCoordinates((int) Math.floor(v.x), (int) Math.floor(v.y), (int) Math.floor(v.z));
        }
        var above = level.getBlockState(pos.above());
        boolean free = !state.isSolid() && !state.liquid() && !above.isSolid() && !above.liquid();
        return forced && free ? coordinates : null;
    }

    /** Copies what a respawned (or returning) player keeps from its previous entity (all of it when {@code keepEverything}). */
    public void clonePlayer(EntityPlayer old, boolean keepEverything) {
        if (old != null && mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp && old.mcc$player() instanceof net.minecraft.server.level.ServerPlayer o && sp != o) {
            sp.restoreFrom(o, keepEverything);
        }
    }

    /** The UUID of a profile: its own, or the offline-mode UUID derived from the name. */
    public static java.util.UUID getUUID(GameProfile profile) {
        java.util.UUID id = profile.getId();
        return id != null ? id : net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(profile.getName());
    }

    // ------------------------------------------------------------------ interaction

    /** How much of the body armour covers (worn pieces / 4); mobs see a well-armoured invisible player more easily. */
    public float getArmorVisibility() {
        return mcc$player().getArmorCoverPercentage();
    }

    /** Right-clicks an entity with the held item (the entity's own interaction first, then the item's). */
    public boolean interactWith(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        if (entity == null || entity.mcc$entity == null) return false;
        return mcc$player().interactOn(entity.mcc$entity, net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction();
    }

    /** Attacks an entity with the held item (criticals, sweeping, knockback and enchantments included). */
    public void attackTargetEntityWithCurrentItem(legacyconnector.v1_7_10.net.minecraft.entity.Entity target) {
        if (target != null && target.mcc$entity != null) mcc$player().attack(target.mcc$entity);
    }

    /** Opens the trading screen of a merchant (a villager or a mod's trader). */
    public void displayGUIMerchant(legacyconnector.v1_7_10.net.minecraft.entity.IMerchant merchant, String name) {
        org.kylepitcock.legacyconnector.v1_7_10.bridge.MerchantBridge.open(this, merchant, name);
    }

    /** Client: the command block editor; the base player has no screen to show (the client player's own class opens it). */
    public void func_146095_a(legacyconnector.v1_7_10.net.minecraft.command.server.CommandBlockLogic logic) {
    }

    private legacyconnector.v1_7_10.net.minecraft.inventory.InventoryEnderChest mcc$enderChest;

    /** The player's ender chest contents (shared with vanilla ender chests). */
    public legacyconnector.v1_7_10.net.minecraft.inventory.InventoryEnderChest getInventoryEnderChest() {
        if (mcc$enderChest == null) mcc$enderChest = new legacyconnector.v1_7_10.net.minecraft.inventory.InventoryEnderChest(mcc$player().getEnderChestInventory());
        return mcc$enderChest;
    }

    @Override
    public boolean isPushedByWater() {
        return !mcc$player().getAbilities().flying;
    }

    @Override
    protected boolean isPlayer() {
        return true;
    }

    /** Players are offset half a block down when they ride (their legacy {@code yOffset} minus 0.5). */
    @Override
    public double getYOffset() {
        return mcc$posYShift - 0.5D;
    }

    @Override
    public void addToPlayerScore(legacyconnector.v1_7_10.net.minecraft.entity.Entity killed, int score) {
        addScore(score);
    }

    @Override
    public boolean canCommandSenderUseCommand(int level, String command) {
        return mcc$player().hasPermissions(level);
    }

    @Override
    public ChunkCoordinates getPlayerCoordinates() {
        BlockPos p = mcc$player().blockPosition();
        return new ChunkCoordinates(p.getX(), p.getY(), p.getZ());
    }

    public void onEnchantmentCritical(legacyconnector.v1_7_10.net.minecraft.entity.Entity target) {
    }

    public legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates getBedLocation(int dimension) {
        if (mcc$entity instanceof net.minecraft.server.level.ServerPlayer sp && sp.getRespawnPosition() != null) {
            var pos = sp.getRespawnPosition();
            return new legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates(pos.getX(), pos.getY(), pos.getZ());
        }
        return null;
    }

    public void onCriticalHit(legacyconnector.v1_7_10.net.minecraft.entity.Entity target) {
    }

    /** Drops a stack from the player (the legacy dropPlayerItem): thrown forward, or scattered when {@code scatter}. */
    public legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem func_146097_a(legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack, boolean scatter, boolean setThrower) {
        if (stack == null) return null;
        var modern = stack.mcc$modern();
        if (modern.isEmpty()) return null;
        var dropped = mcc$player().drop(modern, scatter, setThrower);
        return dropped == null ? null : (legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem) org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(dropped);
    }

    /** 1.7.10: a player walks with its movement speed attribute (sprinting and potions included). */
    @Override
    public float getAIMoveSpeed() {
        return mcc$entity instanceof net.minecraft.world.entity.LivingEntity l
                ? (float) l.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) : 0.1F;
    }

    /** Which chat messages a player sees (the client's chat option). */
    public enum EnumChatVisibility {
        FULL(0, "options.chat.visibility.full"),
        SYSTEM(1, "options.chat.visibility.system"),
        HIDDEN(2, "options.chat.visibility.hidden");

        private final int chatVisibility;
        private final String resourceKey;

        EnumChatVisibility(int id, String resourceKey) {
            this.chatVisibility = id;
            this.resourceKey = resourceKey;
        }

        public int getChatVisibility() {
            return chatVisibility;
        }

        public static EnumChatVisibility getEnumChatVisibility(int id) {
            for (EnumChatVisibility v : values()) if (v.chatVisibility == id) return v;
            return FULL;
        }

        public String getResourceKey() {
            return resourceKey;
        }

        public net.minecraft.world.entity.player.ChatVisiblity mcc$modern() {
            return net.minecraft.world.entity.player.ChatVisiblity.byId(chatVisibility);
        }

        public static EnumChatVisibility mcc$of(net.minecraft.world.entity.player.ChatVisiblity modern) {
            return modern == null ? FULL : getEnumChatVisibility(modern.getId());
        }
    }

    // Members125 batch 1

    private float mcc$local_portalTime;
    private float mcc$local_lastPortalTime;

    /** Phantom field {@code dimension} of 1.2.5's player (1.3 moved it to Entity). */
    public static int mcc$get$mcc125$dimension(EntityPlayer p) {
        return legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$dimension(p);
    }

    public static void mcc$set$mcc125$dimension(EntityPlayer p, int v) {
        legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$set$dimension(p, v);
    }

    /** By name: an {@code instanceof} on the client class would load it, which a dedicated server refuses. */
    private static boolean isLocalPlayer(Object o) {
        for (Class<?> c = o == null ? null : o.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getName().equals("net.minecraft.client.player.LocalPlayer")) return true;
        }
        return false;
    }

    /** Client-only access, loaded only once a local player was recognised. */
    private static final class LocalPortal {
        static float get(Object p, boolean last) {
            var l = (net.minecraft.client.player.LocalPlayer) p;
            return last ? l.oSpinningEffectIntensity : l.spinningEffectIntensity;
        }

        static void set(Object p, boolean last, float v) {
            var l = (net.minecraft.client.player.LocalPlayer) p;
            if (last) l.oSpinningEffectIntensity = v; else l.spinningEffectIntensity = v;
        }
    }

    /** Phantom field {@code portalTime} (1.3: {@code timeInPortal}): how far the nether portal overlay has faded in, 0 to 1. */
    public static float mcc$get$mcc125$portalTime(EntityPlayer p) {
        return isLocalPlayer(p.mcc$player()) ? LocalPortal.get(p.mcc$player(), false) : p.mcc$local_portalTime;
    }

    public static void mcc$set$mcc125$portalTime(EntityPlayer p, float v) {
        if (isLocalPlayer(p.mcc$player())) LocalPortal.set(p.mcc$player(), false, v);
        else p.mcc$local_portalTime = v;
    }

    /** Phantom field {@code lastPortalTime} (1.3: {@code prevTimeInPortal}): the value of {@code portalTime} one tick ago. */
    public static float mcc$get$mcc125$lastPortalTime(EntityPlayer p) {
        return isLocalPlayer(p.mcc$player()) ? LocalPortal.get(p.mcc$player(), true) : p.mcc$local_lastPortalTime;
    }

    public static void mcc$set$mcc125$lastPortalTime(EntityPlayer p, float v) {
        if (isLocalPlayer(p.mcc$player())) LocalPortal.set(p.mcc$player(), true, v);
        else p.mcc$local_lastPortalTime = v;
    }

    public static int mcc$get$xpCooldown(EntityPlayer p) {
        return p.mcc$player().takeXpDelay;
    }

    public static void mcc$set$xpCooldown(EntityPlayer p, int v) {
        p.mcc$player().takeXpDelay = v;
    }

    /** Phantom field {@code portalCooldown} (1.3: {@code timeUntilPortal}): ticks before the player may use a portal again. */
    public static int mcc$get$mcc125$portalCooldown(EntityPlayer p) {
        return legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$timeUntilPortal(p);
    }

    public static void mcc$set$mcc125$portalCooldown(EntityPlayer p, int v) {
        legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$set$timeUntilPortal(p, v);
    }

    /** 1.2.5 {@code EntityPlayer.dropItem()} (Feather name; 1.3 called it {@code dropOneItem}): throws one item of the held stack and returns the dropped item entity. */
    public legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem mcc125$dropItem() {
        return dropOneItem(false);
    }

    /** 1.2.5 {@code EntityPlayer.pickUp(entity, count)}: plays the animation of {@code entity} flying into the player (1.3: {@code onItemPickup}). */
    public void mcc125$pickUp(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int count) {
        onItemPickup(entity, count);
    }

    /** 1.2.5 players were living entities with the mob look helper: turns the player's view towards {@code target}, at most the given degrees per call. */
    public void faceEntity(legacyconnector.v1_7_10.net.minecraft.entity.Entity target, float maxYawChange, float maxPitchChange) {
        double dx = target.mcc$x() - mcc$x();
        double dz = target.mcc$z() - mcc$z();
        double dy = target instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase l
                ? l.mcc$y() + l.getEyeHeight() - (mcc$y() + getEyeHeight())
                : target.mcc$y() - (mcc$y() + getEyeHeight());
        double dist = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        float pitch = (float) -(Math.atan2(dy, dist) * 180.0 / Math.PI);
        mcc$set$rotationPitch(this, mcc$stepAngle(mcc$get$rotationPitch(this), pitch, maxPitchChange));
        mcc$set$rotationYaw(this, mcc$stepAngle(mcc$get$rotationYaw(this), yaw, maxYawChange));
    }

    private static float mcc$stepAngle(float current, float target, float max) {
        float d = net.minecraft.util.Mth.wrapDegrees(target - current);
        if (d > max) d = max;
        if (d < -max) d = -max;
        return current + d;
    }

    // Members125 batch 2

    /** 1.2.5 {@code addMovementStat(dx, dy, dz)}: counts the distance walked, swum, climbed or flown into the statistics and adds the movement's exhaustion. */
    public void addMovementStat(double dx, double dy, double dz) {
        var p = mcc$player();
        if (p == null) return;
        // the statistics and exhaustion of vanilla 1.2.5: cm of horizontal travel by kind, exhaustion per metre
        int cm = Math.round((float) Math.sqrt(dx * dx + dz * dz) * 100.0F);
        if (p.isInWater()) {
            if (cm > 0) {
                p.awardStat(net.minecraft.stats.Stats.SWIM_ONE_CM, cm);
                p.causeFoodExhaustion(0.015F * cm * 0.01F);
            }
        } else if (p.onGround()) {
            if (cm > 0) {
                p.awardStat(p.isSprinting() ? net.minecraft.stats.Stats.SPRINT_ONE_CM : net.minecraft.stats.Stats.WALK_ONE_CM, cm);
                p.causeFoodExhaustion((p.isSprinting() ? 0.1F : 0.01F) * cm * 0.01F);
            }
        } else if (dy > 0.0D && cm > 0) {
            p.awardStat(net.minecraft.stats.Stats.CLIMB_ONE_CM, (int) Math.round(dy * 100.0D));
        } else if (cm > 25) {
            p.awardStat(net.minecraft.stats.Stats.FLY_ONE_CM, cm);
        }
    }

    // Members125 batch 3

    /** 1.2.5 {@code EntityPlayer.resetHeight()}: back to the standing height (mods that shrank the player to crawl restore it). */
    public void resetHeight() {
        if (mcc$player() != null) mcc$player().refreshDimensions();
    }
}
