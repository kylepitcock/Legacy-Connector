package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * 1.12.2 vanilla blocks and items as legacy objects over the modern ones. A field name maps to a modern registry name (mostly its
 * lower case; the 1.13 flattening renamed the rest, and variants selected by metadata become their first variant).
 */
public final class Vanilla1122 {
    private static final Map<String, String> BLOCK_NAMES = new HashMap<>();
    private static final Map<String, String> ITEM_NAMES = new HashMap<>();
    private static final Map<net.minecraft.world.item.Item, Item> ITEM_REVERSE = new IdentityHashMap<>();
    private static final Map<net.minecraft.world.level.block.Block, Block> BLOCK_REVERSE = new IdentityHashMap<>();

    static {
        String[] blocks = {"GRASS", "grass_block", "LOG", "oak_log", "LOG2", "acacia_log", "PLANKS", "oak_planks", "LEAVES", "oak_leaves",
                "LEAVES2", "acacia_leaves", "SAPLING", "oak_sapling", "WOOL", "white_wool", "STAINED_GLASS", "white_stained_glass",
                "STAINED_GLASS_PANE", "white_stained_glass_pane", "STAINED_HARDENED_CLAY", "white_terracotta", "HARDENED_CLAY", "terracotta",
                "STONEBRICK", "stone_bricks", "BRICK_BLOCK", "bricks", "MOB_SPAWNER", "spawner", "WEB", "cobweb", "TALLGRASS", "short_grass",
                "DEADBUSH", "dead_bush", "YELLOW_FLOWER", "dandelion", "RED_FLOWER", "poppy", "LIT_FURNACE", "furnace", "REEDS", "sugar_cane",
                "FENCE", "oak_fence", "FENCE_GATE", "oak_fence_gate", "WOODEN_DOOR", "oak_door", "WOODEN_SLAB", "oak_slab", "DOUBLE_WOODEN_SLAB",
                "oak_slab", "STONE_SLAB", "smooth_stone_slab", "DOUBLE_STONE_SLAB", "smooth_stone_slab", "WOODEN_BUTTON", "oak_button",
                "WOODEN_PRESSURE_PLATE", "oak_pressure_plate", "FLOWING_WATER", "water", "FLOWING_LAVA", "lava", "SNOW_LAYER", "snow", "SNOW",
                "snow_block", "QUARTZ_ORE", "nether_quartz_ore", "LIT_REDSTONE_LAMP", "redstone_lamp", "LIT_REDSTONE_ORE", "redstone_ore",
                "UNLIT_REDSTONE_TORCH", "redstone_torch", "POWERED_REPEATER", "repeater", "UNPOWERED_REPEATER", "repeater", "POWERED_COMPARATOR",
                "comparator", "UNPOWERED_COMPARATOR", "comparator", "DAYLIGHT_DETECTOR_INVERTED", "daylight_detector", "STANDING_SIGN", "oak_sign",
                "WALL_SIGN", "oak_wall_sign", "FROSTED_ICE", "frosted_ice", "PISTON_EXTENSION", "moving_piston", "WATERLILY", "lily_pad",
                "MELON_BLOCK", "melon", "GOLDEN_RAIL", "powered_rail", "NOTEBLOCK", "note_block", "TRAPDOOR", "oak_trapdoor", "END_BRICKS",
                "end_stone_bricks", "GRASS_PATH", "dirt_path", "CONCRETE", "white_concrete", "CONCRETE_POWDER", "white_concrete_powder",
                "CARPET", "white_carpet", "RED_SANDSTONE_STAIRS", "red_sandstone_stairs", "OAK_STAIRS", "oak_stairs", "BREWING_STAND",
                "brewing_stand", "COBBLESTONE_WALL", "cobblestone_wall", "SKULL", "skeleton_skull", "BED", "red_bed", "FLOWER_POT", "flower_pot",
                "PUMPKIN", "carved_pumpkin", "LIT_PUMPKIN", "jack_o_lantern", "MONSTER_EGG", "infested_stone", "SILVER_SHULKER_BOX", "light_gray_shulker_box",
                "PURPLE_SHULKER_BOX", "purple_shulker_box"};
        for (int i = 0; i < blocks.length; i += 2) BLOCK_NAMES.put(blocks[i], blocks[i + 1]);
        String[] items = {"REEDS", "sugar_cane", "NETHERBRICK", "nether_brick", "SPECKLED_MELON", "glistering_melon_slice", "MELON", "melon_slice",
                "SKULL", "skeleton_skull", "FIREWORK_CHARGE", "firework_star", "FIREWORKS", "firework_rocket", "COOKED_FISH", "cooked_cod",
                "FISH", "cod", "EMPTY_MAP", "map", "EYE_OF_ENDER", "ender_eye", "POTIONITEM", "potion", "SIGN", "oak_sign", "BED", "red_bed",
                "BOAT", "oak_boat", "OAK_DOOR", "oak_door", "WOODEN_DOOR", "oak_door", "DYE", "bone_meal", "COMMAND_BLOCK_MINECART", "command_block_minecart",
                "CHORUS_FRUIT_POPPED", "popped_chorus_fruit", "BANNER", "white_banner", "BOOK", "book", "WRITABLE_BOOK", "writable_book",
                "RECORD_13", "music_disc_13", "RECORD_CAT", "music_disc_cat", "RECORD_BLOCKS", "music_disc_blocks", "RECORD_CHIRP", "music_disc_chirp",
                "RECORD_FAR", "music_disc_far", "RECORD_MALL", "music_disc_mall", "RECORD_MELLOHI", "music_disc_mellohi", "RECORD_STAL", "music_disc_stal",
                "RECORD_STRAD", "music_disc_strad", "RECORD_WARD", "music_disc_ward", "RECORD_11", "music_disc_11", "RECORD_WAIT", "music_disc_wait",
                "SPAWN_EGG", "pig_spawn_egg", "MUTTON", "mutton", "BEEF", "beef", "CHICKEN", "chicken", "PORKCHOP", "porkchop", "REDSTONE", "redstone",
                "COMPARATOR", "comparator", "REPEATER", "repeater", "TOTEM_OF_UNDYING", "totem_of_undying", "ENCHANTED_BOOK", "enchanted_book",
                "MILK_BUCKET", "milk_bucket", "SKELETON_SKULL", "skeleton_skull"};
        for (int i = 0; i < items.length; i += 2) ITEM_NAMES.put(items[i], items[i + 1]);
    }

    /** 1.12 registry paths that are not the lower-case field name (and the reverse, for lookups by name). */
    private static final Map<String, String> LEGACY_PATHS = Map.of("POTIONITEM", "potion", "EMPTY_MAP", "map",
            "OAK_DOOR", "wooden_door", "OAK_FENCE", "fence", "OAK_FENCE_GATE", "fence_gate", "SLIME_BLOCK", "slime");
    private static final Map<String, String> LEGACY_FIELDS = new HashMap<>();

    static {
        // more 1.13 flattening renames (legacy field -> modern id of the first variant)
        String[] more = {"DOUBLE_PLANT", "sunflower", "STONE_SLAB2", "red_sandstone_slab", "DOUBLE_STONE_SLAB2", "red_sandstone_slab",
                "PURPUR_DOUBLE_SLAB", "purpur_slab", "RED_NETHER_BRICK", "red_nether_bricks", "MAGMA", "magma_block", "PORTAL", "nether_portal",
                "STONE_STAIRS", "cobblestone_stairs", "NETHER_BRICK", "nether_bricks", "SLIME_BLOCK", "slime_block", "STANDING_BANNER", "white_banner",
                "WALL_BANNER", "white_wall_banner", "SILVER_GLAZED_TERRACOTTA", "light_gray_glazed_terracotta", "QUARTZ_BLOCK", "quartz_block",
                "RED_MUSHROOM_BLOCK", "red_mushroom_block", "BROWN_MUSHROOM_BLOCK", "brown_mushroom_block", "WEB", "cobweb",
                "END_PORTAL", "end_portal", "LIT_PUMPKIN", "jack_o_lantern", "UNLIT_REDSTONE_TORCH", "redstone_torch", "PISTON_HEAD", "piston_head",
                "SPONGE", "sponge", "STONE", "stone", "DIRT", "dirt", "SAND", "sand", "SANDSTONE", "sandstone", "RED_SANDSTONE", "red_sandstone",
                "PRISMARINE", "prismarine", "COBBLESTONE_WALL", "cobblestone_wall", "ANVIL", "anvil", "QUARTZ_ORE", "nether_quartz_ore"};
        for (int i = 0; i < more.length; i += 2) BLOCK_NAMES.putIfAbsent(more[i], more[i + 1]);
        LEGACY_PATHS.forEach((field, path) -> LEGACY_FIELDS.put(path, field));
        // 1.12 Items.MAP is the empty map (ItemEmptyMap, "map") and Items.FILLED_MAP the drawn one; ITEM_NAMES once swapped them
        ITEM_NAMES.put("MAP", "map");
    }

