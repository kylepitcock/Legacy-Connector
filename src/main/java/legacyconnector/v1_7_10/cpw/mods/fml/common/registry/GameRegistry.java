package legacyconnector.v1_7_10.cpw.mods.fml.common.registry;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import legacyconnector.v1_7_10.cpw.mods.fml.common.IFuelHandler;
import legacyconnector.v1_7_10.cpw.mods.fml.common.IWorldGenerator;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.FurnaceRecipes;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.FuelBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.RecipeBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.TileEntityBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.WorldGenBridge;

public class GameRegistry {
    public enum Type {
        BLOCK, ITEM
    }

    /** Forge's private registry of generators; DragonAPI's retrogen settings read it reflectively. */
    private static final java.util.Set<IWorldGenerator> worldGenerators = new java.util.LinkedHashSet<>();
    /** Forge's generator list sorted by weight (read reflectively like {@code worldGenerators}). */
    private static final java.util.List<IWorldGenerator> sortedGeneratorList = new java.util.ArrayList<>();

    /** Forge recomputes {@code sortedGeneratorList} from the registered generators; callers invoke it reflectively. */
    private static void computeSortedGeneratorList() {
        java.util.List<IWorldGenerator> sorted = new java.util.ArrayList<>(worldGenerators);
        sortedGeneratorList.clear();
        sortedGeneratorList.addAll(sorted);
    }

    public static void registerWorldGenerator(IWorldGenerator generator, int modGenerationWeight) {
        synchronized (worldGenerators) {
            // a set in FML: a second registration of the same generator only changes its weight (WorldGenBridge)
            if (worldGenerators.add(generator)) sortedGeneratorList.add(generator);
        }
        WorldGenBridge.register(generator, modGenerationWeight);
        org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.generatorRegistered();
    }

    /**
     * Runs every registered world generator for one chunk with FML's per-chunk seeding. Forge called it from {@code Chunk.populateChunk};
     * here the engine does that itself, so this is for mods that run the generators on a chunk of their own making (retrogen, structures).
     */
    public static void generateWorld(int chunkX, int chunkZ, legacyconnector.v1_7_10.net.minecraft.world.World world,
            legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider chunkGenerator, legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider chunkProvider) {
        long worldSeed = world.getSeed();
        java.util.Random fmlRandom = new java.util.Random(worldSeed);
        long xSeed = fmlRandom.nextLong() >> 2 + 1L;
        long zSeed = fmlRandom.nextLong() >> 2 + 1L;
        long chunkSeed = (xSeed * chunkX + zSeed * chunkZ) ^ worldSeed;
        java.util.List<IWorldGenerator> generators;
        synchronized (worldGenerators) {
            generators = new java.util.ArrayList<>(sortedGeneratorList);
        }
        for (IWorldGenerator generator : generators) {
            fmlRandom.setSeed(chunkSeed);
            generator.generate(fmlRandom, chunkX, chunkZ, world, chunkGenerator, chunkProvider);
        }
    }

    /** Lets a mod's saved ids of a renamed block or item resolve to the new one; the layer keys saved data by name, so there is nothing to remap. */
    public static void addSubstitutionAlias(String modId, Type type, Object toReplace) {
    }

    public static void registerFuelHandler(IFuelHandler handler) {
        FuelBridge.register(handler);
    }

    public static void registerItem(Item item, String name) {
        registerItem(item, name, null);
    }

    public static Item registerItem(Item item, String name, String modId) {
        ItemBridge.register(item, name, modId);
        return item;
    }

    public static Block registerBlock(Block block, String name) {
        return registerBlock(block, ItemBlock.class, name);
    }

    public static Block registerBlock(Block block, Class<? extends ItemBlock> itemclass, String name) {
        return registerBlock(block, itemclass, name, (String) null);
    }

    public static Block registerBlock(Block block, Class<? extends ItemBlock> itemclass, String name, String modId, Object... itemCtorArgs) {
        BlockBridge.register(block, itemclass, name, modId, itemCtorArgs);
        return block;
    }

    public static Block registerBlock(Block block, Class<? extends ItemBlock> itemclass, String name, Object... itemCtorArgs) {
        return registerBlock(block, itemclass, name, null, itemCtorArgs);
    }

    public static void registerTileEntity(Class<? extends TileEntity> tileEntityClass, String id) {
        legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity.addMapping(tileEntityClass, id);
    }

    public static void registerTileEntityWithAlternatives(Class<? extends TileEntity> tileEntityClass, String id, String... alternatives) {
        legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity.addMapping(tileEntityClass, id);
        for (String alt : alternatives) TileEntityBridge.addAlias(alt, id);
    }

    public static void addRecipe(ItemStack output, Object... params) {
        addShapedRecipe(output, params);
    }

