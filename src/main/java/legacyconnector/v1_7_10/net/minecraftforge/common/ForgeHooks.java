package legacyconnector.v1_7_10.net.minecraftforge.common;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.WeightedRandom;

/**
 * Forge 1.7.10's static hook collection. Only the state mods reach into directly lives here (the seed list tall grass
 * drops from); behaviour hooks the engine drives are not part of the shim.
 */
public class ForgeHooks {
    /** Whether the entity is on a ladder-like block (ladders, vines, mod blocks that answer {@code isLadder}). */
    public static boolean isLivingOnLadder(legacyconnector.v1_7_10.net.minecraft.block.Block block, legacyconnector.v1_7_10.net.minecraft.world.World world,
            int x, int y, int z, legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity) {
        return block != null && block.isLadder(world, x, y, z, entity);
    }

    /** The armour points a player wears (the value the armour bar shows). */
    /** A player throws a stack out of their inventory: the dropped entity, or null when a listener of the toss event cancelled it. */
    public static legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem onPlayerTossEvent(
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, ItemStack item, boolean includeName) {
        return player.func_146097_a(item, false, includeName);
    }

    public static int getTotalArmorValue(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        return player.getTotalArmorValue();
    }

    /**
     * Forge 1.3 to 1.6's tool tables, read reflectively by id-era mods (IC2's Miner asks them whether its drill may mine a block): item id -> [tool class,
     * harvest level], and [block id, metadata, tool class] -> harvest level. Kept up to date by {@code Item.setHarvestLevel} / {@code Block.setHarvestLevel}
     * for the items and blocks that have a numeric id in the caller's id space (none in 1.7.10).
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    static java.util.HashMap toolClasses = new java.util.HashMap();
    @SuppressWarnings({"rawtypes", "unchecked"})
    static java.util.HashMap toolHarvestLevels = new java.util.HashMap();

    /** An item's tool class and level, for the id-era tables. */
    @SuppressWarnings("unchecked")
    public static synchronized void mcc$toolClass(legacyconnector.v1_7_10.net.minecraft.item.Item item, String toolClass, int level) {
        if (legacyconnector.v1_6_4.net.minecraft.util.Ids.modVersionOnStack() == null) return; // a 1.7.10 mod has no numeric ids
        int id = legacyconnector.v1_6_4.net.minecraft.util.Ids.claimedItemId(item);
        if (id < 0) return;
        if (level < 0) toolClasses.remove(id);
        else toolClasses.put(id, java.util.Arrays.asList(toolClass, level));
    }

    /** A block's harvest level for a tool class and metadata, for the id-era tables. */
    @SuppressWarnings("unchecked")
    public static synchronized void mcc$blockHarvest(legacyconnector.v1_7_10.net.minecraft.block.Block block, int metadata, String toolClass, int level) {
        if (legacyconnector.v1_6_4.net.minecraft.util.Ids.modVersionOnStack() == null) return;
        int id = legacyconnector.v1_6_4.net.minecraft.util.Ids.claimedBlockId(block);
        if (id <= 0) return;
        java.util.List key = java.util.Arrays.asList(id, metadata, toolClass);
        if (level < 0) toolHarvestLevels.remove(key);
        else toolHarvestLevels.put(key, level);
    }

    /** Seeds tall grass can drop (mods add their own through {@code MinecraftForge.addGrassSeed}). */
    static final List<SeedEntry> seedList = new ArrayList<>();

    public static class SeedEntry extends WeightedRandom.Item {
        public final ItemStack seed;

        public SeedEntry(ItemStack seed, int weight) {
            super(weight);
            this.seed = seed;
        }

        public ItemStack getStack(java.util.Random rand) {
            return seed.copy();
        }
    }

    /** Plants fertilized grass can grow (mods add their own through {@code MinecraftForge.addGrassPlant}); Forge's own default is tall grass. */
    static final List<GrassEntry> grassList = new ArrayList<>();

    public static class GrassEntry extends WeightedRandom.Item {
        public final legacyconnector.v1_7_10.net.minecraft.block.Block block;
        public final int metadata;

