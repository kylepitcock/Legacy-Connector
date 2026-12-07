package org.kylepitcock.legacyconnector.compat.mods.redpower;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;

/**
 * RedPower 2's 1.2.5 build registers only its gems and ingots in the ore dictionary, so its nuggets, ores, nikolite, rubber wood and sapling
 * get no tags. This registers them under the names the mod's own 1.4.7 build uses (plus the log and sapling names). Mod specific on
 * purpose: only classes of the 1.2.5 package {@code eloraam.} are looked at.
 */
public final class RedPowerOreNames {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/OreDictionary");
    private static boolean done;

    private RedPowerOreNames() {}

    /** Before the tags are generated; the mods have registered everything by then. */
    public static synchronized void register() {
        if (done) return;
        int added = 0;
        for (Object o : ItemBridge.legacyRegistry()) {
            if (!(o instanceof Item item)) continue;
            Class<?> type = item instanceof ItemBlock ib && ib.mcc$block() != null ? ib.mcc$block().getClass() : item.getClass();
            if (!type.getName().startsWith("eloraam.")) continue;
            done = true;
            try {
                if (type.getSimpleName().equals("BlockCustomLog")) {
                    ItemStack any = new ItemStack(item, 1, OreDictionary.WILDCARD_VALUE);
                    added += add("woodRubber", any) + add("logWood", any);
                    continue;
                }
                List<ItemStack> subs = new ArrayList<>();
                item.getSubItems(item, null, subs);
                for (ItemStack s : subs) {
                    String name = s.getItem().getUnlocalizedName(s);
                    if (name == null) continue;
                    name = name.substring(name.indexOf('.') + 1);
                    if (name.matches("(nugget|ore)[A-Z][A-Za-z]*")) added += add(name, s);
                    else if (name.equals("nikolite")) added += add("dustNikolite", s);
                    else if (name.equals("rubbersapling")) added += add("treeSapling", s);
                }
            } catch (RuntimeException | LinkageError e) {
                LOG.debug("RedPower 1.2.5 ore names: {} skipped: {}", type.getName(), e.toString());
            }
        }
        if (added > 0) LOG.info("Registered {} RedPower 1.2.5 item(s) in the ore dictionary", added);
    }

    private static int add(String name, ItemStack stack) {
        OreDictionary.registerOre(name, stack.copy());
        return 1;
    }
}
