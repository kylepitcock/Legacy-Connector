package org.kylepitcock.legacyconnector.compat.mods.redpower;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import org.kylepitcock.legacyconnector.v1_6_4.bridge.VanillaReplacements;

/**
 * RedPower 2's 1.2.5 build names its own copper ingot in crafting and Alloy Furnace recipes: no vanilla copper existed and it used no ore
 * dictionary for them. The mod's 1.4.7 build asks the ore dictionary for any {@code ingotCopper}, so the vanilla ingot works there; this
 * does the same for 1.2.5. Mod specific on purpose: only a copper ingot of the 1.2.5 package {@code eloraam.} is looked at.
 */
public final class RedPowerCopper {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static boolean done;

    private RedPowerCopper() {}

    /** Before the recipes are generated. */
    public static synchronized void register() {
        if (done) return;
        try {
            for (ItemStack copper : OreDictionary.getOres("ingotCopper")) {
                if (copper.getItem() == null || !copper.getItem().getClass().getName().startsWith("eloraam.")) continue;
                done = true;
                var modern = copper.mcc$modern();
                VanillaReplacements.standIn(BuiltInRegistries.ITEM.getKey(modern.getItem()).toString(), "minecraft:copper_ingot");
                alloys(copper);
                return;
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("RedPower 1.2.5 copper: {}", e.toString());
        }
    }

    /** A second copy of every Alloy Furnace recipe that takes the mod's copper, taking the vanilla ingot instead. */
    @SuppressWarnings("unchecked")
    private static void alloys(ItemStack copper) {
        try {
            Field field = Class.forName("eloraam.core.CraftLib", true, Thread.currentThread().getContextClassLoader()).getDeclaredField("alloyRecipes");
            field.setAccessible(true);
            List<Object> recipes = (List<Object>) field.get(null);
            List<Object> added = new ArrayList<>();
            for (Object entry : recipes) {
                if (!(entry instanceof List<?> pair) || pair.size() != 2 || !(pair.get(0) instanceof ItemStack[] inputs)) continue;
                ItemStack[] swapped = inputs.clone();
                boolean any = false;
                for (int i = 0; i < swapped.length; i++) {
                    if (swapped[i] == null || swapped[i].getItem() != copper.getItem() || swapped[i].getItemDamage() != copper.getItemDamage()) continue;
                    swapped[i] = ItemStack.mcc$wrap(new net.minecraft.world.item.ItemStack(Items.COPPER_INGOT, ItemStack.mcc$get$stackSize(swapped[i])));
                    any = true;
                }
                if (any) added.add(java.util.Arrays.asList(new Object[] {swapped, pair.get(1)}));
            }
            recipes.addAll(added);
            LOG.info("RedPower 1.2.5: {} Alloy Furnace recipe(s) also take vanilla copper ingots", added.size());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.debug("No RedPower alloy furnace recipes: {}", e.toString());
        }
    }
}