        public GrassEntry(legacyconnector.v1_7_10.net.minecraft.block.Block block, int metadata, int weight) {
            super(weight);
            this.block = block;
            this.metadata = metadata;
        }
    }

    /**
     * Grows a random registered plant at the position (the air block above grass): Forge's tall grass (weight 10) or one a mod added, chosen by weight,
     * only where the block can stay.
     */
    public static void plantGrass(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        List<GrassEntry> entries = new ArrayList<>(grassList.size() + 1);
        entries.add(new GrassEntry(legacyconnector.v1_7_10.net.minecraft.init.Blocks.tallgrass, 1, 10));
        entries.addAll(grassList);
        GrassEntry grass = (GrassEntry) WeightedRandom.getRandomItem(world.rand, entries);
        if (grass == null || grass.block == null || !grass.block.canBlockStay(world, x, y, z)) return;
        world.setBlock(x, y, z, grass.block, grass.metadata, 3);
    }

    /** A seed tall grass drops: wheat seeds (weight 10, Forge's default entry) or one a mod added, picked by weight. */
    public static ItemStack getGrassSeed(legacyconnector.v1_7_10.net.minecraft.world.World world) {
        List<SeedEntry> entries = new ArrayList<>(seedList.size() + 1);
        entries.add(new SeedEntry(new ItemStack(legacyconnector.v1_7_10.net.minecraft.init.Items.wheat_seeds), 10));
        entries.addAll(seedList);
        java.util.Random random = world == null ? new java.util.Random() : world.rand;
        SeedEntry entry = (SeedEntry) WeightedRandom.getRandomItem(random, entries);
        return entry == null || entry.seed == null ? null : entry.getStack(random);
    }

    /** Whether the tool in {@code stack} is the kind that breaks {@code block} (with this metadata) quickly. */
    public static boolean isToolEffective(ItemStack stack, legacyconnector.v1_7_10.net.minecraft.block.Block block, int metadata) {
        if (stack == null || stack.getItem() == null) return false;
        for (String toolClass : stack.getItem().getToolClasses(stack)) {
            if (block.isToolEffective(toolClass, metadata)) return true;
        }
        return false;
    }

    /** As Forge: a block that needs no tool is harvestable by hand; otherwise the held tool's harvest level must reach the block's. */
    public static boolean canHarvestBlock(legacyconnector.v1_7_10.net.minecraft.block.Block block,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, int metadata) {
        if (block.getMaterial().isToolNotRequired()) return true;
        ItemStack stack = player.inventory.getCurrentItem();
        String tool = block.getHarvestTool(metadata);
        if (stack == null || tool == null) return player.canHarvestBlock(block);
        int toolLevel = stack.getItem().getHarvestLevel(stack, tool);
        if (toolLevel < 0) return player.canHarvestBlock(block);
        return toolLevel >= block.getHarvestLevel(metadata);
    }

    /** How fast the player breaks the block: 0 for unbreakable blocks, slower by 3x when the tool cannot harvest it. */
    public static float blockStrength(legacyconnector.v1_7_10.net.minecraft.block.Block block,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        int metadata = world.getBlockMetadata(x, y, z);
        float hardness = block.getBlockHardness(world, x, y, z);
        if (hardness < 0.0F) return 0.0F;
        if (!canHarvestBlock(block, player, metadata)) return player.getBreakSpeed(block, true, metadata, x, y, z) / hardness / 100.0F;
        return player.getBreakSpeed(block, false, metadata, x, y, z) / hardness / 30.0F;
    }

    /** Posts {@code LivingFallEvent} for a mod that implements its own fall: the (possibly changed) distance, 0 when a handler cancelled it. */
    public static float onLivingFall(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, float distance) {
        var event = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingFallEvent(entity, distance);
        return MinecraftForge.EVENT_BUS.post(event) ? 0.0F : event.distance;
    }

