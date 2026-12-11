package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraftforge.fml.common.network.FMLNetworkEvent;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.gameevent.PlayerEvent;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.gameevent.TickEvent;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side;
import net.neoforged.bus.api.IEventBus;

/**
 * Posts 1.12.2's gameplay events on {@code MinecraftForge.EVENT_BUS} (FML's bus is the same one in 1.12) from the modern
 * events: ticks, players logging in and out, respawning and changing dimension, crafting and smelting, entities joining a
 * world, worlds loading, unloading and saving. Events nobody subscribed to are not built.
 */
public final class EventBridge1122 {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Events1122");
    private static boolean registered;
    private static final java.util.Map<Class<?>, Long> LAST_WARNING = new java.util.concurrent.ConcurrentHashMap<>();

    private EventBridge1122() {}

    private static legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.EventBus bus() {
        return MinecraftForge.EVENT_BUS;
    }

    /** The 1.12 numeric id of a dimension (the id {@link WorldBridge1122#dimensionId} gives its level). */
    public static int dimensionId(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        var level = server == null || key == null ? null : server.getLevel(key);
        return level != null ? WorldBridge1122.dimensionId(level) : legacyconnector.v1_12_2.net.minecraftforge.common.DimensionManager.mcc$idOf(key);
    }

    private static boolean wants(Class<? extends Event> type) {
        return MinecraftForge.EVENT_BUS.mcc$hasListeners(type);
    }

    /** Posts the event; a failing handler is logged (throttled by type) instead of breaking the modern tick. */
    private static boolean post(Event event) {
        try {
            return MinecraftForge.EVENT_BUS.post(event);
        } catch (RuntimeException | LinkageError e) {
            long now = System.currentTimeMillis();
            Long last = LAST_WARNING.get(event.getClass());
            if (last == null || now - last > 60_000L) {
                LAST_WARNING.put(event.getClass(), now);
                LOG.warn("A 1.12.2 {} handler failed (repeats are logged once a minute): {}", event.getClass().getSimpleName(), e.toString(), e);
            }
            return false;
        }
    }

    /** Set while a legacy item's onBlockStartBreak runs, so the blocks it breaks do not start it again. */
    private static final ThreadLocal<Boolean> START_BREAK = ThreadLocal.withInitial(() -> false);

    static EntityPlayer player(net.minecraft.world.entity.player.Player p) {
        return EntityBridge1122.wrap(p) instanceof EntityPlayer player ? player : null;
    }

