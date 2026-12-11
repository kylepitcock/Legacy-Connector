package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.EventBus;
import legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.PlayerEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.TickEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLServerAboutToStartEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLServerStartedEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLServerStartingEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLServerStoppedEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.common.event.FMLServerStoppingEvent;
import legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_7_10.net.minecraft.util.DamageSource;
import legacyconnector.v1_7_10.net.minecraft.util.EntityDamageSource;
import legacyconnector.v1_7_10.net.minecraft.util.EntityDamageSourceIndirect;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.WorldProvider;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.EntityJoinWorldEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingAttackEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingDeathEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingDropsEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.EntityInteractEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingFallEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingHurtEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.ItemTooltipEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerInteractEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.world.BlockEvent;
import legacyconnector.v1_7_10.net.minecraftforge.event.world.WorldEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.kylepitcock.legacyconnector.v1_7_10.Platform1710;

/**
 * Feeds NeoForge game events into the 1.7.10 event buses ({@code MinecraftForge.EVENT_BUS} for gameplay,
 * {@code FMLCommonHandler.instance().bus()} for ticks and player connection events), and writes legacy results
 * (cancellation, modified damage, allow/deny decisions) back into the modern event.
 *
 * <p>Legacy event objects are only built if a legacy listener exists for that event type.</p>
 */
public final class EventBridge1710 {
    /** Victims whose legacy LivingHurtEvent is being handled right now (value: the damage that is being posted), see the incoming-damage listener. */
    private static final ThreadLocal<java.util.IdentityHashMap<net.minecraft.world.entity.LivingEntity, Float>> HURT_ACTIVE = ThreadLocal.withInitial(java.util.IdentityHashMap::new);

    private EventBridge1710() {}

    /** Players whose data file NeoForge reported loading since they last logged in. */
    private static final java.util.Set<String> LOADED_FROM_FILE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Vanilla shears, or a legacy item that is (extends) the shim's ItemShears or declares the "shears" tool class. */
    private static boolean isShears(net.minecraft.world.item.ItemStack stack) {
        var item = stack.getItem();
        if (item instanceof net.minecraft.world.item.ShearsItem) return true;
        if (!(item instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemHolder h)
                || !(h.legacyItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.Item legacy)) return false;
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemShears) return true;
        try {
            var classes = legacy.getToolClasses(ItemStack.mcc$wrap(stack));
            return classes != null && classes.contains("shears");
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * 1.7.10's ItemBow.onPlayerStoppedUsing posted ArrowLooseEvent before it looked for arrows, so handlers fire with mod ammo only
     * (Thaumcraft's elemental arrows); the modern ArrowLooseEvent fires only when the bow has vanilla ammo. Called from
     * {@code BowItemLegacyLooseMixin} at the start of the vanilla release: true when a legacy handler cancelled it. The (possibly
     * changed) charge is handed to the modern ArrowLooseEvent that follows when there is vanilla ammo.
     */
    public static boolean mcc$arrowLoose(net.minecraft.world.item.ItemStack bow, net.minecraft.world.entity.player.Player p, int charge) {
        LOOSE_CHARGE.remove();
        if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.ArrowLooseEvent.class)) return false;
        var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.ArrowLooseEvent(player(p), ItemStack.mcc$wrap(bow), charge);
        if (forge().post(legacy)) return true;
        if (legacy.charge != charge) LOOSE_CHARGE.set(legacy.charge);
        return false;
    }

    private static final ThreadLocal<Integer> LOOSE_CHARGE = new ThreadLocal<>();

    private static EventBus forge() {
        return MinecraftForge.EVENT_BUS;
    }

    private static EventBus fml() {
        return FMLCommonHandler.instance().bus();
    }

    private static boolean wants(EventBus bus, Class<? extends Event> type) {
        return bus.mcc$hasListeners(type);
    }

    public static void register(IEventBus gameBus) {
        // the legacy ore names learn the modern ore blocks once the tags are there
        gameBus.addListener(net.neoforged.bus.api.EventPriority.LOW,
                (net.neoforged.neoforge.event.TagsUpdatedEvent e) -> OreDictBridge.publishModernOres());
        // ---- FML bus: ticks
        gameBus.addListener((ServerTickEvent.Pre e) -> {
            if (wants(fml(), TickEvent.ServerTickEvent.class)) fml().post(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
        });
        gameBus.addListener((ServerTickEvent.Post e) -> {
            if (wants(fml(), TickEvent.ServerTickEvent.class)) fml().post(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        });
        gameBus.addListener((LevelTickEvent.Pre e) -> worldTick(e.getLevel(), TickEvent.Phase.START));
        gameBus.addListener((LevelTickEvent.Post e) -> worldTick(e.getLevel(), TickEvent.Phase.END));
        gameBus.addListener((PlayerTickEvent.Pre e) -> {
            if (wants(fml(), TickEvent.PlayerTickEvent.class)) fml().post(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, player(e.getEntity())));
        });
        gameBus.addListener((PlayerTickEvent.Post e) -> armorTick(e.getEntity()));
        gameBus.addListener((PlayerTickEvent.Post e) -> {
            if (wants(fml(), TickEvent.PlayerTickEvent.class)) fml().post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player(e.getEntity())));
        });