    public static IRecipe addShapedRecipe(ItemStack output, Object... params) {
        // Forge's GameRegistry.addShapedRecipe is CraftingManager.addRecipe: it answers vanilla ShapedRecipes (MCHeli casts the answer).
        // A recipe naming ore dictionary entries keeps the ore recipe, which the plain recipe cannot express.
        boolean plain = output != null && params != null && params.length > 0;
        if (plain) {
            int i = params[0] instanceof String[] ? 1 : 0;
            while (i < params.length && params[i] instanceof String) i++;
            if (i == params.length) plain = false;
            for (int k = i + 1; plain && k < params.length; k += 2) {
                if (!(params[k] instanceof ItemStack || params[k] instanceof legacyconnector.v1_7_10.net.minecraft.item.Item
                        || params[k] instanceof legacyconnector.v1_7_10.net.minecraft.block.Block)) plain = false;
            }
        }
        if (plain) {
            try {
                return legacyconnector.v1_7_10.net.minecraft.item.crafting.CraftingManager.getInstance().addRecipe(output, params);
            } catch (RuntimeException e) {
                // a pattern the plain list cannot hold: the ore recipe takes it
            }
        }
        return RecipeBridge.addShaped(output, params, true);
    }

    public static void addShapelessRecipe(ItemStack output, Object... params) {
        RecipeBridge.addShapeless(output, params);
    }

    public static void addRecipe(IRecipe recipe) {
        RecipeBridge.add(recipe);
    }

    // As in 1.7.10 these go through the smelting list, so lookups and removals (MineTweaker's furnace.remove) see them.
    public static void addSmelting(Block input, ItemStack output, float xp) {
        FurnaceRecipes.smelting().addSmeltingRecipe(new ItemStack(input, 1, Short.MAX_VALUE), output, xp);
    }

    public static void addSmelting(Item input, ItemStack output, float xp) {
        FurnaceRecipes.smelting().addSmeltingRecipe(new ItemStack(input, 1, Short.MAX_VALUE), output, xp);
    }

    public static void addSmelting(ItemStack input, ItemStack output, float xp) {
        FurnaceRecipes.smelting().addSmeltingRecipe(input, output, xp);
    }

    public static int getFuelValue(ItemStack stack) {
        return FuelBridge.burnTime(stack);
    }

    public static Block findBlock(String modId, String name) {
        return BlockBridge.byName(modId + ":" + name);
    }

    public static Item findItem(String modId, String name) {
        return ItemBridge.byName(modId + ":" + name);
    }

    public static ItemStack findItemStack(String modId, String name, int stackSize) {
        ItemStack custom = ItemBridge.customStack(modId, name, stackSize);
        if (custom != null) return custom;
        Item item = findItem(modId, name);
        return item == null ? null : new ItemStack(item, stackSize, 0);
    }

    /**
     * A stack of the item registered as {@code itemName} ("modid:name") with metadata and size, its tag parsed from
     * {@code nbtString} (Mojangson, as JsonToNBT reads it) when given; null when the item does not exist.
     */
    public static ItemStack makeItemStack(String itemName, int meta, int stackSize, String nbtString) {
        if (itemName == null) throw new IllegalArgumentException("The itemName cannot be null");
        Item item = ItemBridge.byName(itemName);
        if (item == null) return null;
        ItemStack stack = new ItemStack(item, stackSize, meta);
        if (nbtString != null && !nbtString.isEmpty()) {
            legacyconnector.v1_7_10.net.minecraft.nbt.NBTBase tag;
            try {
                tag = legacyconnector.v1_7_10.net.minecraft.nbt.JsonToNBT.func_150315_a(nbtString);
            } catch (legacyconnector.v1_7_10.net.minecraft.nbt.NBTException e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Registry").warn("Encountered an exception parsing ItemStack NBT string {}", nbtString, e);
                throw new RuntimeException(e);
            }
            if (!(tag instanceof legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound compound)) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Registry").warn("Unexpected NBT string - multiple values {}", nbtString);
                throw new RuntimeException("Invalid NBT JSON");
            }
            stack.setTagCompound(compound);
        }
        return stack;
    }

    public static void registerCustomItemStack(String name, ItemStack stack) {
        ItemBridge.registerCustomStack(name, stack);
    }

    public static UniqueIdentifier findUniqueIdentifierFor(Block block) {
        String name = BlockBridge.nameOf(block);
        return name == null ? null : new UniqueIdentifier(name);
    }

    public static UniqueIdentifier findUniqueIdentifierFor(Item item) {
        String name = ItemBridge.nameOf(item);
        return name == null ? null : new UniqueIdentifier(name);
    }

    public static final class UniqueIdentifier {
        public final String modId;
        public final String name;

        public UniqueIdentifier(String modId, String name) {
            this.modId = modId;
            this.name = name;
        }

        public UniqueIdentifier(String full) {
            int colon = full.indexOf(':');
            this.modId = colon < 0 ? "minecraft" : full.substring(0, colon);
            this.name = colon < 0 ? full : full.substring(colon + 1);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof UniqueIdentifier u && u.modId.equals(modId) && u.name.equals(name);
        }

        @Override
        public int hashCode() {
            return modId.hashCode() * 31 + name.hashCode();
        }

        @Override
        public String toString() {
            return modId + ":" + name;
        }
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.TYPE, ElementType.FIELD})
    public @interface ObjectHolder {
        String value();
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    public @interface ItemStackHolder {
        String value();

        int meta() default 0;

        String nbt() default "";
    }
}