    public static synchronized void register() {
        if (registered) return;
        registered = true;
        IEventBus bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        WrittenBookRepairCommand1122.register(bus);
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) -> {
            if (wants(TickEvent.ServerTickEvent.class)) post(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
        });
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
            if (wants(TickEvent.ServerTickEvent.class)) post(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        });
        bus.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Pre e) -> worldTick(e.getLevel(), TickEvent.Phase.START));
        bus.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> worldTick(e.getLevel(), TickEvent.Phase.END));
        bus.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre e) -> playerTick(e.getEntity(), TickEvent.Phase.START));
        bus.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            // EntityPlayerMP.onUpdate told the open container's listeners about changed slots (mods keep client-side counters from it)
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp)
                org.kylepitcock.legacyconnector.v1_12_2.gui.ModernContainer1122.mcc$tickListeners(sp.containerMenu);
            playerTick(e.getEntity(), TickEvent.Phase.END);
        });

        // FML posted the connection event just before the login event
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGH, (net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            if (!wants(FMLNetworkEvent.ServerConnectionFromClientEvent.class)) return;
            if (!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) || sp.connection == null
                    || !(player(sp) instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP mp)) return;
            post(new FMLNetworkEvent.ServerConnectionFromClientEvent(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP.mcc$get$connection(mp),
                    legacyconnector.v1_12_2.net.minecraft.network.NetworkManager.mcc$of(sp.connection.getConnection())));
        });
        bus.addListener(net.neoforged.bus.api.EventPriority.LOW, (net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (!wants(FMLNetworkEvent.ServerDisconnectionFromClientEvent.class)) return;
            if (!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) || sp.connection == null
                    || !(player(sp) instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP mp)) return;
            post(new FMLNetworkEvent.ServerDisconnectionFromClientEvent(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP.mcc$get$connection(mp),
                    legacyconnector.v1_12_2.net.minecraft.network.NetworkManager.mcc$of(sp.connection.getConnection())));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            if (wants(PlayerEvent.PlayerLoggedInEvent.class) && player(e.getEntity()) != null) post(new PlayerEvent.PlayerLoggedInEvent(player(e.getEntity())));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (wants(PlayerEvent.PlayerLoggedOutEvent.class) && player(e.getEntity()) != null) post(new PlayerEvent.PlayerLoggedOutEvent(player(e.getEntity())));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent e) -> {
            if (wants(PlayerEvent.PlayerRespawnEvent.class) && player(e.getEntity()) != null) post(new PlayerEvent.PlayerRespawnEvent(player(e.getEntity()), e.isEndConquered()));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (!wants(PlayerEvent.PlayerChangedDimensionEvent.class) || player(e.getEntity()) == null) return;
            var server = e.getEntity().getServer();
            int from = dimension(server, e.getFrom()), to = dimension(server, e.getTo());
            post(new PlayerEvent.PlayerChangedDimensionEvent(player(e.getEntity()), from, to));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemCraftedEvent e) -> {
            if (wants(PlayerEvent.ItemCraftedEvent.class) && player(e.getEntity()) != null) {
                post(new PlayerEvent.ItemCraftedEvent(player(e.getEntity()), Stacks1122.fromModern(e.getCrafting()), null));
            }
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.ItemSmeltedEvent e) -> {
            if (wants(PlayerEvent.ItemSmeltedEvent.class) && player(e.getEntity()) != null) {
                post(new PlayerEvent.ItemSmeltedEvent(player(e.getEntity()), Stacks1122.fromModern(e.getSmelting())));
            }
        });

        bus.addListener((net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.EntityJoinWorldEvent.class)) return;
            var view = EntityBridge1122.wrap(e.getEntity());
            if (view != null && post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.EntityJoinWorldEvent(view, WorldBridge1122.wrap(e.getLevel())))) {
                e.setCanceled(true);
            }
        });
        bus.addListener((net.neoforged.neoforge.event.level.LevelEvent.Load e) -> {
            // a world type with its own generator: the mod's generator exists before the mods hear of the world (RTG's onWorldLoad reads it)
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel sl) {
                try {
                    org.kylepitcock.legacyconnector.v1_12_2.dimension.LegacyChunkGenerator1122.attach(sl);
                } catch (RuntimeException | LinkageError ex) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldTypes").error("The generator of the world type could not be created", ex);
                }
            }
            if (e.getLevel() instanceof net.minecraft.world.level.Level level && wants(legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent.Load.class)) {
                post(new legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent.Load(WorldBridge1122.wrap(level)));
            }
        });
        bus.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof net.minecraft.world.level.Level level && wants(legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent.Unload.class)) {
                post(new legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent.Unload(WorldBridge1122.wrap(level)));
            }
        });
        bus.addListener((net.neoforged.neoforge.event.level.LevelEvent.Save e) -> {
            if (e.getLevel() instanceof net.minecraft.world.level.Level level && wants(legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent.Save.class)) {
                post(new legacyconnector.v1_12_2.net.minecraftforge.event.world.WorldEvent.Save(WorldBridge1122.wrap(level)));
            }
        });
        bus.addListener((net.neoforged.neoforge.event.AnvilUpdateEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.AnvilUpdateEvent.class)) return;
            var legacy = new legacyconnector.v1_12_2.net.minecraftforge.event.AnvilUpdateEvent(Stacks1122.fromModern(e.getLeft()),
                    Stacks1122.fromModern(e.getRight()), e.getName(), (int) e.getCost());
            post(legacy);
            if (legacy.isCanceled()) {
                e.setCanceled(true);
            } else if (legacy.getOutput() != null && !legacy.getOutput().isEmpty()) {
                e.setOutput(Stacks1122.toModern(legacy.getOutput()));
                e.setCost(legacy.getCost());
                e.setMaterialCost(legacy.getMaterialCost());
            }
        });
        bus.addListener((net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent e) -> {
            if (e.getItemStack().isEmpty() || !wants(legacyconnector.v1_12_2.net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent.class)) return;
            var legacy = new legacyconnector.v1_12_2.net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent(Stacks1122.fromModern(e.getItemStack()),
                    e.getBurnTime());
            post(legacy);
            if (legacy.isCanceled()) e.setBurnTime(legacy.getBurnTime());
        });
        bus.addListener((net.neoforged.neoforge.event.ServerChatEvent e) -> {
            EntityPlayer p;
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.ServerChatEvent.class) || !((p = player(e.getPlayer())) instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP mp)) return;
            var component = new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentTranslation("chat.type.text", p.getName(), e.getRawText());
            var legacy = new legacyconnector.v1_12_2.net.minecraftforge.event.ServerChatEvent(mp, e.getRawText(), component);
            post(legacy);
            if (legacy.isCanceled()) e.setCanceled(true);
            else if (legacy.getComponent() != component && legacy.getComponent() != null) e.setMessage(legacy.getComponent().mcc$modern());
        });
        registerLiving(bus);
        ArmorBridge1122.register(bus);
        registerInteractions(bus);
        registerAreaF(bus);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) Client.register(bus);
    }

    // ------------------------------------------------------------------ Forge living, player and block events

    private static legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase living(net.minecraft.world.entity.Entity e) {
        return EntityBridge1122.wrap(e) instanceof legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase l ? l : null;
    }

    private static legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos(net.minecraft.core.BlockPos p) {
        return new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(p.getX(), p.getY(), p.getZ());
    }

    private static legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d vec(net.minecraft.world.phys.Vec3 v) {
        return v == null ? null : new legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d(v.x, v.y, v.z);
    }

    private static legacyconnector.v1_12_2.net.minecraft.util.EnumFacing face(net.minecraft.core.Direction d) {
        return d == null ? null : legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.mcc$of(d);
    }

    private static legacyconnector.v1_12_2.net.minecraft.util.EnumHand hand(net.minecraft.world.InteractionHand h) {
        return h == net.minecraft.world.InteractionHand.OFF_HAND ? legacyconnector.v1_12_2.net.minecraft.util.EnumHand.OFF_HAND
                : legacyconnector.v1_12_2.net.minecraft.util.EnumHand.MAIN_HAND;
    }

    private static net.neoforged.neoforge.common.util.TriState tri(Event.Result r) {
        return r == Event.Result.ALLOW ? net.neoforged.neoforge.common.util.TriState.TRUE
                : r == Event.Result.DENY ? net.neoforged.neoforge.common.util.TriState.FALSE : net.neoforged.neoforge.common.util.TriState.DEFAULT;
    }

    private static net.minecraft.world.InteractionResult result(legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult r) {
        return r == legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.SUCCESS ? net.minecraft.world.InteractionResult.SUCCESS
                : r == legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.FAIL ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS;
    }

    private static void registerLiving(IEventBus bus) {
        // 1.12.2 posted LivingAttackEvent and then LivingHurtEvent before armour, LivingDamageEvent after it
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> {
            boolean attack = wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingAttackEvent.class);
            boolean hurt = wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingHurtEvent.class);
            if (!attack && !hurt) return;
            var entity = living(e.getEntity());
            if (entity == null) return;
            var source = legacyconnector.v1_12_2.net.minecraft.util.DamageSource.mcc$of(e.getSource());
            if (attack && post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingAttackEvent(entity, source, e.getAmount()))) {
                e.setCanceled(true);
                return;
            }
            if (hurt) {
                // 1.12 posted LivingHurtEvent in damageEntity: after the hurt cooldown, before armour; canceling it dealt no damage but the hit still
                // counted (hurt animation, knockback, cooldown). Posted here (before the cooldown) a cancel refused the whole attack: Techguns
                // cancels it for its NPCs and applies the damage with its own armour system, so melee never hurt them. The modern armour step
                // (inside actuallyHurt, after the cooldown) runs this reduction function first, which is where the legacy event is posted.
                e.addReductionModifier(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR, (container, reduction) -> {
                    float before = container.getNewDamage();
                    var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingHurtEvent(entity, source, before);
                    if (post(event)) return before; // no damage left (armour takes all of it)
                    float after = event.getAmount();
                    if (after == before) return reduction;
                    if (after <= 0.0F) return before;
                    // a changed amount: the armour's share scales with it
                    container.setNewDamage(after);
                    return before > 0.0F ? reduction * (after / before) : 0.0F;
                });
            }
        });
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDamageEvent.class)) return;
            var entity = living(e.getEntity());
            if (entity == null) return;
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDamageEvent(entity,
                    legacyconnector.v1_12_2.net.minecraft.util.DamageSource.mcc$of(e.getSource()), e.getNewDamage());
            // the modern event can no longer be canceled here: a canceled legacy one deals no damage
            if (post(event)) e.setNewDamage(0);
            else e.setNewDamage(event.getAmount());
        });
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDeathEvent.class)) return;
            var entity = living(e.getEntity());
            if (entity != null && post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDeathEvent(entity,
                    legacyconnector.v1_12_2.net.minecraft.util.DamageSource.mcc$of(e.getSource())))) {
                e.setCanceled(true);
            }
        });
        // 1.12.2: a dying player's drops go through PlayerDropsEvent (Tombstone, soulbound mods), everything else through LivingDropsEvent
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) -> {
            boolean isPlayer = e.getEntity() instanceof net.minecraft.world.entity.player.Player;
            Class<? extends Event> type = isPlayer ? legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerDropsEvent.class
                    : legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDropsEvent.class;
            if (!wants(type) && !(isPlayer && wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDropsEvent.class))) return;
            var entity = living(e.getEntity());
            if (entity == null) return;
            java.util.ArrayList<legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem> drops = new java.util.ArrayList<>();
            for (var item : e.getDrops()) if (EntityBridge1122.wrap(item) instanceof legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem legacyItem) drops.add(legacyItem);
            var source = legacyconnector.v1_12_2.net.minecraft.util.DamageSource.mcc$of(e.getSource());
            legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDropsEvent legacy = isPlayer && entity instanceof EntityPlayer p
                    ? new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerDropsEvent(p, source, drops, e.isRecentlyHit())
                    : new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingDropsEvent(entity, source, drops, 0, e.isRecentlyHit());
            if (post(legacy)) {
                e.setCanceled(true);
                return;
            }
            // listeners may have removed drops or added their own: the modern list becomes what the legacy list holds
            e.getDrops().clear();
            for (var item : drops) {
                if (item != null && item.mcc$entity instanceof net.minecraft.world.entity.item.ItemEntity modern) e.getDrops().add(modern);
            }
        });
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingFallEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingFallEvent.class)) return;
            var entity = living(e.getEntity());
            if (entity == null) return;
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingFallEvent(entity, e.getDistance(), e.getDamageMultiplier());
            if (post(event)) e.setCanceled(true);
            e.setDistance(event.getDistance());
            e.setDamageMultiplier(event.getDamageMultiplier());
        });
        bus.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent.class)) return;
            var entity = living(e.getEntity());
            if (entity != null) post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent(entity));
        });
        CoremodSites1122.register(bus); // hooks of 1.12.2 coremods in Minecraft's own classes, replayed generically
        bus.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Pre e) -> {
            if (!(e.getEntity() instanceof net.minecraft.world.entity.LivingEntity)
                    || !wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent.class)) return;
            var entity = living(e.getEntity());
            if (entity != null && post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent(entity))) e.setCanceled(true);
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.Clone.class)) return;
            EntityPlayer player = player(e.getEntity()), original = player(e.getOriginal());
            if (player != null && original != null) post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.Clone(player, original, e.isWasDeath()));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed.class)) return;
            EntityPlayer player = player(e.getEntity());
            if (player == null) return;
            var at = e.getPosition().map(EventBridge1122::pos).orElse(legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.ORIGIN);
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed(player, StatesBridge1122.toLegacy(e.getState()), e.getOriginalSpeed(), at);
            if (post(event)) e.setCanceled(true);
            else e.setNewSpeed(event.getNewSpeed());
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.StartTracking.class)) return;
            EntityPlayer player = player(e.getEntity());
            if (player != null) post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.StartTracking(player, EntityBridge1122.wrap(e.getTarget())));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.StopTracking e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.StopTracking.class)) return;
            EntityPlayer player = player(e.getEntity());
            if (player != null) post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerEvent.StopTracking(player, EntityBridge1122.wrap(e.getTarget())));
        });
    }

    private static void registerInteractions(IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class)) return;
            EntityPlayer player = player(e.getEntity());
            if (player == null) return;
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, hand(e.getHand()),
                    pos(e.getPos()), face(e.getFace()), vec(e.getHitVec().getLocation()));
            if (post(event)) {
                e.setCanceled(true);
                e.setCancellationResult(result(event.getCancellationResult()));
                return;
            }
            e.setUseBlock(tri(event.getUseBlock()));
            e.setUseItem(tri(event.getUseItem()));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem.class)) return;
            EntityPlayer player = player(e.getEntity());
            if (player == null) return;
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem(player, hand(e.getHand()));
            if (post(event)) {
                e.setCanceled(true);
                e.setCancellationResult(result(event.getCancellationResult()));
            }
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.class)) return;
            EntityPlayer player = player(e.getEntity());
            if (player == null) return;
            var p = e.getPos();
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock(player, pos(p), face(e.getFace()),
                    new legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d(p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D));
            if (post(event)) {
                e.setCanceled(true);
                return;
            }
            e.setUseBlock(tri(event.getUseBlock()));
            e.setUseItem(tri(event.getUseItem()));
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract.class)) return;
            EntityPlayer player = player(e.getEntity());
            var target = EntityBridge1122.wrap(e.getTarget());
            if (player == null || target == null) return;
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract(player, hand(e.getHand()), target);
            if (post(event)) {
                e.setCanceled(true);
                e.setCancellationResult(result(event.getCancellationResult()));
            }
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific.class)) return;
            EntityPlayer player = player(e.getEntity());
            var target = EntityBridge1122.wrap(e.getTarget());
            if (player == null || target == null) return;
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific(player, hand(e.getHand()), target, vec(e.getLocalPos()));
            if (post(event)) {
                e.setCanceled(true);
                e.setCancellationResult(result(event.getCancellationResult()));
            }
        });
        // shears on IShearable blocks (leaves, bushes): 1.12's ItemShears.onBlockStartBreak
        bus.addListener(net.neoforged.bus.api.EventPriority.LOW, Shears1122::onBreak);
        // Forge's Item.onBlockStartBreak of a legacy item (NeoForge has no such hook): after the break event, true cancels the break. Area
        // tools break their other blocks here; the blocks they break themselves are no new start.
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) -> {
            if (e.isCanceled() || START_BREAK.get() || !(e.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            var stack = sp.getMainHandItem();
            if (!(stack.getItem() instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Item item)) return;
            START_BREAK.set(true);
            try {
                if (item.mcc$blockStartBreak(stack, e.getPos(), sp)) e.setCanceled(true);
            } finally {
                START_BREAK.set(false);
            }
        });
        bus.addListener((net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.world.BlockEvent.BreakEvent.class)) return;
            if (!(e.getLevel() instanceof net.minecraft.world.level.Level level)) return;
            var legacyState = StatesBridge1122.toLegacy(e.getState());
            if (legacyState == null) return; // a block 1.12 never had
            var event = new legacyconnector.v1_12_2.net.minecraftforge.event.world.BlockEvent.BreakEvent(WorldBridge1122.wrap(level), pos(e.getPos()),
                    legacyState, player(e.getPlayer()));
            if (post(event)) e.setCanceled(true);
        });
        bus.addListener((net.neoforged.neoforge.event.level.BlockDropsEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent.class)) return;
            harvestDrops(e);
        });
    }

    /**
     * HarvestDropsEvent over the modern drops: the legacy list holds the dropped stacks; if handlers change it (or lower the drop
     * chance) the item entities are rebuilt from it at the block.
     */
    private static void harvestDrops(net.neoforged.neoforge.event.level.BlockDropsEvent e) {
        var level = e.getLevel();
        java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> drops = new java.util.ArrayList<>();
        for (var entity : e.getDrops()) drops.add(Stacks1122.fromModern(entity.getItem()));
        java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> before = new java.util.ArrayList<>();
        for (var d : drops) before.add(d.copy());
        var breaker = e.getBreaker() instanceof net.minecraft.world.entity.player.Player p ? player(p) : null;
        int fortune = 0;
        boolean silk = false;
        if (!e.getTool().isEmpty()) {
            var enchantments = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            fortune = e.getTool().getEnchantmentLevel(enchantments.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE));
            silk = e.getTool().getEnchantmentLevel(enchantments.getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH)) > 0;
        }
        var legacyState = StatesBridge1122.toLegacy(e.getState());
        if (legacyState == null) return; // a block 1.12 never had: no legacy handler knows it (and none expects a null state)
        var event = new legacyconnector.v1_12_2.net.minecraftforge.event.world.BlockEvent.HarvestDropsEvent(WorldBridge1122.wrap(level), pos(e.getPos()),
                legacyState, fortune, 1.0F, drops, breaker, silk);
        post(event);
        boolean changed = event.getDropChance() < 1.0F || drops.size() != before.size();
        for (int i = 0; !changed && i < drops.size(); i++) {
            changed = !legacyconnector.v1_12_2.net.minecraft.item.ItemStack.areItemStacksEqual(drops.get(i), before.get(i));
        }
        if (!changed) return;
        e.getDrops().clear();
        var at = e.getPos();
        for (var stack : drops) {
            if (stack == null || stack.isEmpty() || level.random.nextFloat() > event.getDropChance()) continue;
            var item = new net.minecraft.world.entity.item.ItemEntity(level, at.getX() + 0.5D, at.getY() + 0.5D, at.getZ() + 0.5D, Stacks1122.toModern(stack));
            item.setDefaultPickUpDelay();
            e.getDrops().add(item);
        }
    }

    private static int dimension(net.minecraft.server.MinecraftServer server, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key) {
        var level = server == null ? null : server.getLevel(key);
        return level == null ? 0 : WorldBridge1122.dimensionId(level);
    }

    /** 1.12.2 posted WorldTickEvent for server worlds (the client had ClientTickEvent). */
    private static void worldTick(net.minecraft.world.level.Level level, TickEvent.Phase phase) {
        if (level.isClientSide() || !wants(TickEvent.WorldTickEvent.class)) return;
        post(new TickEvent.WorldTickEvent(Side.SERVER, phase, WorldBridge1122.wrap(level)));
    }

    private static void playerTick(net.minecraft.world.entity.player.Player p, TickEvent.Phase phase) {
        if (!wants(TickEvent.PlayerTickEvent.class)) return;
        EntityPlayer player = player(p);
        if (player != null) post(new TickEvent.PlayerTickEvent(phase, player));
    }

    /**
     * The END of the render tick, posted while the frame's screen or HUD is drawn; the caller has begun a GUI render context. 1.12 posted it after the
     * whole frame in the overlay's coordinates, and mods draw their HUDs from it (Galacticraft's launch countdown, rocket and lander displays, #336),
     * which draws nothing once the GUI pass is over.
     */
    public static void renderTickEnd(float partial) {
        frameEndPosted = true;
        if (wants(TickEvent.RenderTickEvent.class)) post(new TickEvent.RenderTickEvent(TickEvent.Phase.END, partial));
    }

    /** The current frame's END has been posted from the GUI pass. */
    private static boolean frameEndPosted;

    private static final class Client {
        /** The connection ClientConnectedToServerEvent was posted for: once per connection, before its first world or login, whichever comes first. */
        private static volatile Object connectedPostedFor;

        private static void connected(net.minecraft.network.Connection connection) {
            if (connection == null || connectedPostedFor == connection) return;
            connectedPostedFor = connection;
            if (wants(FMLNetworkEvent.ClientConnectedToServerEvent.class))
                post(new FMLNetworkEvent.ClientConnectedToServerEvent(legacyconnector.v1_12_2.net.minecraft.network.NetworkManager.mcc$of(connection), "MODDED"));
        }

        static void register(IEventBus bus) {
            // 1.12 posted it when the connection opened: mods reset their per-session client state there (without it Sync's camera zoom state
            // stayed at its zero defaults and hid the HUD, #393)
            bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, (net.neoforged.neoforge.event.level.LevelEvent.Load e) -> {
                if (!e.getLevel().isClientSide()) return;
                var listener = net.minecraft.client.Minecraft.getInstance().getConnection();
                if (listener != null) connected(listener.getConnection());
            });
            bus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn e) -> connected(e.getConnection()));
            bus.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> {
                if (e.getConnection() == null) return;
                connectedPostedFor = null;
                if (wants(FMLNetworkEvent.ClientDisconnectionFromServerEvent.class))
                    post(new FMLNetworkEvent.ClientDisconnectionFromServerEvent(legacyconnector.v1_12_2.net.minecraft.network.NetworkManager.mcc$of(e.getConnection())));
            });
            bus.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> itemTooltip(e));
            bus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Pre e) -> {
                if (wants(TickEvent.ClientTickEvent.class)) post(new TickEvent.ClientTickEvent(TickEvent.Phase.START));
            });
            bus.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post e) -> {
                if (wants(TickEvent.ClientTickEvent.class)) post(new TickEvent.ClientTickEvent(TickEvent.Phase.END));
            });
            bus.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) -> {
                frameEndPosted = false;
                if (wants(TickEvent.RenderTickEvent.class)) post(new TickEvent.RenderTickEvent(TickEvent.Phase.START, e.getPartialTick().getGameTimeDeltaPartialTick(false)));
            });
            bus.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) -> {
                // normally posted from the GUI pass (renderTickEnd); a frame that drew neither a screen nor the HUD (F1) still ends here
                if (!frameEndPosted && wants(TickEvent.RenderTickEvent.class) && net.minecraft.client.Minecraft.getInstance().screen == null) post(new TickEvent.RenderTickEvent(TickEvent.Phase.END, e.getPartialTick().getGameTimeDeltaPartialTick(false)));
            });
        }
    }

    /** In a class of its own: verifying the bridge must not load the local player class on a dedicated server. */
    private static final class LocalViewer {
        static net.minecraft.world.entity.player.Player get() {
            return net.minecraft.client.Minecraft.getInstance().player;
        }
    }

    /**
     * {@link ItemBridge1122#properties} gives a damageable 1.12 item max damage + 1 (1.12 broke at damage > max, the modern game at damage >= max), so the
     * advanced tooltip's "Durability: x / y" read one higher than in the original (IC2 Classic jetpack, inactive fuel cell: #233). Show the 1.12 numbers.
     */
    private static void legacyDurabilityLine(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        var stack = e.getItemStack();
        if (stack.isEmpty() || !stack.isDamageableItem()) return;
        var item = stack.getItem();
        if (!(item instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Item
                || item instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockItem
                || item instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.TwinOreItem1122)) return;
        var lines = e.getToolTip();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && "item.durability".equals(t.getKey())) {
                int max = stack.getMaxDamage() - 1;
                lines.set(i, net.minecraft.network.chat.Component.translatable("item.durability", max - stack.getDamageValue(), max)
                        .withStyle(lines.get(i).getStyle()));
            }
        }
    }

    /** 1.12.2 tooltip handlers edit a list of formatted strings: unchanged lines keep their modern component. */
    private static void itemTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        legacyDurabilityLine(e);
        var type = legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.ItemTooltipEvent.class;
        if (!wants(type) || e.getItemStack().isEmpty()) return;
        // the creative search index builds tooltips with no player; handlers read the player's world unguarded
        var modern = e.getEntity() != null ? e.getEntity() : LocalViewer.get();
        if (modern == null) return;
        EntityPlayer player = player(modern);
        if (player == null) return;
        java.util.List<net.minecraft.network.chat.Component> original = new java.util.ArrayList<>(e.getToolTip());
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (var c : original) lines.add(c.getString());
        var before = java.util.List.copyOf(lines);
        post(new legacyconnector.v1_12_2.net.minecraftforge.event.entity.player.ItemTooltipEvent(Stacks1122.fromModern(e.getItemStack()), player, lines,
                e.getFlags().isAdvanced()));
        if (lines.equals(before)) return;
        e.getToolTip().clear();
        int from = 0;
        for (String line : lines) {
            int at = from;
            while (at < before.size() && !before.get(at).equals(line)) at++;
            if (at < before.size()) {
                e.getToolTip().add(original.get(at));
                from = at + 1;
            } else {
                e.getToolTip().add(net.minecraft.network.chat.Component.literal(String.valueOf(line)));
            }
        }
    }

    // ------------------------------------------------------------------ area F: FML item pickup

    private static void registerAreaF(IEventBus bus) {
        // a player throws an item out: posted before the item entity is spawned, as Forge 1.12 did (mods look for items next to it, e.g. to revive a tamed mob)
        bus.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> {
            if (!wants(legacyconnector.v1_12_2.net.minecraftforge.event.entity.item.ItemTossEvent.class) || player(e.getPlayer()) == null) return;
            if (!(EntityBridge1122.wrap(e.getEntity()) instanceof legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem item)) return;
            var legacy = new legacyconnector.v1_12_2.net.minecraftforge.event.entity.item.ItemTossEvent(item, player(e.getPlayer()));
            if (post(legacy)) e.setCanceled(true);
        });
        bus.addListener((net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post e) -> {
            if (!wants(PlayerEvent.ItemPickupEvent.class) || player(e.getPlayer()) == null) return;
            var item = EntityBridge1122.wrap(e.getItemEntity()) instanceof legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem i ? i : null;
            var picked = e.getOriginalStack().copy();
            picked.setCount(e.getOriginalStack().getCount() - e.getCurrentStack().getCount());
            if (picked.isEmpty()) return;
            post(new PlayerEvent.ItemPickupEvent(player(e.getPlayer()), item, Stacks1122.fromModern(picked)));
        });
    }
}
