package legacyconnector_relocated.sbs_1_12_2.com.shinoow.acintegration.integrations.minetweaker;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack;

/** Test double for ACI's static CT entry points; like ACI, each entry queues the operation for postInit. */
public final class Crystallizer {
    public static final List<String> TASKS = new ArrayList<>();
    public static void addCrystallization(IItemStack input, IItemStack first, IItemStack second, float chance) { TASKS.add("addCrystallization"); }
    public static void addSingleCrystallization(IItemStack input, IItemStack output, float chance) { TASKS.add("addSingleCrystallization"); }
    public static void removeCrystallizationInput(IItemStack input) { TASKS.add("removeCrystallizationInput"); }
    public static void removeCrystallizationOutput(IItemStack output) { TASKS.add("removeCrystallizationOutput"); }
}