    /** Posts {@code LivingJumpEvent} for a mod that implements its own jump. */
    public static void onLivingJump(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity) {
        MinecraftForge.EVENT_BUS.post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent(entity));
    }

    /** Posts {@code LivingUpdateEvent} for a mod that runs its own living update: true when a handler cancelled the tick. */
    public static boolean onLivingUpdate(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity) {
        return MinecraftForge.EVENT_BUS.post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent(entity));
    }

    public static float getEnchantPower(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z) {
        return world.getBlock(x, y, z).getEnchantPowerBonus(world, x, y, z);
    }

    public static boolean canToolHarvestBlock(legacyconnector.v1_7_10.net.minecraft.block.Block block, int metadata, ItemStack stack) {
        if (block.getMaterial().isToolNotRequired()) return true;
        return stack != null && stack.getItem() != null && stack.getItem().canHarvestBlock(block, stack);
    }

    /**
     * The legacy break event {@link #onBlockBreakEvent} is firing; the bridge's listener for the modern break event posts
     * this object to the legacy bus instead of a new one, so the caller gets back what the legacy handlers changed.
     */
    private static final ThreadLocal<legacyconnector.v1_7_10.net.minecraftforge.event.world.BlockEvent.BreakEvent> mcc$pendingBreak = new ThreadLocal<>();

    private static final ThreadLocal<Integer> mcc$legacyBreakDepth = ThreadLocal.withInitial(() -> 0);

    /** Whether the break event being fired comes from legacy code breaking an extra block (not from the player starting to break one). */
    public static boolean mcc$inLegacyBreak() {
        return mcc$legacyBreakDepth.get() > 0;
    }

    /** The legacy event to post for the modern break event being fired by {@link #onBlockBreakEvent}, or null. */
    public static legacyconnector.v1_7_10.net.minecraftforge.event.world.BlockEvent.BreakEvent mcc$takePendingBreak() {
        var e = mcc$pendingBreak.get();
        mcc$pendingBreak.remove();
        return e;
    }

    /**
     * Fires the break event for a block a player is about to break (tools that break several blocks call it for each
     * extra block): the modern event, so protection mods on either side see it, and through it the legacy one. As
     * Forge, the event starts cancelled when the player may not break blocks here (adventure mode, a held item that
     * cannot break blocks) and the client is told the block is still there when it ends cancelled.
     */
    public static legacyconnector.v1_7_10.net.minecraftforge.event.world.BlockEvent.BreakEvent onBlockBreakEvent(
            legacyconnector.v1_7_10.net.minecraft.world.World world, legacyconnector.v1_7_10.net.minecraft.world.WorldSettings.GameType gameType,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP player, int x, int y, int z) {
        legacyconnector.v1_7_10.net.minecraft.block.Block block = world.getBlock(x, y, z);
        legacyconnector.v1_7_10.net.minecraftforge.event.world.BlockEvent.BreakEvent event = new legacyconnector.v1_7_10.net.minecraftforge.event.world.BlockEvent.BreakEvent(
                x, y, z, world, block, world.getBlockMetadata(x, y, z), player);
        net.minecraft.world.level.Level level = world.mcc$fullLevel();
        if (level == null || player == null || !(player.mcc$entity() instanceof net.minecraft.server.level.ServerPlayer sp)) {
            MinecraftForge.EVENT_BUS.post(event);
            return event;
        }
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
        net.minecraft.world.level.GameType type = gameType == null || gameType.getID() < 0 ? sp.gameMode.getGameModeForPlayer()
                : net.minecraft.world.level.GameType.byId(gameType.getID());
        mcc$pendingBreak.set(event);
        mcc$legacyBreakDepth.set(mcc$legacyBreakDepth.get() + 1);
        try {
            var modern = net.neoforged.neoforge.common.CommonHooks.fireBlockBreak(level, type, sp, pos, level.getBlockState(pos));
            if (mcc$pendingBreak.get() == event) {
                // no legacy listener took it: report the modern outcome
                if (modern.isCanceled()) event.setCanceled(true);
            } else if (modern.isCanceled() && !event.isCanceled()) {
                event.setCanceled(true);
            }
        } finally {
            mcc$pendingBreak.remove();
            mcc$legacyBreakDepth.set(mcc$legacyBreakDepth.get() - 1);
        }
        return event;
    }

    /**
     * Posts the attack event; true when a handler cancelled the attack. 1.7.10's {@code EntityLivingBase.attackEntityFrom} starts with
     * {@code if (ForgeHooks.onLivingAttack(this, source, amount)) return false;}, and mods that re-implement that method (HBM's
     * {@code EntityDamageUtil}) copy the test. The result was inverted before, so such a mod saw every attack as cancelled.
     */
    public static boolean onLivingAttack(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity,
            legacyconnector.v1_7_10.net.minecraft.util.DamageSource source, float amount) {
        return MinecraftForge.EVENT_BUS.post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingAttackEvent(entity, source, amount));
    }

    /** Posts the death event; true when a handler cancelled the death (the entity stays alive). */
    public static boolean onLivingDeath(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity,
            legacyconnector.v1_7_10.net.minecraft.util.DamageSource source) {
        return MinecraftForge.EVENT_BUS.post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingDeathEvent(entity, source));
    }

    /** Posts the drops event for a mod that kills and drops by hand; true when a handler cancelled the drops (the list is left as handlers edited it). */
    public static boolean onLivingDrops(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity,
            legacyconnector.v1_7_10.net.minecraft.util.DamageSource source, java.util.ArrayList<legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem> drops,
            int lootingLevel, boolean recentlyHit, int specialDropValue) {
        return MinecraftForge.EVENT_BUS.post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingDropsEvent(entity, source, drops,
                lootingLevel, recentlyHit, specialDropValue));
    }

    /** Posts the hurt event; the damage to apply (0 when cancelled). */
    public static float onLivingHurt(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity,
            legacyconnector.v1_7_10.net.minecraft.util.DamageSource source, float amount) {
        legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingHurtEvent event =
                new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingHurtEvent(entity, source, amount);
        return MinecraftForge.EVENT_BUS.post(event) ? 0.0F : event.ammount;
    }

    /**
     * Whether the player may keep the container open: {@code PlayerOpenContainerEvent} decides (ALLOW keeps it, DENY
     * closes it), by default the container's own {@code canInteractWith}.
     */
    /**
     * A player's chat line reaches the server: posts {@code ServerChatEvent}; the (possibly rewritten) component to broadcast, or null when a
     * handler cancelled the message.
     */
    public static legacyconnector.v1_7_10.net.minecraft.util.ChatComponentTranslation onServerChatEvent(
            legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer net, String raw,
            legacyconnector.v1_7_10.net.minecraft.util.ChatComponentTranslation comp) {
        var event = new legacyconnector.v1_7_10.net.minecraftforge.event.ServerChatEvent(net.playerEntity, raw, comp);
        if (MinecraftForge.EVENT_BUS.post(event)) return null;
        return event.component;
    }

    /**
     * Forge's wrapper around an item's use on a block. The block placement events of the use (the snapshots Forge recorded, and
     * {@code BlockEvent.PlaceEvent}) are posted by the modern game around the use itself, so this runs the item's own use.
     */
    public static boolean onPlaceItemIntoWorld(ItemStack stack, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player,
            legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        return stack.tryPlaceItemIntoWorld(player, world, x, y, z, side, hitX, hitY, hitZ);
    }

    /** A note block was retuned: posts {@code NoteBlockEvent.Change}; false (and the old note restored) when cancelled. */
    public static boolean onNoteChange(legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityNote te, byte old) {
        var event = new legacyconnector.v1_7_10.net.minecraftforge.event.world.NoteBlockEvent.Change(te.getWorldObj(), te.xCoord, te.yCoord,
                te.zCoord, te.getBlockMetadata(), old, te.note);
        if (MinecraftForge.EVENT_BUS.post(event)) {
            te.note = old;
            return false;
        }
        te.note = (byte) event.getVanillaNoteId();
        return true;
    }

    public static boolean canInteractWith(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player,
            legacyconnector.v1_7_10.net.minecraft.inventory.Container openContainer) {
        var event = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerOpenContainerEvent(player, openContainer);
        MinecraftForge.EVENT_BUS.post(event);
        return switch (event.getResult()) {
            case ALLOW -> true;
            case DENY -> false;
            default -> event.canInteractWith;
        };
    }

    /** Forge's URL pattern for chat links: an optional scheme, an IPv4 address or a domain, an optional port and a path. */
    static final java.util.regex.Pattern URL_PATTERN = java.util.regex.Pattern.compile(
            "((?:[a-z0-9]{2,}:\\/\\/)?(?:(?:[0-9]{1,3}\\.){3}[0-9]{1,3}|(?:[-\\w_\\.]{1,}\\.[a-z]{2,}?))(?::[0-9]{1,5})?.*?(?=[!\"§ \n]|$))",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    /** A chat message whose URLs are clickable links (scheme-less ones open as {@code http://}). */
    public static legacyconnector.v1_7_10.net.minecraft.util.IChatComponent newChatWithLinks(String string) {
        legacyconnector.v1_7_10.net.minecraft.util.IChatComponent chat = new legacyconnector.v1_7_10.net.minecraft.util.ChatComponentText("");
        java.util.regex.Matcher matcher = URL_PATTERN.matcher(string);
        int lastEnd = 0;
        while (matcher.find()) {
            int start = matcher.start();
            int end = matcher.end();
            String part = string.substring(lastEnd, start);
            if (!part.isEmpty()) chat.appendText(part);
            lastEnd = end;
            String url = string.substring(start, end);
            legacyconnector.v1_7_10.net.minecraft.util.IChatComponent link = new legacyconnector.v1_7_10.net.minecraft.util.ChatComponentText(url);
            try {
                if (new java.net.URI(url).getScheme() == null) url = "http://" + url;
            } catch (java.net.URISyntaxException e) {
                chat.appendText(url);
                continue;
            }
            link.getChatStyle().setChatClickEvent(new legacyconnector.v1_7_10.net.minecraft.event.ClickEvent(
                    legacyconnector.v1_7_10.net.minecraft.event.ClickEvent.Action.OPEN_URL, url));
            chat.appendSibling(link);
        }
        String rest = string.substring(lastEnd);
        if (!rest.isEmpty()) chat.appendText(rest);
        return chat;
    }

    /**
     * Posts {@code AnvilUpdateEvent} for an anvil's inputs. False when a handler cancelled (no output) or supplied its own
     * output, which is then put in {@code outputSlot} with its costs; true lets the anvil compute the vanilla result.
     */
    public static boolean onAnvilChange(legacyconnector.v1_7_10.net.minecraft.inventory.ContainerRepair container, ItemStack left, ItemStack right,
            legacyconnector.v1_7_10.net.minecraft.inventory.IInventory outputSlot, String name, int baseCost) {
        var event = new legacyconnector.v1_7_10.net.minecraftforge.event.AnvilUpdateEvent(left, right, name, baseCost);
        if (MinecraftForge.EVENT_BUS.post(event)) return false;
        if (event.output == null) return true;
        outputSlot.setInventorySlotContents(0, event.output);
        container.maximumCost = event.cost;
        container.mcc$setMaterialCost(event.materialCost);
        return false;
    }

    /**
     * Posts {@code AnvilRepairEvent} when a player takes an anvil's result; the chance the anvil is damaged. As in Forge
     * 1.7.10 the event is built as {@code (player, left, right, output)}, so its {@code output}, {@code left} and
     * {@code right} fields hold the left input, the right input and the output: listeners written for 1.7.10 expect that.
     */
    public static float onAnvilRepair(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, ItemStack output, ItemStack left, ItemStack right) {
        var event = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.AnvilRepairEvent(player, left, right, output);
        MinecraftForge.EVENT_BUS.post(event);
        return event.breakChance;
    }
}