    private static String legacyPath(String field) {
        return LEGACY_PATHS.getOrDefault(field, field.toLowerCase(java.util.Locale.ROOT));
    }

    private static String fieldOf(String legacyPath) {
        return LEGACY_FIELDS.getOrDefault(legacyPath, legacyPath.toUpperCase(java.util.Locale.ROOT));
    }

    private Vanilla1122() {}

    private static ResourceLocation find(net.minecraft.core.Registry<?> registry, String path) {
        ResourceLocation id = ResourceLocation.withDefaultNamespace(path);
        if (registry.containsKey(id)) return id;
        for (String prefix : new String[] {"oak_", "white_"}) {
            id = ResourceLocation.withDefaultNamespace(prefix + path);
            if (registry.containsKey(id)) return id;
        }
        return null;
    }

    public static Block block(String field) {
        String legacy = legacyPath(field);
        Block b = field.endsWith("_STAIRS") ? new VanillaStairs() : new VanillaBlock(field.equals("AIR") ? Material.AIR : Material.ROCK);
        b.setRegistryName("minecraft", legacy);
        ResourceLocation id = find(BuiltInRegistries.BLOCK, BLOCK_NAMES.getOrDefault(field, legacy));
        if (id != null) {
            var modern = org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.BLOCK, id);
            VanillaBlocks1122.bind(b, modern);
            synchronized (Vanilla1122.class) {
                BLOCK_REVERSE.putIfAbsent(modern, b);
            }
        }
        Registries1122.BLOCKS.registerVanilla(b);
        return b;
    }

    private static final Map<net.minecraft.world.item.Item, Item> STAND_INS = new IdentityHashMap<>();

    /**
     * A legacy stand-in for a modern item 1.12.2 never had (copper ingot, a modern mod's item): an unregistered legacy {@code Item} named like
     * the modern one, mapping back to it (stack conversions, the addon API). It joins the legacy item registry, as the wrapper, the first time
     * its numeric id is asked ({@link #adoptStandIn}).
     */
    public static synchronized Item standIn(net.minecraft.world.item.Item modern) {
        Item existing = STAND_INS.get(modern);
        if (existing != null) return existing;
        // the same legacy object as the registered wrapper, once there is one: two objects for one modern item never compare equal
        // (a Thermal furnace's output check, ItemStack.isItemEqual, compares Item identity)
        Item registered = ITEM_REVERSE.get(modern);
        if (registered != null) return registered;
        ensureLoaded();
        // Loading vanilla constants may have installed the canonical wrapper reentrantly.
        registered = ITEM_REVERSE.get(modern);
        if (registered != null) return registered;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(modern);
        Item i = wrap(modern);
        i.setRegistryName(id.getNamespace(), id.getPath());
        i.mcc$modern = modern;
        i.mcc$vanillaModern = modern;
        STAND_INS.put(modern, i);
        return i;
    }

    /**
     * Registers a stand-in made by {@link #standIn} as the item's legacy wrapper (same object), so it gets a numeric id that never changes
     * afterwards. Returns false for anything that is not a stand-in.
     */
    public static synchronized boolean adoptStandIn(Item item) {
        Object modern = item.mcc$vanillaModern;
        if (!(modern instanceof net.minecraft.world.item.Item m) || STAND_INS.get(m) != item) return false;
        return itemForModern(m) == item;
    }

    /** The legacy wrapper of a modern vanilla item (made on first use). */
    public static synchronized Item itemForModern(net.minecraft.world.item.Item modern) {
        Item existing = ITEM_REVERSE.get(modern);
        if (existing != null) return existing;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(modern);
        Item stand = STAND_INS.get(modern);
        Item i = stand != null ? stand : wrap(modern);
        // Wrapping a seed can initialize Items, which may have installed its canonical object reentrantly.
        if (isVanillaSeed(modern) && (existing = ITEM_REVERSE.get(modern)) != null) return existing;
        if (i.getRegistryName() == null) i.setRegistryName(id.getNamespace(), id.getPath()); // a stand-in is named already
        i.mcc$modern = modern;
        i.mcc$vanillaModern = modern;
        ITEM_REVERSE.put(modern, i);
        Registries1122.ITEMS.registerVanilla(i);
        return i;
    }

    /** Bind a legacy API-compatible item wrapper to its native replacement for both stack directions. */
    public static synchronized void aliasItem(Item legacy, net.minecraft.world.item.Item modern) {
        if (legacy == null || modern == null) return;
        legacy.mcc$modern = modern;
        legacy.mcc$vanillaModern = modern;
        STAND_INS.put(modern, legacy);
        ITEM_REVERSE.put(modern, legacy);
    }

    public static synchronized Item item(String field) {
        String legacy = legacyPath(field);
        ResourceLocation id = find(BuiltInRegistries.ITEM, ITEM_NAMES.getOrDefault(field, BLOCK_NAMES.getOrDefault(field, legacy)));
        var modern = id == null ? null : org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.ITEM, id);
        // a stand-in made earlier for this modern item (a stack converted before the name was looked up) is the wrapper: one object per item
        Item stand = modern == null ? null : STAND_INS.get(modern);
        Item i = stand != null ? stand : wrap(modern);
        Item existing = isVanillaSeed(modern) || modern != null && modern == net.minecraft.world.item.Items.ENCHANTED_BOOK
                ? ITEM_REVERSE.get(modern) : null;
        if (existing != null) return existing;
        if (i.getRegistryName() == null) i.setRegistryName("minecraft", legacy);
        if (hasVanillaItemSubtypes(legacy)) i.setHasSubtypes(true);
        if (modern != null) {
            i.mcc$modern = modern;
            ITEM_REVERSE.putIfAbsent(modern, i);
            i.mcc$vanillaModern = modern;
        }
        Registries1122.ITEMS.registerVanilla(i);
        return i;
    }

    private static boolean isVanillaSeed(net.minecraft.world.item.Item modern) {
        return modern != null && (modern == net.minecraft.world.item.Items.CARROT || modern == net.minecraft.world.item.Items.POTATO
                || modern == net.minecraft.world.item.Items.WHEAT_SEEDS || modern == net.minecraft.world.item.Items.PUMPKIN_SEEDS
                || modern == net.minecraft.world.item.Items.MELON_SEEDS || modern == net.minecraft.world.item.Items.BEETROOT_SEEDS
                || modern == net.minecraft.world.item.Items.NETHER_WART);
    }

    /** Vanilla 1.12 seeds and edible seeds were not ItemBlocks, although their modern equivalents are BlockItems. */
    private static Item vanillaSeed(net.minecraft.world.item.Item modern) {
        if (!isVanillaSeed(modern)) return null;
        ensureLoaded();
        var farmland = legacyconnector.v1_12_2.net.minecraft.init.Blocks.FARMLAND;
        if (modern == net.minecraft.world.item.Items.CARROT)
            return new legacyconnector.v1_12_2.net.minecraft.item.ItemSeedFood(3, 0.6F, legacyconnector.v1_12_2.net.minecraft.init.Blocks.CARROTS, farmland);
        if (modern == net.minecraft.world.item.Items.POTATO)
            return new legacyconnector.v1_12_2.net.minecraft.item.ItemSeedFood(1, 0.3F, legacyconnector.v1_12_2.net.minecraft.init.Blocks.POTATOES, farmland);
        Block crop = modern == net.minecraft.world.item.Items.WHEAT_SEEDS ? legacyconnector.v1_12_2.net.minecraft.init.Blocks.WHEAT
                : modern == net.minecraft.world.item.Items.PUMPKIN_SEEDS ? legacyconnector.v1_12_2.net.minecraft.init.Blocks.PUMPKIN_STEM
                : modern == net.minecraft.world.item.Items.MELON_SEEDS ? legacyconnector.v1_12_2.net.minecraft.init.Blocks.MELON_STEM
                : modern == net.minecraft.world.item.Items.BEETROOT_SEEDS ? legacyconnector.v1_12_2.net.minecraft.init.Blocks.BEETROOTS
                : legacyconnector.v1_12_2.net.minecraft.init.Blocks.NETHER_WART;
        Block soil = modern == net.minecraft.world.item.Items.NETHER_WART ? legacyconnector.v1_12_2.net.minecraft.init.Blocks.SOUL_SAND : farmland;
        return new legacyconnector.v1_12_2.net.minecraft.item.ItemSeeds(crop, soil);
    }

    /** Block items become {@code ItemBlock}s over the legacy block (mods cast them: Thermal Expansion's tapper). */
    private static Item wrap(net.minecraft.world.item.Item modern) {
        // Legacy mods cast the vanilla book before calling its enchantment helpers.
        if (modern != null && modern == net.minecraft.world.item.Items.ENCHANTED_BOOK)
            return new legacyconnector.v1_12_2.net.minecraft.item.ItemEnchantedBook();
        Item seed = vanillaSeed(modern);
        if (seed != null) return seed;
        if (modern instanceof net.minecraft.world.item.BlockItem blockItem) {
            ensureLoaded(); // the Blocks constants first, so the item shares their legacy block
            Block block = blockForModern(blockItem.getBlock());
            if (block != null) return new VanillaItemBlock(block);
        }
        if (modern instanceof net.minecraft.world.item.TieredItem tiered) {
            // mods test vanilla tools with instanceof ItemTool/ItemSword and read their material (EpicFight's weapon capabilities)
            var m = toolMaterial(tiered.getTier());
            if (modern instanceof net.minecraft.world.item.SwordItem) return new VanillaSword(m);
            if (modern instanceof net.minecraft.world.item.AxeItem) return new VanillaAxe(m);
            if (modern instanceof net.minecraft.world.item.PickaxeItem) return new VanillaPickaxe(m);
            if (modern instanceof net.minecraft.world.item.ShovelItem) return new VanillaSpade(m);
            if (modern instanceof net.minecraft.world.item.HoeItem) return new VanillaHoe(m);
        }
        if (modern instanceof net.minecraft.world.item.ArmorItem armor && armor.getType() != net.minecraft.world.item.ArmorItem.Type.BODY) {
            // vanilla armor as ItemArmor with its 1.12 material (EpicFight reads the damage reduction of each piece)
            var mat = armor.getMaterial();
            legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial m =
                    mat.is(net.minecraft.world.item.ArmorMaterials.LEATHER) ? legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial.LEATHER
                    : mat.is(net.minecraft.world.item.ArmorMaterials.CHAIN) ? legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial.CHAIN
                    : mat.is(net.minecraft.world.item.ArmorMaterials.IRON) ? legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial.IRON
                    : mat.is(net.minecraft.world.item.ArmorMaterials.GOLD) ? legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial.GOLD
                    : legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial.DIAMOND; // diamond, netherite, turtle
            var slot = switch (armor.getType()) {
                case HELMET -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.HEAD;
                case CHESTPLATE -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.CHEST;
                case LEGGINGS -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.LEGS;
                default -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.FEET;
            };
            return new VanillaArmor(m, slot);
        }
        // bows cast their ammunition to ItemArrow, falling back to Items.ARROW (Cavern's bow: "ammo instanceof ItemArrow ? ammo : Items.ARROW");
        // the plain and tipped arrows are ItemArrow itself (Forge's isInfinite tests the exact class), the spectral one its subclass
        if (modern instanceof net.minecraft.world.item.SpectralArrowItem) return new VanillaSpectralArrow();
        if (modern instanceof net.minecraft.world.item.ArrowItem) return new legacyconnector.v1_12_2.net.minecraft.item.ItemArrow();
        // a spawn egg is an ItemMonsterPlacer to legacy code (Sync's treadmill tests the held item's class and reads the entity it names)
        if (modern instanceof net.minecraft.world.item.SpawnEggItem egg) return new VanillaSpawnEgg(egg);
        var food = modern == null ? null : modern.components().get(net.minecraft.core.component.DataComponents.FOOD);
        if (food != null) {
            // mods cast vanilla food to ItemFood (Project Vibrant Journeys); 1.12 kept the modifier, 1.21 the absolute saturation
            int nutrition = food.nutrition();
            return new VanillaFood(nutrition, nutrition == 0 ? 0F : food.saturation() / (nutrition * 2F));
        }
        return new VanillaItem();
    }

    /** The legacy wrapper of a modern vanilla block (made on first use, named after the modern block). */
    public static synchronized Block blockForModern(net.minecraft.world.level.block.Block modern) {
        Block existing = BLOCK_REVERSE.get(modern);
        if (existing != null) return existing;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(modern);
        if (!"minecraft".equals(id.getNamespace())) return null;
        Block b = new VanillaBlock(modern == net.minecraft.world.level.block.Blocks.AIR ? Material.AIR : Material.ROCK);
        b.setRegistryName("minecraft", id.getPath());
        VanillaBlocks1122.bind(b, modern);
        BLOCK_REVERSE.put(modern, b);
        Registries1122.BLOCKS.registerVanilla(b);
        return b;
    }

    private static final Map<net.minecraft.world.level.block.Block, Block> STAND_IN_BLOCKS = new IdentityHashMap<>();

    /**
     * An unregistered legacy block standing for a modern block 1.12.2 never had (a barrel, a modern mod's block), mapping back to it: legacy code
     * reads a solid block there instead of air. A named registry lookup may expose the same wrapper.
     */
    public static synchronized Block standInBlock(net.minecraft.world.level.block.Block modern) {
        Block existing = STAND_IN_BLOCKS.get(modern);
        if (existing != null) return existing;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(modern);
        Block b = new VanillaBlock(Material.ROCK);
        b.setRegistryName(id.getNamespace(), id.getPath());
        VanillaBlocks1122.bind(b, modern);
        STAND_IN_BLOCKS.put(modern, b);
        return b;
    }

    /** A vanilla sound: the field name (BLOCK_STONE_BREAK) is the sound id with dots (block.stone.break), or underscores inside a word. */
    public static legacyconnector.v1_12_2.net.minecraft.util.SoundEvent sound(String field) {
        String[] words = field.toLowerCase(java.util.Locale.ROOT).split("_");
        String id = joinSound(words, 1, words[0]);
        if (id == null) id = renamedSound(words);
        String oldId = VanillaSoundIds1122.IDS.get(field);
        var name = new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation("minecraft", oldId == null ? field.toLowerCase(java.util.Locale.ROOT).replace('_', '.') : oldId);
        var sound = new legacyconnector.v1_12_2.net.minecraft.util.SoundEvent(name);
        sound.setRegistryName(name);
        if (id != null) sound.mcc$modern = org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.SOUND_EVENT, ResourceLocation.withDefaultNamespace(id));
        return sound;
    }

    /** 1.12 sound names (prefix) that 1.13 and later renamed, with their modern prefix; the first rule that gives an existing sound wins. */
    private static final String[][] SOUND_RENAMES = {
        {"block.cloth.", "block.wool."}, {"block.slime.", "block.slime_block."}, {"block.enderchest.", "block.ender_chest."},
        {"block.metal.pressplate.", "block.metal_pressure_plate."}, {"block.stone.pressplate.", "block.stone_pressure_plate."},
        {"block.wood.pressplate.", "block.wooden_pressure_plate."}, {"block.wood.button.", "block.wooden_button."},
        {"block.note.", "block.note_block."}, {"block.waterlily.", "block.lily_pad."},
        {"entity.armorstand.", "entity.armor_stand."}, {"entity.bobber.", "entity.fishing_bobber."},
        {"entity.enderdragon.fireball.epld", "entity.dragon_fireball.explode"}, {"entity.enderdragon.", "entity.ender_dragon."},
        {"entity.endermen.", "entity.enderman."}, {"entity.endereye.", "entity.ender_eye."}, {"entity.enderpearl.", "entity.ender_pearl."},
        {"entity.firework.", "entity.firework_rocket."}, {"entity.irongolem.", "entity.iron_golem."}, {"entity.itemframe.", "entity.item_frame."},
        {"entity.leashknot.", "entity.leash_knot."}, {"entity.lingeringpotion.", "entity.lingering_potion."},
        {"entity.magmacube.", "entity.magma_cube."}, {"entity.small_magmacube.", "entity.magma_cube."}, {"entity.small_slime.", "entity.slime."},
        {"entity.snowman.", "entity.snow_golem."}, {"entity.zombie.attack.door_wood", "entity.zombie.attack_wooden_door"},
        {"entity.zombie.break.door_wood", "entity.zombie.break_wooden_door"}, {"entity.zombie_pig.", "entity.zombified_piglin."},
        {"entity.lightning.", "entity.lightning_bolt."}, {"entity.polar_bear.baby.ambient", "entity.polar_bear.ambient_baby"},
        {"entity.villager.trading", "entity.villager.trade"}, {"entity.evocation_illager.", "entity.evoker."},
        {"entity.illusion_illager.", "entity.illusioner."}, {"entity.vindication_illager.", "entity.vindicator."},
        {"entity.elderguardian.ambientland", "entity.elder_guardian.ambient_land"}, {"entity.elderguardian.", "entity.elder_guardian."},
        {"evocation.fangs.attack", "entity.evoker_fangs.attack"}, {"evocation.illager.cast.spell", "entity.evoker.cast_spell"},
        {"evocation.illager.death", "entity.evoker.death"}, {"evocation.illager.prepare.attack", "entity.evoker.prepare_attack"},
        {"evocation.illager.prepare.summon", "entity.evoker.prepare_summon"}, {"evocation.illager.prepare.wololo", "entity.evoker.prepare_wololo"},
        {"vindication.illager.", "entity.vindicator."}, {"entity.illager.cast", "entity.evoker.cast"}, {"entity.illager.mirror", "entity.illusioner.mirror"},
        {"entity.illager.prepare", "entity.illusioner.prepare"}, {"item.armor.eqiip.elytra", "item.armor.equip_elytra"},
        {"music.nether", "music.nether.nether_wastes"}, {"record.", "music_disc."},
        {"e.parrot.im.enderdragon", "entity.parrot.imitate.ender_dragon"}, {"e.parrot.im.evocation.illager", "entity.parrot.imitate.evoker"},
        {"e.parrot.im.illusion.illager", "entity.parrot.imitate.illusioner"}, {"e.parrot.im.vindication.illager", "entity.parrot.imitate.vindicator"},
        {"e.parrot.im.magmacube", "entity.parrot.imitate.magma_cube"}, {"e.parrot.im.zombie.pigman", "entity.parrot.imitate.zombified_piglin"},
        {"e.parrot.im.", "entity.parrot.imitate."},
    };

    /** The modern sound a renamed 1.12 sound is (block.cloth.* became block.wool.*, block.slime.* block.slime_block.*), or null. */
    private static String renamedSound(String[] words) {
        java.util.List<String> candidates = new java.util.ArrayList<>(java.util.List.of(words[0]));
        for (int i = 1; i < words.length; i++) {
            java.util.List<String> next = new java.util.ArrayList<>();
            for (String c : candidates) {
                next.add(c + "." + words[i]);
                next.add(c + "_" + words[i]);
            }
            candidates = next;
        }
        for (String c : candidates) {
            for (String[] rule : SOUND_RENAMES) {
                if (!c.startsWith(rule[0])) continue;
                String id = rule[1] + c.substring(rule[0].length());
                if (BuiltInRegistries.SOUND_EVENT.containsKey(ResourceLocation.withDefaultNamespace(id))) return id;
            }
        }
        return null;
    }

    /** Tries "." and "_" between the remaining words until the result is a sound that exists. */
    private static String joinSound(String[] words, int index, String soFar) {
        if (index == words.length) {
            return BuiltInRegistries.SOUND_EVENT.containsKey(ResourceLocation.withDefaultNamespace(soFar)) ? soFar : null;
        }
        String r = joinSound(words, index + 1, soFar + "." + words[index]);
        return r != null ? r : joinSound(words, index + 1, soFar + "_" + words[index]);
    }

    public static legacyconnector.v1_12_2.net.minecraft.potion.Potion effect(String field) {
        var p = new VanillaPotion();
        p.setRegistryName("minecraft", field.toLowerCase(java.util.Locale.ROOT));
        Registries1122.POTIONS.registerVanilla(p);
        return p;
    }

    public static legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment enchantment(String field) {
        var e = new VanillaEnchantment();
        e.setRegistryName("minecraft", field.toLowerCase(java.util.Locale.ROOT));
        Registries1122.ENCHANTMENTS.registerVanilla(e);
        return e;
    }

    /** A vanilla potion effect as a legacy object. */
    public static final class VanillaPotion extends legacyconnector.v1_12_2.net.minecraft.potion.Potion {
        VanillaPotion() {
            super(false, 0);
        }

        @Override
        public int getLiquidColor() {
            var modern = mcc$modern();
            return modern == null ? 0 : modern.value().getColor();
        }

        @Override
        public boolean isBadEffect() {
            var modern = mcc$modern();
            return modern != null && modern.value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL;
        }

        @Override
        public boolean isBeneficial() {
            var modern = mcc$modern();
            return modern != null && modern.value().isBeneficial();
        }

        @Override
        public boolean isInstant() {
            var modern = mcc$modern();
            return modern != null && modern.value().isInstantenous();
        }
    }

    /** A vanilla enchantment as a legacy object. */
    public static final class VanillaEnchantment extends legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment {
        VanillaEnchantment() {
            super(Rarity.COMMON, legacyconnector.v1_12_2.net.minecraft.enchantment.EnumEnchantmentType.ALL,
                    new legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot[0]);
        }
    }

    /**
     * Vanilla constants typed with a class only the synthesizer provides (Blocks.GRASS is a BlockGrass): an instance of that class,
     * made like the plain wrappers. Called by the synthesized static-field accessor on first read.
     */
    public static Object resolveStatic(String key, Class<?> accessor) {
        // the accessor classes of the other legacy versions share these keys
        if (!accessor.getName().startsWith("legacyconnector_synth.v1_12_2.")) return null;
        boolean blocks = key.startsWith("net.minecraft.init.Blocks.");
        boolean items = key.startsWith("net.minecraft.init.Items.");
        String field = key.substring(key.lastIndexOf('.') + 1);
        java.lang.reflect.Method getter = null;
        for (var m : accessor.getDeclaredMethods()) if (m.getName().equals("sget$" + field)) getter = m;
        if (getter == null) return null;
        Class<?> type = getter.getReturnType();
        if (field.equals("REGISTRY") && key.equals("net.minecraft.potion.PotionType.REGISTRY")) return Registries1122.view(Registries1122.POTION_TYPES, "empty");
        if (type == legacyconnector.v1_12_2.net.minecraft.potion.PotionType.class && key.startsWith("net.minecraft.init.PotionTypes.")) {
            return legacyconnector.v1_12_2.net.minecraft.potion.PotionType.mcc$vanilla(field.toLowerCase(java.util.Locale.ROOT));
        }
        if (type.getSuperclass() == Enum.class && type.getName().startsWith("legacyconnector_synth.v1_12_2.")) return enumConstant(type, field);
        if (accessor.getName().equals(type.getName() + "$$Missing") && !blocks && !items && type.getName().startsWith("legacyconnector_synth.v1_12_2.")
                && !java.lang.reflect.Modifier.isAbstract(type.getModifiers())) {
            // a constant of its own class (BiomeDictionary.Type.FOREST, ...): an instance per name keeps identity and equality working
            return enumConstant(type, field);
        }
        if (!blocks && !items && key.startsWith("net.minecraft.init.") && type.getName().startsWith("legacyconnector_synth.v1_12_2.")
                && !java.lang.reflect.Modifier.isAbstract(type.getModifiers())) {
            // Biomes.PLAINS, PotionTypes.WATER, ...: a distinct inert object per name
            return enumConstant(type, field);
        }
        if (!blocks && !items) {
            // a state property of a vanilla block class (BlockFarmland.MOISTURE): mods read these from the states of their own blocks
            String name = field.toLowerCase(java.util.Locale.ROOT);
            if (key.startsWith("net.minecraft.block.")) {
                if (type == legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyInteger.class) {
                    return legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyInteger.create(name, 0, 15);
                }
                if (type == legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyBool.class) {
                    return legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyBool.create(name);
                }
                if (type == legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyDirection.class) {
                    return legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyDirection.create(name);
                }
            }
            return null;
        }
        Object o = instantiate(type);
        String legacy = legacyPath(field); // POTIONITEM is minecraft:potion
        if (o instanceof Block b) {
            b.setRegistryName("minecraft", legacy);
            ResourceLocation id = find(BuiltInRegistries.BLOCK, BLOCK_NAMES.getOrDefault(field, legacy));
            if (id != null) {
                var modern = org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.BLOCK, id);
                b.mcc$modern = modern;
                synchronized (Vanilla1122.class) {
                    BLOCK_REVERSE.putIfAbsent(modern, b);
                }
            }
            Registries1122.BLOCKS.registerVanilla(b);
        } else if (o instanceof Item i) {
            i.setRegistryName("minecraft", legacy);
            ResourceLocation id = find(BuiltInRegistries.ITEM, ITEM_NAMES.getOrDefault(field, legacy));
            if (id != null) {
                var modern = org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.ITEM, id);
                i.mcc$modern = modern;
                i.mcc$vanillaModern = modern;
                synchronized (Vanilla1122.class) {
                    ITEM_REVERSE.putIfAbsent(modern, i);
                }
            }
            Registries1122.ITEMS.registerVanilla(i);
        }
        return o;
    }

    private static final Map<Class<?>, Map<String, Object>> ENUM_CONSTANTS = new HashMap<>();
    private static Map<String, java.util.List<String>> enumFieldNames;

    /** All constants of a synthesized enum: the static fields of its own type that the legacy field list names. */
    @SuppressWarnings("unchecked")
    public static synchronized <T> T[] enumValues(Class<T> type) {
        if (enumFieldNames == null) {
            enumFieldNames = new HashMap<>();
            for (ClassLoader loader : new ClassLoader[] {Vanilla1122.class.getClassLoader(), Thread.currentThread().getContextClassLoader()}) {
                if (loader == null) continue;
                try (var in = loader.getResourceAsStream("legacyconnector/legacy/1.12.2/fields.txt")) {
                    if (in == null) continue;
                    var reader = new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String[] p = line.split(" ");
                        if (p.length >= 4 && p[3].equals("L" + p[1] + ";")) {
                            var names = enumFieldNames.computeIfAbsent(p[1], k -> new java.util.ArrayList<>());
                            if (!names.contains(p[2])) names.add(p[2]);
                        }
                    }
                    break;
                } catch (java.io.IOException e) {
                    // no constants known
                }
            }
        }
        String internal = type.getName().replace("legacyconnector_synth.v1_12_2.", "").replace('.', '/');
        var names = SynthMethods1122.enumOrder(internal.replace('/', '.'));
        if (names == null) names = enumFieldNames.get(internal);
        if (names == null) return (T[]) java.lang.reflect.Array.newInstance(type, 0);
        T[] out = (T[]) java.lang.reflect.Array.newInstance(type, names.size());
        for (int i = 0; i < out.length; i++) out[i] = (T) enumConstant(type, names.get(i));
        return out;
    }


    /** A constant of a synthesized enum (BlockPlanks.EnumType.ACACIA): created without a constructor, named and numbered in first-use order. */
    private static final String[] POTION_TYPE_NAMES = {"EMPTY", "WATER", "MUNDANE", "THICK", "AWKWARD", "NIGHT_VISION", "LONG_NIGHT_VISION", "INVISIBILITY",
            "LONG_INVISIBILITY", "LEAPING", "LONG_LEAPING", "STRONG_LEAPING", "FIRE_RESISTANCE", "LONG_FIRE_RESISTANCE", "SWIFTNESS", "LONG_SWIFTNESS",
            "STRONG_SWIFTNESS", "SLOWNESS", "LONG_SLOWNESS", "WATER_BREATHING", "LONG_WATER_BREATHING", "HEALING", "STRONG_HEALING", "HARMING",
            "STRONG_HARMING", "POISON", "LONG_POISON", "STRONG_POISON", "REGENERATION", "LONG_REGENERATION", "STRONG_REGENERATION", "STRENGTH",
            "LONG_STRENGTH", "STRONG_STRENGTH", "WEAKNESS", "LONG_WEAKNESS", "LUCK"};

    /**
     * The vanilla potion types as entries of PotionType.REGISTRY (mods look them up by name, e.g. EnderIO's recipes). They are the same objects
     * {@code PotionTypes.NIGHT_VISION} reads give.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerPotionTypes(Class<?> type) {
        if (type == null) return;
        for (String name : POTION_TYPE_NAMES) {
            Object o = type == legacyconnector.v1_12_2.net.minecraft.potion.PotionType.class
                    ? legacyconnector.v1_12_2.net.minecraft.potion.PotionType.mcc$vanilla(name.toLowerCase(java.util.Locale.ROOT)) : enumConstant(type, name);
            if (o instanceof legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry.Impl impl) {
                if (impl.getRegistryName() == null) impl.setRegistryName("minecraft", name.toLowerCase(java.util.Locale.ROOT));
                ((Registries1122.Reg) Registries1122.POTION_TYPES).registerVanilla(impl);
            }
        }
    }

    /** 1.12 vanilla items whose metadata selects a different modern item (wool:14 is red_wool, dye:4 lapis_lazuli). */
    private static final String[] VARIANT_ITEMS = {"wool", "stained_glass", "stained_glass_pane", "stained_hardened_clay", "carpet", "concrete",
            "concrete_powder", "dye", "stone", "dirt", "planks", "sapling", "sand", "log", "log2", "leaves", "leaves2", "sponge", "sandstone",
            "red_sandstone", "red_flower", "double_plant", "tallgrass", "stone_slab", "stone_slab2", "wooden_slab", "stonebrick", "quartz_block",
            "prismarine", "coal", "golden_apple", "fish", "cooked_fish", "skull", "banner", "bed", "monster_egg", "cobblestone_wall", "anvil",
            "red_mushroom_block", "brown_mushroom_block", "shulker_box", "glazed_terracotta"};
    private static Map<net.minecraft.world.item.Item, Object[]> variantReverse;

    /** The modern item of a vanilla legacy item and metadata (the 1.13 flattening, through the game's own data fixers). */
    public static net.minecraft.world.item.Item modernVariant(Item item, int meta) {
        net.minecraft.world.item.Item base = item.mcc$vanillaModern;
        if (meta <= 0 || meta == 32767 || base.components().has(net.minecraft.core.component.DataComponents.MAX_DAMAGE)) return base;
        var name = item.getRegistryName();
        if (name == null || !"minecraft".equals(name.getNamespace())) return base;
        var flat = org.kylepitcock.legacyconnector.core.flatten.VanillaFlattening.item(name.getPath(), meta);
        return flat == net.minecraft.world.item.Items.AIR ? base : flat;
    }

    /** {legacy item, meta} of a modern item that is a metadata variant of a 1.12 vanilla item, or null. */
    public static synchronized Object[] legacyVariant(net.minecraft.world.item.Item modern) {
        if (variantReverse == null) {
            variantReverse = org.kylepitcock.legacyconnector.core.flatten.VanillaFlattening.reverseItems(java.util.List.of(VARIANT_ITEMS));
        }
        Object[] v = variantReverse.get(modern);
        if (v == null) return null;
        ensureLoaded();
        Item legacy = Registries1122.ITEMS.getValue(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation("minecraft", (String) v[0]));
        return legacy == null ? null : new Object[] {legacy, v[1]};
    }

    /** Static methods of synthesized vanilla classes answered from the legacy registries. */
    public static void registerStaticMethods() {
        // PotionType.getPotionTypeForName("minecraft:night_vision" or "night_vision"): EnderIO's recipe files
        org.kylepitcock.legacyconnector.core.synth.Synth.addStaticMethod("net.minecraft.potion.PotionType.getPotionTypeForName", args -> {
            if (!(args[0] instanceof String name)) return null;
            ensureLoaded();
            return Registries1122.POTION_TYPES.getValue(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(name));
        });
    }

    static synchronized Object enumConstant(Class<?> type, String name) {
        Map<String, Object> constants = ENUM_CONSTANTS.computeIfAbsent(type, k -> new java.util.LinkedHashMap<>());
        Object existing = constants.get(name);
        if (existing != null) return existing;
        try {
            // the class's own constant when the synthesizer generated one (BlockPlanks.EnumType.OAK read directly), so identity holds
            Field own = type.getDeclaredField(name);
            if (java.lang.reflect.Modifier.isStatic(own.getModifiers()) && own.getType() == type) {
                own.setAccessible(true);
                Object v = own.get(null);
                if (v != null) {
                    constants.put(name, v);
                    return v;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // not declared: made below
        }
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) f.get(null);
            Object constant = unsafe.allocateInstance(type);
            if (Enum.class.isAssignableFrom(type)) {
                unsafe.putObject(constant, unsafe.objectFieldOffset(Enum.class.getDeclaredField("name")), name);
                unsafe.putInt(constant, unsafe.objectFieldOffset(Enum.class.getDeclaredField("ordinal")), constants.size());
            }
            constants.put(name, constant);
            return constant;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static final Map<Class<?>, Class<?>> CONCRETE = new HashMap<>();

    /** A concrete subclass of an abstract synthesized class (Blocks.LEAVES is a BlockLeaves, which is abstract), defined next to it. */
    private static synchronized Class<?> concreteSubclass(Class<?> parent) {
        Class<?> existing = CONCRETE.get(parent);
        if (existing != null) return existing;
        try {
            java.lang.reflect.Constructor<?>[] ctors = parent.getDeclaredConstructors();
            java.lang.reflect.Constructor<?> smallest = null;
            for (var c : ctors) {
                if (!java.lang.reflect.Modifier.isPrivate(c.getModifiers()) && (smallest == null || c.getParameterCount() < smallest.getParameterCount())) smallest = c;
            }
            if (smallest == null) return null;
            String name = parent.getName().replace('.', '/') + "$Concrete";
            String superName = parent.getName().replace('.', '/');
            org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_FRAMES | org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
            cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_SUPER, name, null, superName, null);
            var mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
            mv.visitCode();
            mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);
            for (Class<?> p : smallest.getParameterTypes()) {
                if (p == boolean.class || p == int.class || p == short.class || p == byte.class || p == char.class) mv.visitInsn(org.objectweb.asm.Opcodes.ICONST_0);
                else if (p == long.class) mv.visitInsn(org.objectweb.asm.Opcodes.LCONST_0);
                else if (p == float.class) mv.visitInsn(org.objectweb.asm.Opcodes.FCONST_0);
                else if (p == double.class) mv.visitInsn(org.objectweb.asm.Opcodes.DCONST_0);
                else mv.visitInsn(org.objectweb.asm.Opcodes.ACONST_NULL);
            }
            mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, superName, "<init>", org.objectweb.asm.Type.getConstructorDescriptor(smallest), false);
            mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
            // abstract methods of the class chain answer defaults: real shim classes call theirs from the constructor (BlockSlab.isDouble)
            for (java.lang.reflect.Method m : abstractClassMethods(parent)) {
                var am = cw.visitMethod(m.getModifiers() & (org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_PROTECTED),
                        m.getName(), org.objectweb.asm.Type.getMethodDescriptor(m), null, null);
                am.visitCode();
                org.objectweb.asm.Type r = org.objectweb.asm.Type.getReturnType(m);
                switch (r.getSort()) {
                    case org.objectweb.asm.Type.VOID -> am.visitInsn(org.objectweb.asm.Opcodes.RETURN);
                    case org.objectweb.asm.Type.LONG -> { am.visitInsn(org.objectweb.asm.Opcodes.LCONST_0); am.visitInsn(org.objectweb.asm.Opcodes.LRETURN); }
                    case org.objectweb.asm.Type.FLOAT -> { am.visitInsn(org.objectweb.asm.Opcodes.FCONST_0); am.visitInsn(org.objectweb.asm.Opcodes.FRETURN); }
                    case org.objectweb.asm.Type.DOUBLE -> { am.visitInsn(org.objectweb.asm.Opcodes.DCONST_0); am.visitInsn(org.objectweb.asm.Opcodes.DRETURN); }
                    case org.objectweb.asm.Type.OBJECT, org.objectweb.asm.Type.ARRAY -> { am.visitInsn(org.objectweb.asm.Opcodes.ACONST_NULL); am.visitInsn(org.objectweb.asm.Opcodes.ARETURN); }
                    default -> { am.visitInsn(org.objectweb.asm.Opcodes.ICONST_0); am.visitInsn(org.objectweb.asm.Opcodes.IRETURN); }
                }
                am.visitMaxs(0, 0);
                am.visitEnd();
            }
            cw.visitEnd();
            Class<?> defined = java.lang.invoke.MethodHandles.privateLookupIn(parent, java.lang.invoke.MethodHandles.lookup()).defineClass(cw.toByteArray());
            CONCRETE.put(parent, defined);
            return defined;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The public or protected abstract methods declared by {@code type} and its superclasses that no class below implements. */
    private static java.util.List<java.lang.reflect.Method> abstractClassMethods(Class<?> type) {
        java.util.Set<String> implemented = new java.util.HashSet<>();
        java.util.List<java.lang.reflect.Method> out = new java.util.ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (var m : c.getDeclaredMethods()) {
                int mod = m.getModifiers();
                if (java.lang.reflect.Modifier.isStatic(mod) || m.isSynthetic()) continue;
                String key = m.getName() + org.objectweb.asm.Type.getMethodDescriptor(m);
                if (!java.lang.reflect.Modifier.isAbstract(mod)) implemented.add(key);
                else if ((java.lang.reflect.Modifier.isPublic(mod) || java.lang.reflect.Modifier.isProtected(mod)) && implemented.add(key)) out.add(m);
            }
        }
        return out;
    }

    /** A new instance of a synthesized class: its smallest constructor with default arguments, or an uninitialized object. */
    private static Object instantiate(Class<?> type) {
        if (java.lang.reflect.Modifier.isAbstract(type.getModifiers())) {
            Class<?> concrete = concreteSubclass(type);
            if (concrete == null) return null;
            type = concrete;
        }
        var ctors = type.getDeclaredConstructors();
        java.util.Arrays.sort(ctors, java.util.Comparator.comparingInt(java.lang.reflect.Constructor::getParameterCount));
        for (var c : ctors) {
            try {
                Class<?>[] p = c.getParameterTypes();
                Object[] args = new Object[p.length];
                for (int k = 0; k < p.length; k++) {
                    if (p[k] == boolean.class) args[k] = false;
                    else if (p[k] == float.class) args[k] = 0F;
                    else if (p[k] == double.class) args[k] = 0D;
                    else if (p[k] == long.class) args[k] = 0L;
                    else if (p[k].isPrimitive()) args[k] = (byte) 0;
                    else args[k] = null;
                }
                if (p.length > 0) {
                    for (int k = 0; k < p.length; k++) {
                        if (p[k] == int.class) args[k] = 0;
                        if (p[k] == short.class) args[k] = (short) 0;
                        if (p[k] == byte.class) args[k] = (byte) 0;
                        if (p[k] == char.class) args[k] = (char) 0;
                    }
                }
                c.setAccessible(true);
                return c.newInstance(args);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                // try the next constructor
            }
        }
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            Object o = ((sun.misc.Unsafe) f.get(null)).allocateInstance(type);
            if (o instanceof legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry.Impl<?> impl) impl.mcc$initDelegate();
            return o;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** A vanilla biome as a legacy object (named by its field; properties are not tracked). */
    public static legacyconnector.v1_12_2.net.minecraft.world.biome.Biome biome(String field) {
        var b = new legacyconnector.v1_12_2.net.minecraft.world.biome.Biome(new legacyconnector.v1_12_2.net.minecraft.world.biome.Biome.BiomeProperties(field.toLowerCase(java.util.Locale.ROOT)));
        b.setRegistryName("minecraft", field.toLowerCase(java.util.Locale.ROOT));
        Registries1122.BIOMES.registerVanilla(b);
        return b;
    }

    private static boolean loaded;

    /** Creates the generated Blocks/Items wrappers once (they register themselves by name). */
    public static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            Class.forName("legacyconnector.v1_12_2.net.minecraft.init.Blocks", true, Vanilla1122.class.getClassLoader());
            Class.forName("legacyconnector.v1_12_2.net.minecraft.init.Items", true, Vanilla1122.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            // the lookups simply find nothing
        }
    }

    /** A vanilla block by its 1.12 registry path (stone, grass, log...). */
    public static Block blockByName(String legacyPath) {
        String field = fieldOf(legacyPath);
        ResourceLocation modern = findByName(BuiltInRegistries.BLOCK, field, BLOCK_NAMES.getOrDefault(field, legacyPath));
        if (modern == null || org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.BLOCK, modern) == net.minecraft.world.level.block.Blocks.AIR && !legacyPath.equals("air")) return null;
        return block(field);
    }

    public static Item itemByName(String legacyPath) {
        String field = fieldOf(legacyPath);
        // a block's item has the block's legacy name (minecraft:double_plant)
        ResourceLocation modern = findByName(BuiltInRegistries.ITEM, field, ITEM_NAMES.getOrDefault(field, BLOCK_NAMES.getOrDefault(field, legacyPath)));
        if (modern == null || org.kylepitcock.legacyconnector.core.host.HostRegistries.get(BuiltInRegistries.ITEM, modern) == net.minecraft.world.item.Items.AIR && !legacyPath.equals("air")) return null;
        return item(field);
    }

    /**
     * {@link #find} for a name looked up in a registry. Only a 1.12 vanilla name (a field of Blocks or Items) may take the modern
     * "oak_"/"white_" prefix: any other name must exist as it is. Otherwise {@code minecraft:button}, which 1.12 never had, answered as
     * oak_button, and OpenComputers' recipes took that stray item instead of the stone button that 1.12 found by its "tile.button" name.
     */
    private static ResourceLocation findByName(net.minecraft.core.Registry<?> registry, String field, String path) {
        if (legacyFields().contains(field)) return find(registry, path);
        ResourceLocation id = ResourceLocation.tryBuild("minecraft", path);
        return id != null && registry.containsKey(id) ? id : null;
    }

    private static volatile java.util.Set<String> legacyFields;

    /** The names of the static fields of the 1.12 Blocks and Items classes (read without initializing them). */
    private static java.util.Set<String> legacyFields() {
        var s = legacyFields;
        if (s != null) return s;
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String c : new String[] {"legacyconnector.v1_12_2.net.minecraft.init.Blocks", "legacyconnector.v1_12_2.net.minecraft.init.Items"}) {
            try {
                for (Field f : Class.forName(c, false, Vanilla1122.class.getClassLoader()).getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) out.add(f.getName());
                }
            } catch (ClassNotFoundException | LinkageError e) {
                // no fields known: names are only found as they are
            }
        }
        return legacyFields = java.util.Set.copyOf(out);
    }

    public static legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState airState() {
        return legacyconnector.v1_12_2.net.minecraft.init.Blocks.AIR.getDefaultState();
    }

    public static synchronized Block legacyBlockOf(net.minecraft.world.level.block.Block modern) {
        return BLOCK_REVERSE.get(modern);
    }

    /** The legacy wrapper of a modern vanilla item, or null. */
    public static synchronized Item legacyOf(net.minecraft.world.item.Item modern) {
        return ITEM_REVERSE.get(modern);
    }

    /** A vanilla block as a legacy object. */
    public static final class VanillaBlock extends Block {
        /**
         * The block's 1.12 metadata (facing, open, colour, age...), kept as is: this stand-in has none of the vanilla class's properties, so
         * without it getStateFromMeta answered the default state and a generator's open trapdoor, wall torch or east-facing ladder came out
         * as the block's default. The modern state is the 1.13 flattening of the block and this metadata.
         */
        public static final legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyInteger META =
                legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyInteger.create("meta", 0, 15);

        VanillaBlock(Material material) {
            super(material);
        }

        @Override
        protected legacyconnector.v1_12_2.net.minecraft.block.state.BlockStateContainer createBlockState() {
            return new legacyconnector.v1_12_2.net.minecraft.block.state.BlockStateContainer(this, META);
        }

        @Override
        public legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState getStateFromMeta(int meta) {
            return getDefaultState().withProperty(META, meta & 15);
        }

        @Override
        public int getMetaFromState(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            return state.getPropertyKeys().contains(META) ? state.getValue(META) : 0;
        }

        // Preserve the published wrapper and metadata state while answering the old vanilla ore API.
        private boolean legacyOre() {
            var id = getRegistryName();
            if (id == null || !"minecraft".equals(id.getNamespace())) return false;
            return switch (id.getPath()) {
                case "coal_ore", "iron_ore", "gold_ore", "diamond_ore", "lapis_ore", "emerald_ore", "quartz_ore", "nether_quartz_ore" -> true;
                default -> false;
            };
        }

        private boolean redstoneOre() {
            var id = getRegistryName();
            return id != null && "minecraft".equals(id.getNamespace())
                    && ("redstone_ore".equals(id.getPath()) || "lit_redstone_ore".equals(id.getPath()));
        }

        @Override public Item getItemDropped(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state, java.util.Random random, int fortune) {
            if (redstoneOre()) return legacyconnector.v1_12_2.net.minecraft.init.Items.REDSTONE;
            return legacyOre() ? legacyconnector.v1_12_2.net.minecraft.block.BlockOre.mcc$oreItem(this) : super.getItemDropped(state, random, fortune);
        }
        @Override public int quantityDropped(java.util.Random random) {
            if (redstoneOre()) return 4 + random.nextInt(2);
            return legacyOre() ? legacyconnector.v1_12_2.net.minecraft.block.BlockOre.mcc$oreQuantity(this, random) : super.quantityDropped(random);
        }
        @Override public int quantityDroppedWithBonus(int fortune, java.util.Random random) {
            if (redstoneOre()) return quantityDropped(random) + random.nextInt(fortune + 1);
            if (legacyOre()) return legacyconnector.v1_12_2.net.minecraft.block.BlockOre.mcc$vanillaGemOre(this)
                    ? legacyconnector.v1_12_2.net.minecraft.block.BlockOre.mcc$gemOreQuantityWithBonus(this, fortune, random) : quantityDropped(random);
            return super.quantityDroppedWithBonus(fortune, random);
        }
        @Override public int damageDropped(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            return legacyOre() && mcc$named(this, "lapis_ore") ? 4 : super.damageDropped(state);
        }
        @Override public int getExpDrop(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state, legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess world, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos, int fortune) {
            if (redstoneOre()) {
                java.util.Random random = world instanceof legacyconnector.v1_12_2.net.minecraft.world.World w ? w.rand : new java.util.Random();
                return 1 + random.nextInt(5);
            }
            if (legacyOre()) {
                java.util.Random random = world instanceof legacyconnector.v1_12_2.net.minecraft.world.World w ? w.rand : new java.util.Random();
                return legacyconnector.v1_12_2.net.minecraft.block.BlockOre.mcc$vanillaOreExp(this, random);
            }
            return super.getExpDrop(state, world, pos, fortune);
        }

        @Override protected legacyconnector.v1_12_2.net.minecraft.item.ItemStack getSilkTouchDrop(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            if (redstoneOre()) return new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(legacyconnector.v1_12_2.net.minecraft.init.Blocks.REDSTONE_ORE);
            return super.getSilkTouchDrop(state);
        }

        /** The default state of the modern block this one stands for (vanilla states map to it), or null. */
        private net.minecraft.world.level.block.state.BlockState modernState() {
            return mcc$modern instanceof net.minecraft.world.level.block.Block b ? b.defaultBlockState() : null;
        }

        @Override
        public int getLightValue(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            var m = modernState();
            return m == null ? super.getLightValue(state) : m.getLightEmission();
        }

        /** A lever, button or other signal source: doors and the like close again only when the neighbour that changed says it can give power. */
        @Override
        public boolean canProvidePower(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            var m = modernState();
            return m != null && m.isSignalSource();
        }

        /**
         * 1.12: air, plants and fluids have no collision box (null), air is not collidable and a fluid only when the trace asks for liquids.
         * The wrapper answered the full cube for all of them, so a mod's own ray tracer (iChunUtil's EntityHelper.rayTraceBlocks, copied from
         * vanilla) took the air in front of a Portal Gun's projectile for a hit and the projectile never landed.
         */
        @Override
        public legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB getCollisionBoundingBox(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state,
                legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess world, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos) {
            var m = modernState();
            if (m != null && m.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO).isEmpty()) return NULL_AABB;
            return super.getCollisionBoundingBox(state, world, pos);
        }

        @Override
        public boolean canCollideCheck(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state, boolean hitIfLiquid) {
            var m = modernState();
            if (m == null) return super.canCollideCheck(state, hitIfLiquid);
            if (m.isAir()) return false;
            if (!m.getFluidState().isEmpty() && m.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return hitIfLiquid;
            return super.canCollideCheck(state, hitIfLiquid);
        }

        @Override
        public boolean isOpaqueCube(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            var m = modernState();
            return m == null ? super.isOpaqueCube(state)
                    : m.canOcclude() && m.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
        }

        /**
         * The light the vanilla block stops, in 1.12 terms (opaque cubes 255). The constructor's answer was 255 for every wrapper, air included
         * (the modern block is bound later): mod grass under a tree "was covered by an opaque block" and died as soon as it got dark.
         */
        @Override
        public int getLightOpacity(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            var m = modernState();
            if (m == null) return super.getLightOpacity(state);
            if (m.is(net.minecraft.world.level.block.Blocks.WATER) || m.is(net.minecraft.world.level.block.Blocks.ICE)) return 3;
            int block = m.getLightBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
            return block >= 15 ? 255 : block;
        }

        @Override
        public boolean isFullCube(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            var m = modernState();
            return m == null ? super.isFullCube(state) : m.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO);
        }

        @Override
        public float getExplosionResistance(legacyconnector.v1_12_2.net.minecraft.entity.Entity exploder) {
            return mcc$modern instanceof net.minecraft.world.level.block.Block b ? b.getExplosionResistance() : super.getExplosionResistance(exploder);
        }

        @Override
        public legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType getRenderType(legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
            var m = modernState();
            if (m == null) return super.getRenderType(state);
            if (m.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType.LIQUID;
            return switch (m.getRenderShape()) {
                case INVISIBLE -> legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType.INVISIBLE;
                case ENTITYBLOCK_ANIMATED -> legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType.ENTITYBLOCK_ANIMATED;
                default -> legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType.MODEL;
            };
        }
    }

    /** A vanilla stairs block: mods check vanilla blocks with {@code instanceof BlockStairs} (EnderIO's painted stairs). */
    public static final class VanillaStairs extends legacyconnector.v1_12_2.net.minecraft.block.BlockStairs {
        VanillaStairs() {
            super(new VanillaBlock(Material.ROCK).getDefaultState());
        }
    }

    /** A vanilla item as a legacy object. */
    public static final class VanillaItem extends Item {
    }

    /**
     * A vanilla spawn egg as 1.12's {@code ItemMonsterPlacer}. 1.12 stored the entity in the stack's {@code EntityTag}; the modern egg is one
     * item per entity, so {@code getNamedIdFrom} falls back to the item's own entity.
     */
    public static final class VanillaSpawnEgg extends legacyconnector.v1_12_2.net.minecraft.item.ItemMonsterPlacer {
        private final net.minecraft.world.item.SpawnEggItem egg;

        VanillaSpawnEgg(net.minecraft.world.item.SpawnEggItem egg) {
            this.egg = egg;
        }

        @Override
        public ResourceLocation mcc$namedEntity() {
            return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(egg.getType(new net.minecraft.world.item.ItemStack(egg)));
        }
    }

    private static legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial toolMaterial(net.minecraft.world.item.Tier tier) {
        if (tier == net.minecraft.world.item.Tiers.WOOD) return legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial.WOOD;
        if (tier == net.minecraft.world.item.Tiers.STONE) return legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial.STONE;
        if (tier == net.minecraft.world.item.Tiers.IRON) return legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial.IRON;
        if (tier == net.minecraft.world.item.Tiers.GOLD) return legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial.GOLD;
        return legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial.DIAMOND; // diamond and netherite
    }

    /** Vanilla tools as the legacy tool classes, with their 1.12 material. */
    public static final class VanillaSword extends legacyconnector.v1_12_2.net.minecraft.item.ItemSword {
        VanillaSword(legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial m) {
            super(m);
        }
    }

    public static final class VanillaAxe extends legacyconnector.v1_12_2.net.minecraft.item.ItemAxe {
        VanillaAxe(legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial m) {
            super(m);
        }
    }

    public static final class VanillaPickaxe extends legacyconnector.v1_12_2.net.minecraft.item.ItemPickaxe {
        VanillaPickaxe(legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial m) {
            super(m);
        }
    }

    public static final class VanillaSpade extends legacyconnector.v1_12_2.net.minecraft.item.ItemSpade {
        VanillaSpade(legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial m) {
            super(m);
        }
    }

    public static final class VanillaHoe extends legacyconnector.v1_12_2.net.minecraft.item.ItemHoe {
        VanillaHoe(legacyconnector.v1_12_2.net.minecraft.item.Item.ToolMaterial m) {
            super(m);
        }
    }

    public static final class VanillaArmor extends legacyconnector.v1_12_2.net.minecraft.item.ItemArmor {
        VanillaArmor(legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial m, legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot slot) {
            super(m, m == legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial.LEATHER ? 0 : 1, slot);
        }
    }

    /** 1.12's ItemSpectralArrow: shoots a spectral arrow. */
    public static final class VanillaSpectralArrow extends legacyconnector.v1_12_2.net.minecraft.item.ItemArrow {
        @Override
        public legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityArrow createArrow(legacyconnector.v1_12_2.net.minecraft.world.World worldIn,
                legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack, legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase shooter) {
            return new legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntitySpectralArrow(worldIn, shooter);
        }
    }

    /** A vanilla food item as a legacy {@code ItemFood}. */
    public static final class VanillaFood extends legacyconnector.v1_12_2.net.minecraft.item.ItemFood {
        VanillaFood(int amount, float saturation) {
            super(amount, saturation, false);
        }
    }

    /** Item registrations whose 1.12 constructors set the subtype flag, independent of modern flattening. */
    private static boolean hasVanillaItemSubtypes(String path) {
        return switch (path) {
            case "stone", "dirt", "planks", "sapling", "sand", "log", "log2", "leaves", "leaves2", "sponge",
                    "sandstone", "tallgrass", "wool", "yellow_flower", "red_flower", "stone_slab", "purpur_slab",
                    "monster_egg", "stonebrick", "wooden_slab", "cobblestone_wall", "quartz_block", "stained_hardened_clay",
                    "carpet", "double_plant", "stained_glass", "stained_glass_pane", "prismarine", "red_sandstone",
                    "stone_slab2", "concrete", "concrete_powder", "coal", "golden_apple", "fish", "cooked_fish", "dye",
                    "bed", "skull", "banner" -> true;
            default -> false;
        };
    }

    /** A vanilla block item as a legacy object. */
    public static final class VanillaItemBlock extends legacyconnector.v1_12_2.net.minecraft.item.ItemBlock {
        VanillaItemBlock(Block block) {
            super(block);
            var id = block.getRegistryName();
            if (id != null && "minecraft".equals(id.getNamespace()) && hasVanillaItemSubtypes(id.getPath())) {
                setHasSubtypes(true);
            }
        }

        /**
         * A vanilla block item used by legacy code (an arrow placing a torch where it hits, a mod's builder) places the way the modern item
         * does, which knows the vanilla block's placement states (wall torches, ladders, signs, slabs); the legacy wrapper block only has its
         * default state, so a torch stood upright on a wall. 1.12 placed against the face the code names, whatever the player looks at, so
         * the placement context puts that face first where the modern block asks for the looking direction.
         */
        @Override
        public legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult onItemUse(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player,
                legacyconnector.v1_12_2.net.minecraft.world.World world, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos,
                legacyconnector.v1_12_2.net.minecraft.util.EnumHand hand, legacyconnector.v1_12_2.net.minecraft.util.EnumFacing facing, float hitX, float hitY,
                float hitZ) {
            var p = player == null ? null : player.mcc$player();
            var level = world == null ? null : world.mcc$level();
            if (p == null || level == null || pos == null) return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
            var mh = hand == legacyconnector.v1_12_2.net.minecraft.util.EnumHand.OFF_HAND ? net.minecraft.world.InteractionHand.OFF_HAND
                    : net.minecraft.world.InteractionHand.MAIN_HAND;
            var stack = p.getItemInHand(mh);
            if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem)) return super.onItemUse(player, world, pos, hand, facing, hitX, hitY, hitZ);
            var mp = pos.mcc$modern();
            var dir = facing == null ? net.minecraft.core.Direction.UP : facing.mcc$modern();
            // hit offsets inside the block (some callers pass the absolute hit vector)
            var hit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(mp.getX() + within(hitX, mp.getX()),
                    mp.getY() + within(hitY, mp.getY()), mp.getZ() + within(hitZ, mp.getZ())), dir, mp, false);
            var r = blockItem.place(new FacePlaceContext(level, p, mh, stack, hit));
            if (r.consumesAction()) return legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.SUCCESS;
            return r == net.minecraft.world.InteractionResult.FAIL ? legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.FAIL
                    : legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.PASS;
        }

        private static double within(float hit, int block) {
            return hit >= 0.0F && hit <= 1.0F ? hit : Math.min(1.0, Math.max(0.0, hit - block));
        }
    }

    /** A placement against a named face: the direction into that face comes first among the "looking" directions the modern block asks. */
    static final class FacePlaceContext extends net.minecraft.world.item.context.BlockPlaceContext {
        FacePlaceContext(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
                net.minecraft.world.item.ItemStack stack, net.minecraft.world.phys.BlockHitResult hit) {
            super(level, player, hand, stack, hit);
        }

        @Override
        public net.minecraft.core.Direction[] getNearestLookingDirections() {
            net.minecraft.core.Direction into = getClickedFace().getOpposite();
            net.minecraft.core.Direction[] looking = super.getNearestLookingDirections();
            net.minecraft.core.Direction[] out = new net.minecraft.core.Direction[looking.length];
            out[0] = into;
            int i = 1;
            for (var d : looking) if (d != into && i < out.length) out[i++] = d;
            return out;
        }
    }
}