        // ---- Forge bus: player data files (Thaumcraft keeps research in <uuid>.thaum next to the player's .dat)
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.LoadFromFile e) -> {
            LOADED_FROM_FILE.add(e.getPlayerUUID());
            if (wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.LoadFromFile.class)) {
                forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.LoadFromFile(player(e.getEntity()),
                        e.getPlayerDirectory(), e.getPlayerUUID()));
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.SaveToFile e) -> {
            if (wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.SaveToFile.class)) {
                forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.SaveToFile(player(e.getEntity()),
                        e.getPlayerDirectory(), e.getPlayerUUID()));
            }
        });

        // ---- FML bus: players
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            // The single-player host's data comes from level.dat, which fires no LoadFromFile; Forge 1.7.10 fired it for the host
            // too, and mods load their own player files there (Thaumcraft's research and starting entries).
            if (!LOADED_FROM_FILE.remove(e.getEntity().getStringUUID()) && e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp
                    && wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.LoadFromFile.class)) {
                java.io.File dir = sp.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).toFile();
                forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.LoadFromFile(player(sp), dir, sp.getStringUUID()));
            }
            // FML 1.7.10 completed the connection's handshake (channel pipelines told) and fired the connection event just
            // before the login event
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp && sp.connection != null) {
                var manager = legacyconnector.v1_7_10.net.minecraft.network.NetworkManager.mcc$of(sp.connection.getConnection());
                var handler = new legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer(
                        (legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP) player(sp));
                FmlChannelBridge.fireHandshake(legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side.SERVER,
                        legacyconnector.v1_7_10.cpw.mods.fml.common.network.handshake.NetworkDispatcher.get(manager), handler);
                if (wants(fml(), legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ServerConnectionFromClientEvent.class)) {
                    fml().post(new legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ServerConnectionFromClientEvent(handler, manager));
                }
            }
            legacyconnector.v1_7_10.net.minecraftforge.common.UsernameCache.setUsername(e.getEntity().getUUID(), e.getEntity().getGameProfile().getName());
            if (wants(fml(), PlayerEvent.PlayerLoggedInEvent.class)) fml().post(new PlayerEvent.PlayerLoggedInEvent(player(e.getEntity())));
            notifyFailures(e.getEntity());
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (wants(fml(), PlayerEvent.PlayerLoggedOutEvent.class)) fml().post(new PlayerEvent.PlayerLoggedOutEvent(player(e.getEntity())));
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp && sp.connection != null
                    && wants(fml(), legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ServerDisconnectionFromClientEvent.class)) {
                fml().post(new legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ServerDisconnectionFromClientEvent(
                        new legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer((legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP) player(sp)),
                        legacyconnector.v1_7_10.net.minecraft.network.NetworkManager.mcc$of(sp.connection.getConnection())));
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e) -> {
            if (wants(fml(), PlayerEvent.PlayerRespawnEvent.class)) fml().post(new PlayerEvent.PlayerRespawnEvent(player(e.getEntity())));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (wants(fml(), PlayerEvent.PlayerChangedDimensionEvent.class)) {
                fml().post(new PlayerEvent.PlayerChangedDimensionEvent(player(e.getEntity()), WorldProvider.dimensionId(e.getFrom()), WorldProvider.dimensionId(e.getTo())));
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent e) -> {
            if (wants(fml(), PlayerEvent.ItemCraftedEvent.class)) {
                // Legacy handlers (Grimoire of Gaia's ICraftingHandler) read the grid: hand them the real crafting container.
                legacyconnector.v1_7_10.net.minecraft.inventory.IInventory matrix = e.getInventory() instanceof net.minecraft.world.inventory.CraftingContainer cc
                        ? new legacyconnector.v1_7_10.net.minecraft.inventory.InventoryCrafting(cc) : null;
                fml().post(new PlayerEvent.ItemCraftedEvent(player(e.getEntity()), ItemStack.mcc$wrap(e.getCrafting()), matrix));
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemSmeltedEvent e) -> {
            if (wants(fml(), PlayerEvent.ItemSmeltedEvent.class)) {
                fml().post(new PlayerEvent.ItemSmeltedEvent(player(e.getEntity()), ItemStack.mcc$wrap(e.getSmelting())));
            }
        });
        gameBus.addListener((ItemEntityPickupEvent.Post e) -> {
            if (wants(fml(), PlayerEvent.ItemPickupEvent.class)) {
                fml().post(new PlayerEvent.ItemPickupEvent(player(e.getPlayer()), (EntityItem) EntityBridge.wrap(e.getItemEntity())));
            }
        });

        // ---- Forge bus: interaction
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
            if (!wants(forge(), PlayerInteractEvent.class)) return;
            var p = e.getPos();
            PlayerInteractEvent legacy = new PlayerInteractEvent(player(e.getEntity()), PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
                    p.getX(), p.getY(), p.getZ(), e.getFace() == null ? -1 : e.getFace().get3DDataValue(), World.mcc$wrap(e.getLevel()));
            forge().post(legacy);
            if (legacy.isCanceled()) e.setCanceled(true);
            e.setUseBlock(tri(legacy.useBlock));
            e.setUseItem(tri(legacy.useItem));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) -> {
            if (!wants(forge(), PlayerInteractEvent.class)) return;
            var p = e.getEntity().blockPosition();
            PlayerInteractEvent legacy = new PlayerInteractEvent(player(e.getEntity()), PlayerInteractEvent.Action.RIGHT_CLICK_AIR,
                    p.getX(), p.getY(), p.getZ(), -1, World.mcc$wrap(e.getLevel()));
            forge().post(legacy);
            if (legacy.isCanceled() || legacy.useItem == Event.Result.DENY) e.setCanceled(true);
        });
        // 1.7.10 fired RIGHT_CLICK_AIR on the client for an empty hand too (Fisk's Heroes shoots Spider-Man's web lines on it)
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickEmpty e) -> {
            if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !wants(forge(), PlayerInteractEvent.class)) return;
            var p = e.getEntity().blockPosition();
            forge().post(new PlayerInteractEvent(player(e.getEntity()), PlayerInteractEvent.Action.RIGHT_CLICK_AIR,
                    p.getX(), p.getY(), p.getZ(), -1, World.mcc$wrap(e.getLevel())));
        });
        // 1.7.10's ItemBucket posted FillBucketEvent for every bucket use (Aether II lights its portal with a water bucket on glowstone);
        // 1.21.1 has no such event, so a vanilla bucket's right click asks the legacy handlers with the block the bucket would hit
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) -> {
            if (!(e.getItemStack().getItem() instanceof net.minecraft.world.item.BucketItem bucket)
                    || !wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.FillBucketEvent.class)) return;
            var player = e.getEntity();
            var level = e.getLevel();
            boolean empty = bucket == net.minecraft.world.item.Items.BUCKET;
            var from = player.getEyePosition();
            var to = from.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
            var hit = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.OUTLINE,
                    empty ? net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY : net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
            var p = hit.getBlockPos();
            var loc = hit.getLocation();
            var mop = new legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition(p.getX(), p.getY(), p.getZ(), hit.getDirection().get3DDataValue(),
                    legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(loc.x, loc.y, loc.z));
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.FillBucketEvent(player(player),
                    legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(e.getItemStack()), World.mcc$wrap(level), mop);
            forge().post(legacy);
            if (legacy.isCanceled()) {
                e.setCanceled(true);
            } else if (legacy.getResult() == Event.Result.ALLOW && legacy.result != null) {
                e.setCanceled(true);
                if (!player.getAbilities().instabuild) {
                    var inHand = e.getItemStack();
                    var filled = legacy.result.mcc$modern();
                    inHand.shrink(1);
                    if (inHand.isEmpty()) player.setItemInHand(e.getHand(), filled);
                    else if (!player.getInventory().add(filled)) player.drop(filled, false);
                }
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) -> {
            if (!wants(forge(), PlayerInteractEvent.class)) return;
            var p = e.getPos();
            PlayerInteractEvent legacy = new PlayerInteractEvent(player(e.getEntity()), PlayerInteractEvent.Action.LEFT_CLICK_BLOCK,
                    p.getX(), p.getY(), p.getZ(), e.getFace() == null ? -1 : e.getFace().get3DDataValue(), World.mcc$wrap(e.getLevel()));
            forge().post(legacy);
            if (legacy.isCanceled()) e.setCanceled(true);
        });

        // ---- Forge bus: blocks and worlds
        gameBus.addListener((net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) -> {
            BlockEvent.BreakEvent pending = legacyconnector.v1_7_10.net.minecraftforge.common.ForgeHooks.mcc$takePendingBreak();
            if (!wants(forge(), BlockEvent.BreakEvent.class)) return;
            var p = e.getPos();
            if (pending != null) {
                if (e.isCanceled()) pending.setCanceled(true);
                if (forge().post(pending)) e.setCanceled(true);
                else if (e.isCanceled()) pending.setCanceled(true);
                return;
            }
            BlockEvent.BreakEvent legacy = new BlockEvent.BreakEvent(p.getX(), p.getY(), p.getZ(), World.mcc$wrap(e.getLevel()),
                    BlockBridge.legacyBlock(e.getState()), BlockBridge.legacyMeta(e.getState()), player(e.getPlayer()));
            if (forge().post(legacy)) e.setCanceled(true);
        });
        // Forge's Item.onBlockStartBreak (NeoForge dropped the hook): after the break event, true cancels the break. Thaumcraft's elemental
        // axe fells the tree, the shovel and the crusher dig areas, Tinkers' hammers... Blocks legacy code breaks itself are no new start.
        gameBus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) -> {
            if (e.isCanceled() || START_BREAK.get() || legacyconnector.v1_7_10.net.minecraftforge.common.ForgeHooks.mcc$inLegacyBreak()
                    || !(e.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            var stack = sp.getMainHandItem();
            if (stack.isEmpty() || !(stack.getItem() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemHolder holder)
                    || !(holder.legacyItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.Item item)) return;
            START_BREAK.set(true);
            try {
                if (org.kylepitcock.legacyconnector.v1_7_10.adapter.ItemCallbacks.blockStartBreak(item, stack, e.getPos(), sp)) e.setCanceled(true);
            } finally {
                START_BREAK.set(false);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) -> {
            if (!wants(forge(), BlockEvent.PlaceEvent.class) || !(e.getEntity() instanceof net.minecraft.world.entity.player.Player pl)) return;
            var p = e.getPos();
            BlockEvent.PlaceEvent legacy = new BlockEvent.PlaceEvent(p.getX(), p.getY(), p.getZ(), World.mcc$wrap(e.getLevel()),
                    BlockBridge.legacyBlock(e.getPlacedBlock()), BlockBridge.legacyMeta(e.getPlacedBlock()), BlockBridge.legacyBlock(e.getPlacedAgainst()),
                    player(pl), ItemStack.mcc$wrap(pl.getMainHandItem()));
            if (forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.BlockDropsEvent e) -> {
            var p = e.getPos();
            // Shears on a block that is shearable the legacy way (leaves, tall grass, vines) drop what the block says.
            if (isShears(e.getTool())
                    && BlockBridge.legacyBlock(e.getState()) instanceof legacyconnector.v1_7_10.net.minecraftforge.common.IShearable shearable) {
                try {
                    var view = BlockAccessView.of(e.getLevel());
                    ItemStack tool = ItemStack.mcc$wrap(e.getTool());
                    if (shearable.isShearable(tool, view, p.getX(), p.getY(), p.getZ())) {
                        var sheared = shearable.onSheared(tool, view, p.getX(), p.getY(), p.getZ(), 0);
                        e.getDrops().clear();
                        if (sheared != null) {
                            for (ItemStack s : sheared) {
                                var modern = s == null ? net.minecraft.world.item.ItemStack.EMPTY : s.mcc$modern();
                                if (!modern.isEmpty()) e.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(e.getLevel(), p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D, modern));
                            }
                        }
                    }
                } catch (RuntimeException | LinkageError ex) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Shears").warn("Shearing {} failed: {}", e.getState(), ex.toString());
                }
            }
            if (!wants(forge(), BlockEvent.HarvestDropsEvent.class)) return;
            java.util.ArrayList<ItemStack> stacks = new java.util.ArrayList<>();
            for (var item : e.getDrops()) stacks.add(ItemStack.mcc$wrap(item.getItem()));
            boolean silk = false;
            BlockEvent.HarvestDropsEvent legacy = new BlockEvent.HarvestDropsEvent(p.getX(), p.getY(), p.getZ(), World.mcc$wrap(e.getLevel()),
                    BlockBridge.legacyBlock(e.getState()), BlockBridge.legacyMeta(e.getState()), 0, 1.0F, stacks,
                    e.getBreaker() instanceof net.minecraft.world.entity.player.Player pl ? player(pl) : null, silk);
            forge().post(legacy);
            // Handlers edit the list of stacks; the modern drops are rebuilt from it.
            e.getDrops().clear();
            for (ItemStack s : legacy.drops) {
                if (s == null) continue;
                var modern = s.mcc$modern();
                if (modern.isEmpty() || legacy.dropChance < 1.0F && e.getLevel().random.nextFloat() > legacy.dropChance) continue;
                e.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(e.getLevel(), p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D, modern));
            }
        });
        // Bone meal, as 1.7.10's ItemDye.applyBonemeal: the legacy BonemealEvent first (handlers grow the block and answer ALLOW),
        // then a legacy IGrowable block (Thaumcraft's greatwood/silverwood saplings) is fertilized directly.
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.BonemealEvent e) -> {
            var block = BlockBridge.legacyBlock(e.getState());
            var p = e.getPos();
            World world = World.mcc$wrap(e.getLevel());
            if (wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.BonemealEvent.class)) {
                var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.BonemealEvent(player(e.getPlayer()), world,
                        block, p.getX(), p.getY(), p.getZ());
                if (forge().post(legacy)) {
                    e.setCanceled(true);
                    return;
                }
                if (legacy.getResult() == Event.Result.ALLOW) {
                    // a canceled event's item is not consumed by the game: 1.7.10 used one bone meal on ALLOW
                    if (!e.getLevel().isClientSide) e.getStack().shrink(1);
                    e.setSuccessful(true);
                    e.setCanceled(true);
                    return;
                }
            }
            if (block instanceof legacyconnector.v1_7_10.net.minecraft.block.IGrowable growable && !(e.getState().getBlock() instanceof net.minecraft.world.level.block.BonemealableBlock)) {
                boolean remote = e.getLevel().isClientSide;
                if (growable.canFertilize(world, p.getX(), p.getY(), p.getZ(), remote)) {
                    if (!remote && growable.shouldFertilize(world, world.rand, p.getX(), p.getY(), p.getZ())) {
                        growable.fertilize(world, world.rand, p.getX(), p.getY(), p.getZ());
                    }
                    if (!remote) e.getStack().shrink(1);
                    e.setSuccessful(true);
                }
                e.setCanceled(true);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed.class)) return;
            var pos = e.getPosition().orElse(net.minecraft.core.BlockPos.ZERO);
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed(player(e.getEntity()),
                    BlockBridge.legacyBlock(e.getState()), BlockBridge.legacyMeta(e.getState()), e.getOriginalSpeed(), pos.getX(), pos.getY(), pos.getZ());
            if (forge().post(legacy)) e.setCanceled(true);
            else e.setNewSpeed(legacy.newSpeed);
        });
        // 1.7.10's ItemBow.onItemRightClick posted ArrowNockEvent before it looked for arrows; the modern counterpart is NeoForge's
        // ArrowNockEvent from BowItem.use (also before the ammo check). Not the item-use Start event: a handler that draws the bow itself
        // calls setItemInUse, which starts the use again and would re-post the legacy event forever (#225).
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.ArrowNockEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.ArrowNockEvent.class)) return;
            var p = e.getEntity();
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.ArrowNockEvent(player(p), ItemStack.mcc$wrap(e.getBow()));
            if (!forge().post(legacy)) return;
            var out = legacy.result == null ? net.minecraft.world.item.ItemStack.EMPTY : legacy.result.mcc$modern();
            if (out == null) out = net.minecraft.world.item.ItemStack.EMPTY;
            e.setAction(p.isUsingItem() ? net.minecraft.world.InteractionResultHolder.consume(out) : net.minecraft.world.InteractionResultHolder.fail(out));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.ArrowLooseEvent e) -> {
            Integer charge = LOOSE_CHARGE.get();
            if (charge == null) return;
            LOOSE_CHARGE.remove();
            e.setCharge(charge);
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.BlockEvent.BlockToolModificationEvent e) -> {
            if (e.getItemAbility() != net.neoforged.neoforge.common.ItemAbilities.HOE_TILL || e.isSimulated() || e.getPlayer() == null
                    || !(e.getLevel() instanceof net.minecraft.world.level.Level level)
                    || !wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.UseHoeEvent.class)) return;
            var p = e.getPos();
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.UseHoeEvent(player(e.getPlayer()),
                    ItemStack.mcc$wrap(e.getHeldItemStack()), World.mcc$wrap(level), p.getX(), p.getY(), p.getZ());
            if (forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.EntityTeleportEvent.EnderEntity e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.EnderTeleportEvent.class)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.EnderTeleportEvent((EntityLivingBase) EntityBridge.wrap(e.getEntityLiving()),
                    e.getTargetX(), e.getTargetY(), e.getTargetZ(), 0.0F);
            if (forge().post(legacy)) {
                e.setCanceled(true);
            } else {
                e.setTargetX(legacy.targetX);
                e.setTargetY(legacy.targetY);
                e.setTargetZ(legacy.targetZ);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.ServerChatEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.ServerChatEvent.class)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.ServerChatEvent(
                    (legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP) EntityBridge.wrap(e.getPlayer()), e.getRawText(), null);
            if (forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.item.ItemTossEvent.class)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.item.ItemTossEvent((EntityItem) EntityBridge.wrap(e.getEntity()), player(e.getPlayer()));
            if (forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((ItemEntityPickupEvent.Pre e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.EntityItemPickupEvent.class)) return;
            // an item entity that was merged away has an empty stack; 1.7.10 never reported those, and handlers read the stack unchecked
            if (e.getItemEntity().getItem().isEmpty()) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.EntityItemPickupEvent(player(e.getPlayer()), (EntityItem) EntityBridge.wrap(e.getItemEntity()));
            if (forge().post(legacy) || legacy.getResult() == Event.Result.DENY) e.setCanPickup(net.neoforged.neoforge.common.util.TriState.FALSE);
            else if (legacy.getResult() == Event.Result.ALLOW) e.setCanPickup(net.neoforged.neoforge.common.util.TriState.TRUE);
        });
        gameBus.addListener((net.neoforged.neoforge.event.AnvilUpdateEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.AnvilUpdateEvent.class)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.AnvilUpdateEvent(ItemStack.mcc$wrap(e.getLeft()), ItemStack.mcc$wrap(e.getRight()),
                    e.getName(), (int) e.getCost());
            if (forge().post(legacy)) {
                e.setCanceled(true);
            } else if (legacy.output != null) {
                e.setOutput(legacy.output.mcc$modern());
                e.setCost((long) legacy.cost);
                e.setMaterialCost(legacy.materialCost);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Load e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkEvent.Load.class) || !(e.getLevel() instanceof net.minecraft.world.level.Level level)) return;
            // the chunk is not fetchable yet while its load event runs: chest views must not fill loot tables (setChanged would wait for it)
            legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest.MCC_CHUNK_LOADING.set(Boolean.TRUE);
            try {
                var event = new legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkEvent.Load(new legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk(World.mcc$wrap(level), e.getChunk()));
                TerrainEvents1710.exclusive(() -> forge().post(event));
            } finally {
                legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest.MCC_CHUNK_LOADING.set(Boolean.FALSE);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkEvent.Unload e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkEvent.Unload.class) || !(e.getLevel() instanceof net.minecraft.world.level.Level level)) return;
            var event = new legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkEvent.Unload(new legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk(World.mcc$wrap(level), e.getChunk()));
            TerrainEvents1710.exclusive(() -> forge().post(event));
        });
        // a sapling of the modern game grows a tree: the legacy terrain bus may veto it (Forge's SaplingGrowTreeEvent, which also gated the vanilla saplings)
        gameBus.addListener((net.neoforged.neoforge.event.level.BlockGrowFeatureEvent e) -> {
            var bus = legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.TERRAIN_GEN_BUS;
            if (!wants(bus, legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.SaplingGrowTreeEvent.class)
                    || !(e.getLevel() instanceof net.minecraft.world.level.Level level)) return;
            var at = e.getPos();
            var event = new legacyconnector.v1_7_10.net.minecraftforge.event.terraingen.SaplingGrowTreeEvent(World.mcc$wrap(level),
                    new java.util.Random(e.getRandom().nextLong()), at.getX(), at.getY(), at.getZ());
            bus.post(event);
            if (event.getResult() == Event.Result.DENY) e.setCanceled(true);
        });
        // like Save: hook the modern event only once a 1.7.10 mod listens (other mods, ByePregen and C2ME among them, look for ChunkDataEvent listeners)
        forge().mcc$whenListened(legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkDataEvent.Load.class, () -> gameBus.addListener((net.neoforged.neoforge.event.level.ChunkDataEvent.Load e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkDataEvent.Load.class) || !(e.getLevel() instanceof net.minecraft.world.level.Level level)) return;
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkDataEvent.Load(
                    new legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk(World.mcc$wrap(level), e.getChunk()),
                    new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound(e.getData())));
        }));
        // a modern ChunkDataEvent.Save listener makes C2ME turn off optimizations: only hook it once a 1.7.10 mod listens
        forge().mcc$whenListened(legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkDataEvent.Save.class, () -> gameBus.addListener((net.neoforged.neoforge.event.level.ChunkDataEvent.Save e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkDataEvent.Save.class) || !(e.getLevel() instanceof net.minecraft.world.level.Level level)
                    // a chunk still generating never got its load event, but one a legacy provider made is a whole chunk to its mod
                    || !(e.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk) && !legacyTerrain(level, e.getChunk())) return;
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkDataEvent.Save(
                    new legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk(World.mcc$wrap(level), e.getChunk()),
                    new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound(e.getData())));
        }));
        gameBus.addListener((net.neoforged.neoforge.event.level.ExplosionEvent.Start e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ExplosionEvent.Start.class)) return;
            World world = World.mcc$wrap(e.getLevel());
            if (forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.world.ExplosionEvent.Start(world, legacyExplosion(world, e.getExplosion())))) {
                e.setCanceled(true);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) -> explosionDetonate(e));
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn.class)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingSpawnEvent.CheckSpawn(
                    (EntityLivingBase) EntityBridge.wrap(e.getEntity()), World.mcc$wrap(e.getLevel()), (float) e.getX(), (float) e.getY(), (float) e.getZ());
            forge().post(legacy);
            if (legacy.getResult() == Event.Result.ALLOW) e.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.SUCCEED);
            else if (legacy.getResult() == Event.Result.DENY) e.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.PositionCheck.Result.FAIL);
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.ComputeFovModifierEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.FOVUpdateEvent.class)) return;
            if (!(player(e.getPlayer()) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.client.event.FOVUpdateEvent(player(e.getPlayer()) instanceof legacyconnector.v1_7_10.net.minecraft.client.entity.EntityPlayerSP sp ? sp : null, e.getFovModifier());
            forge().post(legacy);
            e.setNewFovModifier(legacy.newfov);
        });
        gameBus.addListener((LevelEvent.Load e) -> worldEvent(e.getLevel(), WorldEvent.Load::new));
        gameBus.addListener((LevelEvent.Unload e) -> worldEvent(e.getLevel(), WorldEvent.Unload::new));
        gameBus.addListener((LevelEvent.Save e) -> worldEvent(e.getLevel(), WorldEvent.Save::new));

        // ---- Forge bus: entities
        gameBus.addListener((EntityJoinLevelEvent e) -> {
            if (!wants(forge(), EntityJoinWorldEvent.class)) return;
            if (forge().post(new EntityJoinWorldEvent(EntityBridge.wrap(e.getEntity()), World.mcc$wrap(e.getLevel())))) e.setCanceled(true);
        });
        gameBus.addListener((EntityTickEvent.Pre e) -> {
            if (!(e.getEntity() instanceof LivingEntity l) || !wants(forge(), LivingEvent.LivingUpdateEvent.class)) return;
            EntityLivingBase view = (EntityLivingBase) EntityBridge.wrap(l);
            if (forge().post(new LivingEvent.LivingUpdateEvent(view))) e.setCanceled(true);
            view.mcc$syncPreviousEquipment();
        });
        gameBus.addListener((LivingIncomingDamageEvent e) -> {
            boolean attack = wants(forge(), LivingAttackEvent.class);
            boolean hurt = wants(forge(), LivingHurtEvent.class);
            if (!attack && !hurt) return;
            EntityLivingBase victim = (EntityLivingBase) EntityBridge.wrap(e.getEntity());
            DamageSource source = legacySource(e.getSource());
            if (attack && forge().post(new LivingAttackEvent(victim, source, e.getAmount()))) {
                e.setCanceled(true);
                return;
            }
            if (hurt) {
                // 1.7.10 posts LivingHurtEvent after it set the victim's hurt-resistance time and last damage, so a handler that damages the
                // victim again (a curse hitting it for extra) is turned away unless it hits harder; modern posts the incoming event before
                // that bookkeeping, so the handler would recurse until the stack overflowed.
                var active = HURT_ACTIVE.get();
                Float outer = active.get(e.getEntity());
                if (outer != null && e.getAmount() <= outer) {
                    e.setCanceled(true);
                    return;
                }
                active.put(e.getEntity(), e.getAmount());
                try {
                    LivingHurtEvent legacy = new LivingHurtEvent(victim, source, e.getAmount());
                    if (forge().post(legacy)) e.setCanceled(true);
                    else e.setAmount(legacy.ammount);
                } finally {
                    if (outer == null) active.remove(e.getEntity());
                    else active.put(e.getEntity(), outer);
                }
            }
        });
        // Forge's ISpecialArmor: worn pieces that absorb damage by their own rules (ProjectE's matter armour: 80% less damage, none from
        // lava, drowning or mobs) take their share before the modern armour maths runs on what is left.
        gameBus.addListener((LivingIncomingDamageEvent e) -> specialArmor(e));
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) -> wearLegacyArmor(e));
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
            if (!wants(forge(), LivingDeathEvent.class)) return;
            if (forge().post(new LivingDeathEvent((EntityLivingBase) EntityBridge.wrap(e.getEntity()), legacySource(e.getSource())))) e.setCanceled(true);
        });
        // a mob a mod moved into a proxy world (worldObj = its own WorldServer subclass, MineFactory's grinder) drops its loot and experience
        // there: the proxy's spawnEntityInWorld receives them, as the 1.7.10 death code spawned them through the entity's worldObj
        gameBus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) -> {
            var view = EntityBridge.knownView(e.getEntity());
            if (view == null || view.mcc$worldProxy == null) return;
            var proxy = view.mcc$worldProxy;
            for (var item : new ArrayList<>(e.getDrops())) {
                if (EntityBridge.wrap(item) instanceof EntityItem legacyItem) proxy.spawnEntityInWorld(legacyItem);
            }
            e.setCanceled(true);
        });
        gameBus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent e) -> {
            var view = EntityBridge.knownView(e.getEntity());
            if (view == null || view.mcc$worldProxy == null || e.getDroppedExperience() <= 0) return;
            var m = e.getEntity();
            view.mcc$worldProxy.spawnEntityInWorld(new legacyconnector.v1_7_10.net.minecraft.entity.item.EntityXPOrb(view.mcc$worldProxy, m.getX(), m.getY(), m.getZ(), e.getDroppedExperience()));
            e.setDroppedExperience(0);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) -> {
            if (!wants(forge(), LivingDropsEvent.class)) return;
            ArrayList<EntityItem> drops = new ArrayList<>();
            for (var item : e.getDrops()) if (EntityBridge.wrap(item) instanceof EntityItem legacyItem) drops.add(legacyItem);
            LivingDropsEvent legacy = new LivingDropsEvent((EntityLivingBase) EntityBridge.wrap(e.getEntity()), legacySource(e.getSource()), drops,
                    0, e.isRecentlyHit(), 0);
            if (forge().post(legacy)) {
                e.setCanceled(true);
                return;
            }
            // listeners may have removed drops or added their own: the modern list becomes what the legacy list holds
            e.getDrops().clear();
            for (EntityItem item : legacy.drops) {
                if (item != null && item.mcc$entity() instanceof net.minecraft.world.entity.item.ItemEntity modern) e.getDrops().add(modern);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start e) -> {
            var legacy = playerUse(e, 0);
            if (legacy != null && forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick e) -> {
            var legacy = playerUse(e, 1);
            if (legacy != null && forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Stop e) -> {
            var legacy = playerUse(e, 2);
            if (legacy != null && forge().post(legacy)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish e) -> {
            var legacy = playerUse(e, 3);
            if (legacy != null) forge().post(legacy);
        });
        // 1.7.10 posted Watch after the chunk packet was sent and mods send their tile entities' data from it (IC2's initial data):
        // NeoForge's Watch fires while the chunk is only queued (the client does not know it yet), its Sent fires right after the packet.
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkWatchEvent.Watch.class)) return;
            if (!(EntityBridge.wrap(e.getPlayer()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP player)) return;
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkWatchEvent.Watch(
                    new legacyconnector.v1_7_10.net.minecraft.world.ChunkCoordIntPair(e.getPos().x, e.getPos().z), player));
        });
        gameBus.addListener((net.neoforged.neoforge.event.level.ChunkWatchEvent.UnWatch e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkWatchEvent.UnWatch.class)) return;
            if (!(EntityBridge.wrap(e.getPlayer()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP player)) return;
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.world.ChunkWatchEvent.UnWatch(
                    new legacyconnector.v1_7_10.net.minecraft.world.ChunkCoordIntPair(e.getPos().x, e.getPos().z), player));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.Clone.class)) return;
            if (!(EntityBridge.wrap(e.getEntity()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer now)) return;
            if (!(EntityBridge.wrap(e.getOriginal()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer before)) return;
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerEvent.Clone(now, before, e.isWasDeath()));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) -> {
            if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player)) return;
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerDropsEvent.class)) return;
            if (!(EntityBridge.wrap(e.getEntity()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player)) return;
            ArrayList<EntityItem> drops = new ArrayList<>();
            for (var item : e.getDrops()) if (EntityBridge.wrap(item) instanceof EntityItem legacyItem) drops.add(legacyItem);
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerDropsEvent(player, legacySource(e.getSource()), drops, e.isRecentlyHit());
            if (forge().post(legacy)) {
                e.setCanceled(true);
                return;
            }
            e.getDrops().clear();
            for (EntityItem item : legacy.drops) {
                if (item != null && item.mcc$entity() instanceof net.minecraft.world.entity.item.ItemEntity modern) e.getDrops().add(modern);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerDestroyItemEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerDestroyItemEvent.class)) return;
            if (!(EntityBridge.wrap(e.getEntity()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player)) return;
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerDestroyItemEvent(player, ItemStack.mcc$wrap(e.getOriginal())));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) -> {
            var held = e.getItemStack();
            // Legacy shears shear entities through their own itemInteractionForEntity; this is for the vanilla shears.
            if (!(held.getItem() instanceof net.minecraft.world.item.ShearsItem) || e.getLevel().isClientSide()) return;
            if (e.getTarget() instanceof net.minecraft.world.entity.Shearable) return; // the modern entities shear themselves
            if (!(EntityBridge.wrap(e.getTarget()) instanceof legacyconnector.v1_7_10.net.minecraftforge.common.IShearable shearable)) return;
            try {
                var target = e.getTarget();
                var view = World.mcc$wrap(e.getLevel());
                ItemStack tool = ItemStack.mcc$wrap(held);
                int x = target.getBlockX();
                int y = target.getBlockY();
                int z = target.getBlockZ();
                if (!shearable.isShearable(tool, view, x, y, z)) return;
                var sheared = shearable.onSheared(tool, view, x, y, z, 0);
                if (sheared != null) {
                    for (ItemStack s : sheared) {
                        var modern = s == null ? net.minecraft.world.item.ItemStack.EMPTY : s.mcc$modern();
                        if (modern.isEmpty()) continue;
                        var drop = new net.minecraft.world.entity.item.ItemEntity(e.getLevel(), target.getX(), target.getY() + 1.0D, target.getZ(), modern);
                        drop.setDeltaMovement((e.getLevel().random.nextFloat() - e.getLevel().random.nextFloat()) * 0.1F, e.getLevel().random.nextFloat() * 0.05F,
                                (e.getLevel().random.nextFloat() - e.getLevel().random.nextFloat()) * 0.1F);
                        e.getLevel().addFreshEntity(drop);
                    }
                }
                held.hurtAndBreak(1, e.getEntity(), net.minecraft.world.entity.EquipmentSlot.MAINHAND);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                e.setCanceled(true);
            } catch (RuntimeException | LinkageError ex) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Shears").warn("Shearing {} failed: {}", e.getTarget(), ex.toString());
            }
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) -> {
            if (!wants(forge(), EntityInteractEvent.class)) return;
            if (forge().post(new EntityInteractEvent(player(e.getEntity()), EntityBridge.wrap(e.getTarget())))) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingFallEvent e) -> {
            if (!wants(forge(), LivingFallEvent.class)) return;
            LivingFallEvent legacy = new LivingFallEvent((EntityLivingBase) EntityBridge.wrap(e.getEntity()), e.getDistance());
            if (forge().post(legacy)) e.setCanceled(true);
            else e.setDistance(legacy.distance);
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) -> {
            if (!wants(forge(), LivingEvent.LivingJumpEvent.class)) return;
            if (EntityBridge.wrap(e.getEntity()) instanceof EntityLivingBase living) {
                forge().post(new LivingEvent.LivingJumpEvent(living));
            }
        });

        gameBus.addListener((net.neoforged.neoforge.event.entity.living.LivingHealEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingHealEvent.class)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingHealEvent((EntityLivingBase) EntityBridge.wrap(e.getEntity()), e.getAmount());
            if (forge().post(legacy)) e.setCanceled(true);
            else e.setAmount(legacy.amount);
        });

        // ---- server lifecycle -> @Mod.EventHandler methods
        gameBus.addListener((ServerAboutToStartEvent e) -> Platform1710.dispatchAll(m -> new FMLServerAboutToStartEvent(MinecraftServer.mcc$wrap(e.getServer()))));
        gameBus.addListener((ServerStartingEvent e) -> Platform1710.dispatchAll(m -> new FMLServerStartingEvent(MinecraftServer.mcc$wrap(e.getServer()))));
        gameBus.addListener((ServerStartedEvent e) -> Platform1710.dispatchAll(m -> new FMLServerStartedEvent()));
        gameBus.addListener((ServerStoppingEvent e) -> Platform1710.dispatchAll(m -> new FMLServerStoppingEvent()));
        gameBus.addListener((ServerStoppedEvent e) -> Platform1710.dispatchAll(m -> new FMLServerStoppedEvent()));
        // DragonAPI's own events, which its coremod posted from patched vanilla code (mod-specific, removable)
        org.kylepitcock.legacyconnector.v1_7_10.compat.dragonapi.DragonApiEvents.register(gameBus);
        CoremodSites.register(gameBus); // hooks of legacy coremods in Minecraft's own classes, replayed generically
        org.kylepitcock.legacyconnector.v1_7_10.compat.fiskheroes.FiskHeroesHooks.register(gameBus);
    }

    /**
     * FML's RenderTickEvent.Phase.START: posted at {@code RenderFrameEvent.Pre}, before world &amp; camera rendering, so
     * mods that steer entities or update camera/render-view state here take effect in the same frame.
     */
    public static void renderTickStart(float partial) {
        frameShiftY = 0;
        if (!wants(fml(), TickEvent.RenderTickEvent.class)) return;
        try {
            fml().post(new TickEvent.RenderTickEvent(TickEvent.Phase.START, partial));
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Hud").warn("A render tick handler failed: {}", e.toString());
        }
    }

    /**
     * Fallback for FML's RenderTickEvent.Phase.END when no HUD pass ran (e.g., while a screen is open).
     */
    public static void renderTickEndNoGui(float partial) {
        if (!wants(fml(), TickEvent.RenderTickEvent.class)) return;
        try {
            fml().post(new TickEvent.RenderTickEvent(TickEvent.Phase.END, partial));
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Hud").warn("A render tick handler failed: {}", e.toString());
        }
    }

    /**
     * FML's RenderTickEvent: posted once per frame at the start and the end of the HUD pass, inside a GUI render frame so the
     * legacy drawing that mods do from it (oxygen and radiation meters, custom HUDs) has somewhere to draw.
     */
    public static void renderTick(TickEvent.Phase phase, float partial, net.minecraft.client.gui.GuiGraphics graphics) {
        if (!wants(fml(), TickEvent.RenderTickEvent.class)) return;
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.beginGui(graphics);
        net.minecraft.world.entity.Entity local = org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.localPlayer(); // via a client class: the verifier would load LocalPlayer on a server
        double before = 0;
        legacyconnector.v1_7_10.net.minecraft.entity.Entity legacyLocal = null;
        if (phase == TickEvent.Phase.START && local != null && EntityBridge.wrap(local) instanceof legacyconnector.v1_7_10.net.minecraft.entity.Entity le) {
            legacyLocal = le;
            before = le.mcc$y();
        }
        try {
            fml().post(new TickEvent.RenderTickEvent(phase, partial));
            if (legacyLocal != null) frameShiftY = legacyLocal.mcc$y() - before;
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Hud").warn("A render tick handler failed: {}", e.toString());
        } finally {
            org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.end();
        }
    }

    /**
     * How far RenderTickEvent START handlers moved the local player's legacy posY (they undo it at END). 1.7.10 posted START before the
     * world was drawn, so the shift held while the player was drawn: the camera, the player and RenderManager.renderPosY all moved with
     * it (Morph lowers the eye to the mob's eye height this way, and draws the morph at ySize above posY - renderPosY). Here START comes
     * at the HUD, where moving the real entity would be seen by nothing; the shift is kept and applied to renderPosY while the local
     * player's render events are posted, so those handlers get the same difference between posY and renderPosY as they had.
     */
    private static double frameShiftY;
    private static double viewerShiftY;

    private static legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer legacyRenderPlayer;

    /** The one legacy player renderer handed to RenderPlayerEvent handlers. */
    private static synchronized legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer legacyRenderPlayer() {
        if (legacyRenderPlayer == null) legacyRenderPlayer = legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.instance.mcc$playerRenderer();
        return legacyRenderPlayer;
    }

    /** The legacy PlayerUseItemEvent (kind 0 start, 1 tick, 2 stop, 3 finish) for a player using an item, or null when nothing listens. */
    private static legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent playerUse(
            net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent e, int kind) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player)) return null;
        Class<? extends legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent> type = switch (kind) {
            case 0 -> legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Start.class;
            case 1 -> legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Tick.class;
            case 2 -> legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Stop.class;
            default -> legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Finish.class;
        };
        if (!wants(forge(), type)) return null;
        if (!(EntityBridge.wrap(e.getEntity()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player)) return null;
        ItemStack stack = ItemStack.mcc$wrap(e.getItem());
        int duration = e.getDuration();
        return switch (kind) {
            case 0 -> new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Start(player, stack, duration);
            case 1 -> new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Tick(player, stack, duration);
            case 2 -> new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Stop(player, stack, duration);
            default -> new legacyconnector.v1_7_10.net.minecraftforge.event.entity.player.PlayerUseItemEvent.Finish(player, stack, duration);
        };
    }

    /** The legacy RenderLivingEvent for an entity about to be drawn, or null when nothing listens or the entity has no legacy view. */
    private static legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent livingRenderEvent(net.minecraft.world.entity.LivingEntity entity, boolean pre,
            double[] at) {
        boolean wanted = wants(forge(), pre ? legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Pre.class
                : legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Post.class);
        if (!wanted) return null;
        if (!(EntityBridge.wrap(entity) instanceof EntityLivingBase living)) return null;
        double x = at[0], y = at[1], z = at[2];
        var renderer = livingRenderer(living);
        return pre ? new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Pre(living, renderer, x, y, z)
                : new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Post(living, renderer, x, y, z);
    }

    private static final java.util.Map<Class<?>, legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RendererLivingEntity> LIVING_RENDERERS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The renderer a 1.7.10 RenderLivingEvent carries: the legacy one registered for the entity, else one stand-in per entity class (a
     * modern entity draws with its modern renderer, but 1.7.10 events always carried one: ChromatiCraft swaps the slime renderer's model
     * and threw on null for every slime drawn).
     */
    private static legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RendererLivingEntity livingRenderer(EntityLivingBase living) {
        try {
            if (legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.instance.getEntityRenderObject(living)
                    instanceof legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RendererLivingEntity r) return r;
        } catch (RuntimeException | LinkageError e) {
            // a stand-in
        }
        return LIVING_RENDERERS.computeIfAbsent(living.getClass(),
                c -> new legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RendererLivingEntity(null, 0.5F) {
                    @Override
                    protected legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation getEntityTexture(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
                        return null;
                    }
                });
    }

    /**
     * The 1.7.10 render position (relative to the camera) of an entity whose modern render event carries this pose: in the world the
     * pose is the camera-relative translation alone (the view rotation is elsewhere); in a GUI (the inventory's player) it is scaled,
     * and 1.7.10 drew such entities at 0, 0, 0.
     */
    /**
     * Where a level render puts the entity: its offset from the camera and a flag (index 3) set when the pose is the entity's world pose,
     * or {0, 0, 0, 0} for any other render (the inventory's player, a model preview). The pose may carry a scale (other mods scale the
     * entity before the event) so the diagonal is no test; the translation either is the entity's offset from the camera or it is not.
     */
    private static double[] legacyRenderPos(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.world.entity.Entity entity, float partial) {
        var m = pose.last().pose();
        var cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double x = net.minecraft.util.Mth.lerp(partial, entity.xOld, entity.getX()) - cam.x;
        double y = net.minecraft.util.Mth.lerp(partial, entity.yOld, entity.getY()) - cam.y;
        double z = net.minecraft.util.Mth.lerp(partial, entity.zOld, entity.getZ()) - cam.z;
        boolean world = Math.abs(m.m30() - x) < 0.05 && Math.abs(m.m31() - y) < 0.05 && Math.abs(m.m32() - z) < 0.05;
        return world ? new double[] {m.m30(), m.m31(), m.m32(), 1} : new double[] {0, 0, 0, 0};
    }

    /**
     * Posts a legacy render event with the drawing context its listeners expect: 1.7.10 fired these inside the entity renderer, with
     * the GL matrix at the camera and the entity at x, y, z, and listeners draw there (Witchery cancels the player's render and
     * draws its werewolf, wolf or bat form instead, which drew nothing without a context). The modern pose is at the entity, so it
     * is moved back to the camera first.
     */
    private static boolean postInWorld(legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event event, com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffers, int light, double[] at) {
        pose.pushPose();
        if (at.length > 3 && at[3] != 0) {
            // back to the camera, unscaled and unrotated: 1.7.10 events were posted with the GL matrix at the camera
            pose.last().pose().identity();
            pose.last().normal().identity();
        } else {
            pose.translate(-at[0], -at[1], -at[2]);
        }
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.beginWorld(pose, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        double renderPosY = legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.renderPosY;
        legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.renderPosY = renderPosY - viewerShiftY; // one START shift: a handler sees the same (posY - renderPosY) as in 1.7.10, where camera, player and renderPosY moved together
        try {
            return forge().post(event);
        } finally {
            legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.renderPosY = renderPosY;
            org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.end();
            pose.popPose();
        }
    }

    /**
     * What a RenderPlayerEvent.Pre handler did to the legacy player model's parts ({@code showModel = false}: Legends' Kiryu hides the whole biped
     * and draws its own mech) carries over to the modern model the game draws; the game sets every part visible again at the start of each render.
     */
    private static void syncHiddenParts(net.minecraft.client.model.PlayerModel<?> model,
            legacyconnector.v1_7_10.net.minecraft.client.model.ModelBiped legacy) {
        if (legacy == null) return;
        if (!legacy.bipedHead.showModel) model.head.visible = false;
        if (!legacy.bipedHeadwear.showModel) model.hat.visible = false;
        if (!legacy.bipedBody.showModel) {
            model.body.visible = false;
            model.jacket.visible = false;
        }
        if (!legacy.bipedRightArm.showModel) {
            model.rightArm.visible = false;
            model.rightSleeve.visible = false;
        }
        if (!legacy.bipedLeftArm.showModel) {
            model.leftArm.visible = false;
            model.leftSleeve.visible = false;
        }
        if (!legacy.bipedRightLeg.showModel) {
            model.rightLeg.visible = false;
            model.rightPants.visible = false;
        }
        if (!legacy.bipedLeftLeg.showModel) {
            model.leftLeg.visible = false;
            model.leftPants.visible = false;
        }
    }

    /** Whether a legacy handler wants RenderPlayerEvent.Specials (so the specials layer does any work). */
    public static boolean wantsPlayerSpecials() {
        return wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Specials.Pre.class)
                || wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Specials.Post.class);
    }

    /**
     * RenderPlayerEvent.Specials.Pre and Post for a player's model, posted with the pose the specials layer draws in: 1.7.10 fired them from
     * {@code renderSpecials}, inside the model's matrix (translated to the player, turned to its body, flipped and lifted by 24/16), where the handlers
     * draw (Legends' Kiryu rotates 180 degrees about X and draws its mech model at 0, -1.625, 0).
     */
    public static void postPlayerSpecials(net.minecraft.world.entity.player.Player player, float partial, com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        if (!wantsPlayerSpecials()) return;
        if (!(EntityBridge.wrap(player) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer legacy)) return;
        double[] at = legacyRenderPos(pose, player, partial);
        double x = at[0], y = at[1], z = at[2];
        viewerShiftY = player == net.minecraft.client.Minecraft.getInstance().player ? frameShiftY : 0;
        org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.beginWorld(pose, buffers, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
        double renderPosY = legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.renderPosY;
        legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.renderPosY = renderPosY - viewerShiftY;
        try {
            var renderer = legacyRenderPlayer();
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Specials.Pre(legacy, renderer, partial, x, y, z));
            forge().post(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Specials.Post(legacy, renderer, partial, x, y, z));
        } finally {
            viewerShiftY = 0;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderManager.renderPosY = renderPosY;
            org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext.end();
        }
    }

    /** Client-only events. Registered from the client entrypoint so servers never load client classes. */
    /** The connection ClientConnectedToServerEvent was last posted for (once per connection, before its first world or login, whichever comes first). */
    private static volatile Object connectedPostedFor;

    private static volatile java.lang.reflect.Field pendingConnectionField;

    private static net.minecraft.network.Connection pendingConnection() {
        try {
            java.lang.reflect.Field f = pendingConnectionField;
            if (f == null) pendingConnectionField = f = net.neoforged.fml.util.ObfuscationReflectionHelper.findField(net.minecraft.client.Minecraft.class, "pendingConnection");
            return (net.minecraft.network.Connection) f.get(net.minecraft.client.Minecraft.getInstance());
        } catch (RuntimeException | ReflectiveOperationException e) {
            return null;
        }
    }

    private static void postClientConnected(net.minecraft.network.Connection connection) {
        if (connection == null || connectedPostedFor == connection) return;
        connectedPostedFor = connection;
        if (wants(fml(), legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ClientConnectedToServerEvent.class)) {
            fml().post(new legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ClientConnectedToServerEvent(
                    legacyconnector.v1_7_10.net.minecraft.network.NetworkManager.mcc$of(connection), "MODDED"));
        }
    }

    public static void registerClient(IEventBus gameBus) {
        // 1.7.10 posted ClientConnectedToServerEvent when the connection opened, before the first world: a client level that loads
        // first (joining a world inside a Mystcraft age) must see it too (Mystcraft creates its client-side storage there).
        gameBus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (LevelEvent.Load e) -> {
            if (!e.getLevel().isClientSide()) return;
            var listener = net.minecraft.client.Minecraft.getInstance().getConnection();
            // Joining directly into a world: the client level is built while handling the login packet, before the player (and so
            // getConnection()) exists; the connection being set up is Minecraft's pending one.
            postClientConnected(listener != null ? listener.getConnection() : pendingConnection());
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn e) -> {
            var manager = legacyconnector.v1_7_10.net.minecraft.network.NetworkManager.mcc$of(e.getConnection());
            postClientConnected(e.getConnection());
            FmlChannelBridge.fireHandshake(legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side.CLIENT,
                    legacyconnector.v1_7_10.cpw.mods.fml.common.network.handshake.NetworkDispatcher.get(manager),
                    legacyconnector.v1_7_10.net.minecraft.client.network.NetHandlerPlayClient.INSTANCE);
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> {
            connectedPostedFor = null;
            legacyconnector.v1_7_10.net.minecraft.client.network.NetHandlerPlayClient.mcc$connectionClosed();
            if (!wants(fml(), legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent.class)) return;
            fml().post(new legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent(
                    legacyconnector.v1_7_10.net.minecraft.network.NetworkManager.mcc$of(e.getConnection())));
        });
        org.kylepitcock.legacyconnector.v1_7_10.client.DimensionSounds1710.register(gameBus);
        org.kylepitcock.legacyconnector.v1_7_10.client.CoremodClientSites.register(gameBus); // client places of legacy coremod hooks
        // after the dimension scaling, which only scales sounds that do not tick
        org.kylepitcock.legacyconnector.v1_7_10.client.LegacyAttenuation.register(gameBus);
        org.kylepitcock.legacyconnector.v1_7_10.client.LegacyHorizon.register(gameBus);
        org.kylepitcock.legacyconnector.v1_7_10.client.ClientEvents1710.register(gameBus);
        org.kylepitcock.legacyconnector.v1_7_10.client.LegacyVillagerHat.register(gameBus);
        gameBus.addListener((net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.EntityViewRenderEvent.FogColors.class)) return;
            if (!(EntityBridge.wrap(e.getCamera().getEntity()) instanceof EntityLivingBase living)) return;
            var legacy = new legacyconnector.v1_7_10.net.minecraftforge.client.event.EntityViewRenderEvent.FogColors(living, e.getPartialTick(),
                    e.getRed(), e.getGreen(), e.getBlue());
            forge().post(legacy);
            e.setRed(legacy.red);
            e.setGreen(legacy.green);
            e.setBlue(legacy.blue);
        });
        // 1.7.10 fired these from its input loop while no screen was open, after updating the key bindings (as InputEvent.Key
        // and MouseButton.Post fire here): mods handle their key bindings in them (Fisk's Heroes' suit abilities)
        gameBus.addListener((net.neoforged.neoforge.client.event.InputEvent.Key e) -> {
            if (e.getAction() == org.lwjgl.glfw.GLFW.GLFW_REPEAT || net.minecraft.client.Minecraft.getInstance().screen != null) return;
            legacyconnector.v1_7_10.org.lwjgl.input.Keyboard.mcc$setEvent(org.kylepitcock.legacyconnector.v1_7_10.client.KeyCodes.fromGlfw(e.getKey()),
                    e.getAction() == org.lwjgl.glfw.GLFW.GLFW_PRESS, '\0');
            // LWJGL 2 kept the last event it had read until the next one: mods poll Keyboard.getEventKey()/getEventKeyState() from tick handlers
            // (Legends' ability keys, together with KeyBinding.isPressed), so the event is NOT cleared after the KeyInputEvent
            if (wants(fml(), legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.InputEvent.KeyInputEvent.class)) {
                fml().post(new legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.InputEvent.KeyInputEvent());
            }
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseButton.Post e) -> {
            if (net.minecraft.client.Minecraft.getInstance().screen != null) return;
            legacyconnector.v1_7_10.org.lwjgl.input.Mouse.mcc$setEvent(e.getButton(), e.getAction() != 0);
            try {
                if (wants(fml(), legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.InputEvent.MouseInputEvent.class)) {
                    fml().post(new legacyconnector.v1_7_10.cpw.mods.fml.common.gameevent.InputEvent.MouseInputEvent());
                }
            } finally {
                legacyconnector.v1_7_10.org.lwjgl.input.Mouse.mcc$setEvent(-1, false);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.MouseEvent.class)) return;
            if (!mouseEventsInGame()) return;
            var event = new legacyconnector.v1_7_10.net.minecraftforge.client.event.MouseEvent((int) e.getMouseX(), (int) e.getMouseY(), 0, 0,
                    (int) Math.signum(e.getScrollDeltaY()) * 120, -1, false);
            if (forge().post(event)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.InputEvent.MouseButton.Pre e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.MouseEvent.class)) return;
            if (!mouseEventsInGame()) return;
            var mouse = net.minecraft.client.Minecraft.getInstance().mouseHandler;
            var event = new legacyconnector.v1_7_10.net.minecraftforge.client.event.MouseEvent((int) mouse.xpos(), (int) mouse.ypos(), 0, 0, 0,
                    e.getButton(), e.getAction() != 0);
            legacyconnector.v1_7_10.org.lwjgl.input.Mouse.mcc$setEvent(e.getButton(), e.getAction() != 0);
            try {
                if (forge().post(event)) e.setCanceled(true);
            } finally {
                legacyconnector.v1_7_10.org.lwjgl.input.Mouse.mcc$setEvent(-1, false);
            }
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e) -> {
            if (org.kylepitcock.legacyconnector.v1_7_10.client.LegacyPlayerRendererOverride.registered(e.getEntity()) != null && !e.isCanceled()) {
                // a mod replaced the player renderer: it draws every player (JBRA), the modern draw is skipped when it did
                double[] mine = legacyRenderPos(e.getPoseStack(), e.getEntity(), e.getPartialTick());
                viewerShiftY = e.getEntity() == net.minecraft.client.Minecraft.getInstance().player ? frameShiftY : 0;
                try {
                    if (org.kylepitcock.legacyconnector.v1_7_10.client.LegacyPlayerRendererOverride.draw(e.getEntity(), e.getPartialTick(), e.getPoseStack(),
                            e.getMultiBufferSource(), e.getPackedLight(), mine)) {
                        e.setCanceled(true);
                        return;
                    }
                } finally {
                    viewerShiftY = 0;
                }
            }
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Pre.class)) return;
            if (!(EntityBridge.wrap(e.getEntity()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player)) return;
            float partial = e.getPartialTick();
            double[] at = legacyRenderPos(e.getPoseStack(), e.getEntity(), partial);
            double x = at[0], y = at[1], z = at[2];
            viewerShiftY = e.getEntity() == net.minecraft.client.Minecraft.getInstance().player ? frameShiftY : 0;
            boolean prevInRenderPlayer = legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer.mcc$inRenderPlayerEvent;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer.mcc$inRenderPlayerEvent = true;
            try {
                var pre = new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Pre(player, legacyRenderPlayer(), partial, x, y, z);
                if (postInWorld(pre, e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), at)) {
                    e.setCanceled(true);
                    return;
                }
                // Specials.Pre/Post are posted from the specials layer (inside the model's matrix, as 1.7.10's renderSpecials did), see postPlayerSpecials
                syncHiddenParts(e.getRenderer().getModel(), legacyRenderPlayer().modelBipedMain);
            } finally {
                legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer.mcc$inRenderPlayerEvent = prevInRenderPlayer;
                viewerShiftY = 0;
            }
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.RenderPlayerEvent.Post e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Post.class)) return;
            if (!(EntityBridge.wrap(e.getEntity()) instanceof legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player)) return;
            float partial = e.getPartialTick();
            double[] at = legacyRenderPos(e.getPoseStack(), e.getEntity(), partial);
            double x = at[0], y = at[1], z = at[2];
            viewerShiftY = e.getEntity() == net.minecraft.client.Minecraft.getInstance().player ? frameShiftY : 0;
            boolean prevInRenderPlayer = legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer.mcc$inRenderPlayerEvent;
            legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer.mcc$inRenderPlayerEvent = true;
            try {
                postInWorld(new legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderPlayerEvent.Post(player, legacyRenderPlayer(), partial, x, y, z),
                        e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), at);
            } finally {
                legacyconnector.v1_7_10.net.minecraft.client.renderer.entity.RenderPlayer.mcc$inRenderPlayerEvent = prevInRenderPlayer;
                viewerShiftY = 0;
            }
        });
        // (every living entity drawn, every frame: nothing is computed or wrapped unless a legacy listener wants the event)
        gameBus.addListener((net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Pre.class)) return;
            double[] at = legacyRenderPos(e.getPoseStack(), e.getEntity(), e.getPartialTick());
            var legacy = livingRenderEvent(e.getEntity(), true, at);
            if (legacy != null && postInWorld(legacy, e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), at)) e.setCanceled(true);
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> e) -> {
            if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.client.event.RenderLivingEvent.Post.class)) return;
            double[] at = legacyRenderPos(e.getPoseStack(), e.getEntity(), e.getPartialTick());
            var legacy = livingRenderEvent(e.getEntity(), false, at);
            if (legacy != null) postInWorld(legacy, e.getPoseStack(), e.getMultiBufferSource(), e.getPackedLight(), at);
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Pre e) -> {
            if (wants(fml(), TickEvent.ClientTickEvent.class)) fml().post(new TickEvent.ClientTickEvent(TickEvent.Phase.START));
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> {
            if (wants(fml(), TickEvent.ClientTickEvent.class)) fml().post(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        });
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> {
            if (!wants(forge(), ItemTooltipEvent.class) || e.getItemStack().isEmpty()) return;
            // the creative search index builds tooltips with no player; 1.7.10 handlers read event.entityPlayer.worldObj unguarded
            net.minecraft.world.entity.player.Player tipPlayer = e.getEntity() != null ? e.getEntity() : org.kylepitcock.legacyconnector.v1_7_10.client.ClientGui.localPlayer();
            if (tipPlayer == null) return;
            List<String> lines = new ArrayList<>();
            for (Component c : e.getToolTip()) lines.add(c.getString());
            int before = lines.size();
            List<String> original = List.copyOf(lines);
            forge().post(new ItemTooltipEvent(ItemStack.mcc$wrap(e.getItemStack()), player(tipPlayer), lines,
                    e.getFlags().isAdvanced()));
            if (lines.size() >= before && lines.subList(0, before).equals(original)) {
                for (String s : lines.subList(before, lines.size())) e.getToolTip().add(Component.literal(s));
            } else {
                e.getToolTip().clear();
                for (String s : lines) e.getToolTip().add(Component.literal(s));
            }
        });
    }

    private static legacyconnector.v1_7_10.net.minecraft.world.Explosion legacyExplosion(World world, net.minecraft.world.level.Explosion modern) {
        var source = modern.getDirectSourceEntity();
        var center = modern.center();
        return new legacyconnector.v1_7_10.net.minecraft.world.Explosion(world, source == null ? null : EntityBridge.wrap(source),
                center.x, center.y, center.z, modern.radius());
    }

    /** Legacy listeners see the blocks and entities the explosion hits; what they remove is spared. */
    private static boolean legacyTerrain(net.minecraft.world.level.Level level, net.minecraft.world.level.chunk.ChunkAccess chunk) {
        return level instanceof net.minecraft.server.level.ServerLevel server
                && org.kylepitcock.legacyconnector.v1_7_10.dimension.LegacyChunkGenerator.isLegacy(server)
                && chunk.getPersistedStatus().isOrAfter(net.minecraft.world.level.chunk.status.ChunkStatus.NOISE);
    }

    private static void explosionDetonate(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) {
        if (!wants(forge(), legacyconnector.v1_7_10.net.minecraftforge.event.world.ExplosionEvent.Detonate.class)) return;
        World world = World.mcc$wrap(e.getLevel());
        var explosion = legacyExplosion(world, e.getExplosion());
        for (net.minecraft.core.BlockPos p : e.getAffectedBlocks()) {
            explosion.affectedBlockPositions.add(new legacyconnector.v1_7_10.net.minecraft.world.ChunkPosition(p.getX(), p.getY(), p.getZ()));
        }
        List<legacyconnector.v1_7_10.net.minecraft.entity.Entity> entities = new ArrayList<>();
        for (net.minecraft.world.entity.Entity entity : e.getAffectedEntities()) entities.add(EntityBridge.wrap(entity));
        forge().post(new legacyconnector.v1_7_10.net.minecraftforge.event.world.ExplosionEvent.Detonate(world, explosion, entities));
        java.util.Set<Object> keptBlocks = new java.util.HashSet<>(explosion.affectedBlockPositions);
        e.getAffectedBlocks().removeIf(p -> !keptBlocks.contains(new legacyconnector.v1_7_10.net.minecraft.world.ChunkPosition(p.getX(), p.getY(), p.getZ())));
        java.util.Set<net.minecraft.world.entity.Entity> keptEntities = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (var entity : entities) if (entity != null) keptEntities.add(entity.mcc$entity());
        e.getAffectedEntities().removeIf(entity -> !keptEntities.contains(entity));
    }

    /** Provider classes that declare their own {@code updateWeather} (a mod's dimension), by class. */
    private static final ClassValue<Boolean> OWN_WEATHER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("updateWeather");
                    return true;
                } catch (NoSuchMethodException | LinkageError ignored) {
                }
            }
            return false;
        }
    };
    private static final java.util.Set<Class<?>> WEATHER_FAILURES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * 1.7.10's World.tick called {@code provider.updateWeather()} every tick on both sides, and mods' dimensions keep their state
     * there: Witchery's dream world finds out there whether a sleeper has a nightmare (dark sky, disturbed cotton drops instead of
     * wispy cotton). The modern level runs the weather itself, so only providers that declare their own are called.
     */
    private static void providerWeather(net.minecraft.world.level.Level level) {
        if (level instanceof net.minecraft.server.level.ServerLevel sl && isTemplateDimension(sl)) return;
        World world = World.mcc$wrap(level);
        var provider = world == null ? null : World.mcc$get$provider(world);
        if (provider == null || !OWN_WEATHER.get(provider.getClass())) return;
        try {
            provider.updateWeather();
        } catch (RuntimeException | LinkageError e) {
            if (WEATHER_FAILURES.add(provider.getClass())) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Events").warn("updateWeather of {} failed (logged once)", provider.getClass().getName(), e);
        }
    }

    private static void worldTick(net.minecraft.world.level.Level level, TickEvent.Phase phase) {
        if (phase == TickEvent.Phase.START) providerWeather(level);
        // 1.7.10 posted WorldTickEvent for server worlds only (the client had ClientTickEvent); handlers cast event.world to
        // WorldServer without checking the side (Galacticraft's TickHandlerServer).
        if (level.isClientSide) return;
        if (wants(fml(), TickEvent.WorldTickEvent.class)) {
            fml().post(new TickEvent.WorldTickEvent(Side.SERVER, phase, World.mcc$wrap(level)));
        }
    }

    /** Load, Unload and Save: the interest check must use the concrete event class (listeners subscribe to {@code WorldEvent.Load}, not to the base class). */
    private static void worldEvent(LevelAccessor level, java.util.function.Function<World, WorldEvent> factory) {
        if (level instanceof net.minecraft.server.level.ServerLevel sl && isTemplateDimension(sl)) return;
        WorldEvent event = factory.apply(World.mcc$wrap(level));
        if (!wants(forge(), event.getClass())) return;
        forge().post(event);
    }

    /**
     * The level this layer makes for a provider type nobody registered a dimension for (Mystcraft registers its provider type and
     * creates the dimensions of its ages later): 1.7.10 had no such world, and a provider that needs its dimension's data cannot be
     * built there. Mods must not see load/unload/save events of it (Mystcraft's handler dereferenced the missing age data).
     */
    private static boolean isTemplateDimension(net.minecraft.server.level.ServerLevel level) {
        Integer id = org.kylepitcock.legacyconnector.v1_7_10.dimension.LegacyDimensions.idOf(level.dimension().location());
        if (id == null || legacyconnector.v1_7_10.net.minecraftforge.common.DimensionManager.isDimensionRegistered(id)) return false;
        if (org.kylepitcock.legacyconnector.v1_7_10.dimension.LegacyDimensions.providerBroken(id)) return true;
        try {
            var w = World.mcc$wrap(level);
            World.mcc$get$provider(w);
            return w.mcc$providerFailed;
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    private static EntityPlayer player(net.minecraft.world.entity.player.Player p) {
        return (EntityPlayer) EntityBridge.wrap(p);
    }

    private static TriState tri(Event.Result r) {
        return switch (r) {
            case ALLOW -> TriState.TRUE;
            case DENY -> TriState.FALSE;
            default -> TriState.DEFAULT;
        };
    }

    static DamageSource legacySource(net.minecraft.world.damagesource.DamageSource modern) {
        String type = modern.getMsgId();
        if (modern.getDirectEntity() != null || modern.getEntity() != null) return DamageSource.mcc$wrap(modern);
        // Vanilla environmental sources are the legacy singletons (mods compare with == or read the flags: ProjectE's fire immunity).
        switch (type) {
            case "inFire": return DamageSource.inFire;
            case "onFire": return DamageSource.onFire;
            case "lava": return DamageSource.lava;
            case "inWall": return DamageSource.inWall;
            case "drown": return DamageSource.drown;
            case "starve": return DamageSource.starve;
            case "cactus": return DamageSource.cactus;
            case "fall": return DamageSource.fall;
            case "outOfWorld": return DamageSource.outOfWorld;
            case "generic": return DamageSource.generic;
            case "magic": return DamageSource.magic;
            case "wither": return DamageSource.wither;
            case "anvil": return DamageSource.anvil;
            case "fallingBlock": return DamageSource.fallingBlock;
            default: break;
        }
        return DamageSource.mcc$wrap(modern); // keeps the flags (fire, projectile, ...)
    }

    private static void notifyFailures(net.minecraft.world.entity.player.Player player) {
        if (player.hasPermissions(2)) showRiskNotice(player);
        var failures = org.kylepitcock.legacyconnector.core.LegacyLifecycle.failures();
        if (failures.isEmpty() || !player.hasPermissions(2)) return;
        player.sendSystemMessage(Component.literal("§c[MC Compatibility] " + failures.size()
                + " legacy mod(s) failed to load: " + String.join(", ", failures.keySet().stream().map(m -> m.legacyId).toList())
                + ". See logs/latest.log and logs/legacyconnector-report.txt."));
    }

    /** The loader's once-per-mod-set summary of risky translated mods ({@code RiskyMods}), shown in chat instead of FML's loading screen. */
    private static void showRiskNotice(net.minecraft.world.entity.player.Player player) {
        try {
            java.nio.file.Path f = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve(".legacyconnector").resolve("pending-risk-notice.txt");
            if (!java.nio.file.Files.isRegularFile(f)) return;
            String text = java.nio.file.Files.readString(f, java.nio.charset.StandardCharsets.UTF_8);
            java.nio.file.Files.deleteIfExists(f);
            player.sendSystemMessage(Component.literal("§e" + text));
        } catch (java.io.IOException | RuntimeException ignored) {
            // only a courtesy message
        }
    }

    private static final ThreadLocal<Boolean> START_BREAK = ThreadLocal.withInitial(() -> false);
    private static final net.minecraft.world.entity.EquipmentSlot[] ARMOR_SLOTS = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
    private static int armorTickFailures;
    private static int specialArmorFailures;

    /**
     * 1.7.10 {@code EntityPlayer.damageArmor}: every worn {@code ItemArmor} loses max(1, damage / 4) durability for a hit that does not
     * bypass armor. The modern game wears down only {@code ArmorItem}s, which a legacy armor item (an adapter) is not, so mods' armor
     * (IC2's bronze, Thaumcraft's thaumium) never lost durability. {@code ISpecialArmor} pieces take theirs in {@link #specialArmor}
     * (Forge's {@code damageArmor} of the piece).
     */
    private static void wearLegacyArmor(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof net.minecraft.world.entity.player.Player player) || player.level().isClientSide()) return;
        var source = e.getSource();
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) || e.getOriginalDamage() <= 0.0F) return;
        int amount = Math.max(1, (int) (e.getOriginalDamage() / 4.0F));
        for (var slot : ARMOR_SLOTS) {
            var stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || stack.getItem() instanceof net.minecraft.world.item.ArmorItem || !stack.isDamageableItem()
                    || !(stack.getItem() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemAdapter adapter)
                    || !(adapter.legacyItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemArmor)
                    || adapter.legacyItem() instanceof legacyconnector.v1_7_10.net.minecraftforge.common.ISpecialArmor) continue;
            if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && stack.has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT)) continue;
            stack.hurtAndBreak(amount, player, slot);
        }
    }

    /** Applies the {@code ISpecialArmor} pieces a living entity wears to incoming damage (1.7.10 slots: 0 boots .. 3 helmet). */
    private static void specialArmor(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0.0F || specialArmorFailures > 20) return;
        var living = e.getEntity();
        ItemStack[] worn = null;
        for (int i = 0; i < 4; i++) {
            var stack = living.getItemBySlot(ARMOR_SLOTS[3 - i]);
            if (stack.isEmpty() || !(stack.getItem() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemAdapter adapter)
                    || !(adapter.legacyItem() instanceof legacyconnector.v1_7_10.net.minecraftforge.common.ISpecialArmor)) continue;
            if (worn == null) worn = new ItemStack[4];
            worn[i] = ItemStack.mcc$wrap(stack);
        }
        if (worn == null) return;
        try {
            EntityLivingBase victim = (EntityLivingBase) EntityBridge.wrap(living);
            float left = legacyconnector.v1_7_10.net.minecraftforge.common.ISpecialArmor.ArmorProperties.ApplyArmor(victim, worn,
                    legacySource(e.getSource()), e.getAmount());
            if (left <= 0.0F) e.setCanceled(true);
            else e.setAmount(left);
        } catch (RuntimeException | LinkageError ex) {
            if (specialArmorFailures++ < 3) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Events").error("ISpecialArmor of {} failed", living, ex);
        }
    }

    /** 1.7.10 called {@code Item.onArmorTick} for every worn armor stack on every player tick (boots of the traveller, hover armor, ...). */
    private static void armorTick(net.minecraft.world.entity.player.Player player) {
        if (armorTickFailures > 20) return;
        for (var slot : ARMOR_SLOTS) {
            var stack = player.getItemBySlot(slot);
            if (stack.isEmpty() || !(stack.getItem() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyItemAdapter adapter)
                    || !(adapter.legacyItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.Item item)) continue;
            try {
                item.onArmorTick(World.mcc$wrap(player.level()), player(player), ItemStack.mcc$wrap(stack));
            } catch (RuntimeException | LinkageError ex) {
                if (armorTickFailures++ < 3) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Events").error("onArmorTick of {} failed", item.getClass().getName(), ex);
            }
        }
    }

    /**
     * 1.7.10 posted MouseEvent from the in-game input loop only: a world loaded and no screen open (or one that let input through).
     * Posted on the title or loading screen, handlers found no player (Witchery's onMouseEvent threw).
     */
    private static boolean mouseEventsInGame() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        return mc.player != null && mc.level != null && mc.screen == null;
    }
}
