package org.kylepitcock.legacyconnector.compat.mods.redpower;

import java.util.HashSet;
import java.util.Set;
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
                // by damage value, not getSubItems: 1.2.5 listed subtypes through client code only
                Set<String> seen = new HashSet<>();
                for (int meta = 0; meta < (item.getHasSubtypes() ? 32 : 1); meta++) {
                    ItemStack s = new ItemStack(item, 1, meta);
                    String name;
                    try {
                        name = s.getItem().getUnlocalizedName(s);
                    } catch (RuntimeException e) {
                        continue; // no such subtype
                    }
                    if (name == null) continue;
                    name = name.substring(name.indexOf('.') + 1);
                    LOG.debug("RedPower 1.2.5 {}:{} is {}", type.getSimpleName(), meta, name);
                    if (!seen.add(name)) continue;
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
