package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import com.google.common.collect.ImmutableSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.cpw.mods.fml.common.registry.VillagerRegistry;
import legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityVillager;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.village.MerchantRecipe;
import legacyconnector.v1_7_10.net.minecraft.village.MerchantRecipeList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import org.kylepitcock.legacyconnector.core.pack.GeneratedPack;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge's numeric villager professions as modern ones. Ids 0-4 are the vanilla farmer, librarian, priest, smith and
 * butcher; every id a mod registers becomes a {@code minecraft:villager_<id>} profession with the mod's skin as its
 * clothes layer and its trade handlers' trades (in the minecraft namespace: a legacy villager is a vanilla villager with
 * another job, and Jade and the like name a villager's mod after its profession's namespace, which read "Legacy Connector"); some freshly spawned unemployed villagers take such a profession (the
 * modern villages have no hook for legacy village components).
 */
public final class VillagerBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Villagers");
    private static final Map<Integer, VillagerProfession> CUSTOM = new ConcurrentHashMap<>();
    private static final Map<Integer, ResourceLocation> SKINS = new ConcurrentHashMap<>();
    private static final Map<Integer, List<VillagerRegistry.IVillageTradeHandler>> HANDLERS = new ConcurrentHashMap<>();
    private static final List<VillagerRegistry.IVillageCreationHandler> CREATION_HANDLERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** A share of unemployed villagers become a modded profession when they first appear. */
    private static final float ADOPTION_CHANCE = 0.3F;
    private static boolean registered;

    private VillagerBridge() {}

    public static void register() {
        if (registered) return;
        registered = true;
        NeoForge.EVENT_BUS.addListener(VillagerBridge::onTrades);
        NeoForge.EVENT_BUS.addListener(VillagerBridge::onJoin);
        GeneratedPack.addContributor(VillagerBridge::contribute);
    }

    // ------------------------------------------------------------------ registration

    public static void registerId(int id) {
        if (id >= 0 && id <= 4) return;
        CUSTOM.computeIfAbsent(id, i -> {
            ResourceLocation key = ResourceLocation.withDefaultNamespace("villager_" + i);
            var poi = jobSite(i);
            VillagerProfession profession = new VillagerProfession("villager_" + i, holder -> poi != null && holder.is(poi), holder -> poi != null && holder.is(poi),
                    ImmutableSet.of(), ImmutableSet.of(), null);
            // 1.7.10 professions had no names: the trade screen showed "entity.minecraft.villager.legacyconnector.villager_243"
            org.kylepitcock.legacyconnector.core.pack.GeneratedTranslations.put("en_us", translationKey(i), SKINS.containsKey(i) ? nameFromSkin(SKINS.get(i)) : "Villager");
            try {
                VillagerProfession registered = LegacyRegistrar.register(BuiltInRegistries.VILLAGER_PROFESSION, key, profession);
                aliasOldKey(i, key);
                return registered;
            } catch (RuntimeException e) {
                LOG.warn("Could not register villager profession {}: {}", i, e.toString());
                return null;
            }
        });
        register();
    }

    /**
     * The point of interest of a profession's job site when {@code villagers.jobSites} maps it to a block (1.7.10 professions declare none):
     * a POI type {@code minecraft:villager_<id>_job} of that block's states (NeoForge maps the states when the type is registered; a block that is another profession's job site is refused), which the profession accepts as its job site.
     */
    private static net.minecraft.resources.ResourceKey<net.minecraft.world.entity.ai.village.poi.PoiType> jobSite(int id) {
        String block = org.kylepitcock.legacyconnector.core.LegacyConfig.villagerJobSites().get(id);
        if (block == null) return null;
        var blockId = ResourceLocation.tryParse(block);
        var found = blockId == null ? Optional.<net.minecraft.world.level.block.Block>empty() : BuiltInRegistries.BLOCK.getOptional(blockId);
        if (found.isEmpty()) {
            LOG.warn("villagers.jobSites: block {} of profession {} does not exist", block, id);
            return null;
        }
        try {
            var key = ResourceLocation.withDefaultNamespace("villager_" + id + "_job");
            var states = com.google.common.collect.ImmutableSet.copyOf(found.get().getStateDefinition().getPossibleStates());
            var type = LegacyRegistrar.register(BuiltInRegistries.POINT_OF_INTEREST_TYPE, key, new net.minecraft.world.entity.ai.village.poi.PoiType(states, 1, 1));
            return type == null ? null : net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.POINT_OF_INTEREST_TYPE, key);
        } catch (RuntimeException e) {
            LOG.warn("Could not register the job site of villager profession {}: {}", id, e.toString());
            return null;
        }
    }

    /** Villagers saved while the professions were {@code legacyconnector:villager_<id>} keep their job. */
    private static void aliasOldKey(int id, ResourceLocation key) {
        try {
            BuiltInRegistries.VILLAGER_PROFESSION.addAlias(ResourceLocation.fromNamespaceAndPath("legacyconnector", "villager_" + id), key);
        } catch (RuntimeException e) {
            LOG.debug("No alias for the old key of villager profession {}: {}", id, e.toString());
        }
    }

    public static void registerSkin(int id, ResourceLocation skin) {
        SKINS.put(id, skin);
        if (id > 4) org.kylepitcock.legacyconnector.core.pack.GeneratedTranslations.put("en_us", translationKey(id), nameFromSkin(skin));
    }

    /** Vanilla's key for a villager of a profession in the minecraft namespace (Villager.getTypeName). */
    private static String translationKey(int id) {
        return "entity.minecraft.villager.villager_" + id;
    }

    /** A display name from the skin's file name ({@code villager_wizard.png} is "Wizard"); "Villager" when nothing is left. */
    static String nameFromSkin(ResourceLocation skin) {
        String file = skin.getPath();
        file = file.substring(file.lastIndexOf('/') + 1).replaceFirst("[.]png$", "");
        String[] words = file.replaceAll("([a-z])([A-Z])", "$1 $2").split("[_ .-]+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            String lw = w.toLowerCase(java.util.Locale.ROOT);
            if (lw.isEmpty() || lw.equals("villager") || lw.equals("skin") || lw.equals("texture") || lw.equals(skin.getNamespace())) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(lw.charAt(0))).append(lw.substring(1));
        }
        return sb.length() == 0 ? "Villager" : sb.toString();
    }

    public static ResourceLocation skin(int id) {
        return SKINS.get(id);
    }

    /** Whether villagers of the profession wear a 1.7.10 skin: the whole villager, for a model without the modern hat. */
    public static boolean wearsLegacySkin(VillagerProfession profession) {
        for (var e : CUSTOM.entrySet()) {
            if (e.getValue() == profession) return SKINS.containsKey(e.getKey());
        }
        return false;
    }

    public static Collection<Integer> registeredIds() {
        List<Integer> ids = new ArrayList<>(List.of(0, 1, 2, 3, 4));
        ids.addAll(CUSTOM.keySet());
        return ids;
    }

    public static void registerTradeHandler(int id, VillagerRegistry.IVillageTradeHandler handler) {
        HANDLERS.computeIfAbsent(id, i -> new ArrayList<>()).add(handler);
        register();
    }

    public static void registerCreationHandler(VillagerRegistry.IVillageCreationHandler handler) {
        CREATION_HANDLERS.add(handler);
        LegacyVillages.register();
    }

    public static List<VillagerRegistry.IVillageCreationHandler> creationHandlers() {
        return CREATION_HANDLERS;
    }

    // ------------------------------------------------------------------ profession ids

    public static VillagerProfession professionOf(int id) {
        return switch (id) {
            case 0 -> VillagerProfession.FARMER;
            case 1 -> VillagerProfession.LIBRARIAN;
            case 2 -> VillagerProfession.CLERIC;
            case 3 -> VillagerProfession.ARMORER;
            case 4 -> VillagerProfession.BUTCHER;
            default -> CUSTOM.get(id);
        };
    }

    public static int idOf(VillagerProfession profession) {
        if (profession == VillagerProfession.FARMER) return 0;
        if (profession == VillagerProfession.LIBRARIAN) return 1;
        if (profession == VillagerProfession.CLERIC) return 2;
        if (profession == VillagerProfession.ARMORER || profession == VillagerProfession.WEAPONSMITH || profession == VillagerProfession.TOOLSMITH
                || profession == VillagerProfession.MASON || profession == VillagerProfession.LEATHERWORKER) {
            return 3;
        }
        if (profession == VillagerProfession.BUTCHER || profession == VillagerProfession.FISHERMAN || profession == VillagerProfession.SHEPHERD) return 4;
        for (var e : CUSTOM.entrySet()) if (e.getValue() == profession) return e.getKey();
        return 0;
    }

    /** A villager of a legacy profession standing at a position of a (generating) world, e.g. in a village component. */
    public static void spawn(legacyconnector.v1_7_10.net.minecraft.world.World world, int profession, double x, double y, double z) {
        var level = world.mcc$level();
        if (!(level instanceof net.minecraft.world.level.ServerLevelAccessor accessor)) return;
        Villager villager = net.minecraft.world.entity.EntityType.VILLAGER.create(accessor.getLevel());
        if (villager == null) return;
        villager.moveTo(x, y, z, 0.0F, 0.0F);
        villager.finalizeSpawn(accessor, accessor.getCurrentDifficultyAt(villager.blockPosition()), net.minecraft.world.entity.MobSpawnType.STRUCTURE, null);
        var p = professionOf(profession);
        if (p != null) {
            villager.setVillagerData(villager.getVillagerData().setProfession(p));
            villager.setVillagerXp(1);
        }
        accessor.addFreshEntityWithPassengers(villager);
    }

    // ------------------------------------------------------------------ trades

    public static void applyHandlers(int id, EntityVillager villager, MerchantRecipeList list, Random random) {
        for (var handler : HANDLERS.getOrDefault(id, List.of())) {
            try {
                handler.manipulateTradesForVillager(villager, list, random);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Trade handler {} failed: {}", handler.getClass().getName(), e.toString());
            }
        }
    }

    /**
     * A villager without a world, of the profession whose trades are asked for: trade handlers only read its profession and random, and most add
     * trades only when the profession is their own (a placeholder of profession 0 left every modded profession without trades).
     */
    private static EntityVillager placeholder(int profession) {
        try {
            var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            TradeVillager villager = (TradeVillager) ((sun.misc.Unsafe) f.get(null)).allocateInstance(TradeVillager.class);
            villager.profession = profession;
            return villager;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The placeholder's class: its profession is the one it was made for (it has no modern villager to read it from). */
    static final class TradeVillager extends EntityVillager {
        int profession;

        private TradeVillager() {
            super((net.minecraft.world.entity.LivingEntity) null); // never run: the placeholder is allocated without a constructor
        }

        @Override
        public int getProfession() {
            return profession;
        }
    }

    /** The modern offers of a villager as 1.7.10 trade recipes. */
    public static MerchantRecipeList recipesOf(Villager villager) {
        MerchantRecipeList out = new MerchantRecipeList();
        for (MerchantOffer offer : villager.getOffers()) {
            ItemStack buy = ItemStack.mcc$wrap(offer.getBaseCostA());
            ItemStack second = offer.getCostB().isEmpty() ? null : ItemStack.mcc$wrap(offer.getCostB());
            MerchantRecipe r = new MerchantRecipe(buy, second, ItemStack.mcc$wrap(offer.getResult()));
            for (int i = 0; i < offer.getUses(); i++) r.incrementToolUses();
            out.add(r);
        }
        return out;
    }

    private static void onTrades(VillagerTradesEvent event) {
        int id = idOf(event.getType());
        if (event.getType() != VillagerProfession.NONE && id == 0 && event.getType() != VillagerProfession.FARMER) return;
        List<VillagerRegistry.IVillageTradeHandler> handlers = HANDLERS.get(id);
        if (handlers == null || handlers.isEmpty()) return;
        MerchantRecipeList list = new MerchantRecipeList();
        applyHandlers(id, placeholder(id), list, new Random(id * 31L + 7));
        List<VillagerTrades.ItemListing> listings = event.getTrades().computeIfAbsent(1, k -> new ArrayList<>());
        for (Object o : list) {
            MerchantRecipe recipe = (MerchantRecipe) o;
            listings.add(listing(recipe));
        }
        if (!list.isEmpty()) LOG.info("Villager profession {}: {} legacy trade(s)", id, list.size());
    }

    private static VillagerTrades.ItemListing listing(MerchantRecipe recipe) {
        return (trader, random) -> {
            var buy = ItemStack.mcc$toModern(recipe.getItemToBuy());
            var sell = ItemStack.mcc$toModern(recipe.getItemToSell());
            if (buy == null || sell == null || buy.isEmpty() || sell.isEmpty()) return null;
            Optional<ItemCost> second = Optional.empty();
            if (recipe.hasSecondItemToBuy()) {
                var s = ItemStack.mcc$toModern(recipe.getSecondItemToBuy());
                if (s != null && !s.isEmpty()) second = Optional.of(new ItemCost(s.getItem(), s.getCount()));
            }
            return new MerchantOffer(new ItemCost(buy.getItem(), buy.getCount()), second, sell, 0, Math.max(1, recipe.getMaxTradeUses()), 5, 0.05F);
        };
    }

    // ------------------------------------------------------------------ professions of new villagers

    private static void onJoin(EntityJoinLevelEvent event) {
        if (CUSTOM.isEmpty() || event.loadedFromDisk() || event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Villager villager) || villager.isBaby()) return;
        if (villager.getVillagerData().getProfession() != VillagerProfession.NONE) return;
        if (villager.getRandom().nextFloat() >= ADOPTION_CHANCE) return;
        List<VillagerProfession> choices = new ArrayList<>();
        for (var p : CUSTOM.values()) if (p != null) choices.add(p);
        if (choices.isEmpty()) return;
        var profession = choices.get(villager.getRandom().nextInt(choices.size()));
        villager.setVillagerData(villager.getVillagerData().setProfession(profession));
        // A villager without a job site and without experience loses its profession again.
        villager.setVillagerXp(1);
    }

    // ------------------------------------------------------------------ skins

    private static void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.CLIENT_RESOURCES) return;
        for (var e : SKINS.entrySet()) {
            if (!CUSTOM.containsKey(e.getKey())) continue;
            ResourceLocation from = e.getValue();
            String target = "assets/minecraft/textures/entity/villager/profession/villager_" + e.getKey() + ".png";
            out.put(target, () -> withoutHat(read(from)));
            // a 1.7.10 skin was the whole villager: the biome type's hat (the swamp's and taiga's hoods) is not drawn over it
            out.put(target + ".mcmeta", () -> "{\"villager\":{\"hat\":\"full\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    /**
     * The skin with the areas of the modern model's hat (a layer over the head) and hat brim cleared: 1.7.10's villager model had neither, so a
     * skin may have anything there (often an opaque background), which drew a hat and covered the face.
     */
    static byte[] withoutHat(byte[] png) {
        if (png.length == 0) return png;
        try (com.mojang.blaze3d.platform.NativeImage image = com.mojang.blaze3d.platform.NativeImage.read(png)) {
            int scale = Math.max(1, image.getWidth() / 64);
            clear(image, 32 * scale, 0, 64 * scale, 18 * scale);   // hat: texture offset 32,0, box 8x10x8
            clear(image, 30 * scale, 47 * scale, 64 * scale, 64 * scale); // hat brim: texture offset 30,47, box 16x16x1
            return image.asByteArray();
        } catch (java.io.IOException | RuntimeException e) {
            LOG.debug("Villager skin left as it is: {}", e.toString());
            return png;
        }
    }

    private static void clear(com.mojang.blaze3d.platform.NativeImage image, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < Math.min(y1, image.getHeight()); y++) {
            for (int x = x0; x < Math.min(x1, image.getWidth()); x++) image.setPixelRGBA(x, y, 0);
        }
    }

    private static byte[] read(ResourceLocation location) {
        try {
            var found = net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(location);
            if (found.isPresent()) {
                try (var in = found.get().open()) {
                    return in.readAllBytes();
                }
            }
        } catch (Exception | LinkageError e) {
            LOG.debug("Villager skin {} not readable yet: {}", location, e.toString());
        }
        return new byte[0];
    }
}
