package legacyconnector.v1_7_10.net.minecraftforge.oredict;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.OreDictBridge;

/**
 * The Forge ore dictionary. Legacy registrations are kept here and exported as modern item tags
 * ({@code ingotCopper} -> {@code c:ingots/copper}) by {@link OreDictBridge}; lookups also see modern
 * items carrying the equivalent tag once tags are loaded, so legacy machines accept modern copper.
 */
public class OreDictionary {
    /** Registrations of stacks whose block had no item yet (see {@link #drainPending}). */
    private static final List<Object[]> PENDING = new ArrayList<>();

    public static final int WILDCARD_VALUE = Short.MAX_VALUE;
    private static final List<String> idToName = new ArrayList<>();
    private static final Map<String, Integer> nameToId = new HashMap<>();
    private static final List<ArrayList<ItemStack>> idToStack = new ArrayList<>();
    /** Forge's item-key to ore-ids map; mods that replace vanilla blocks read it by reflection. Key: item id | (damage + 1) << 16. */
    private static final Map<Integer, List<Integer>> stackToId = new HashMap<>();

    static {
        OreDictBridge.registerVanillaDefaults();
    }

    public static int getOreID(String name) {
        Integer id = nameToId.get(name);
        if (id == null) {
            idToName.add(name);
            id = idToName.size() - 1;
            nameToId.put(name, id);
            idToStack.add(new ArrayList<>());
        }
        return id;
    }

    public static String getOreName(int id) {
        return id >= 0 && id < idToName.size() ? idToName.get(id) : "Unknown";
    }

    public static String[] getOreNames() {
        return idToName.toArray(new String[0]);
    }

    public static int[] getOreIDs(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return new int[0];
        drainPending(); // registrations made before their block had an item (Forestry's ores) count too
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < idToStack.size(); i++) {
            for (ItemStack s : idToStack.get(i)) {
                if (itemMatches(s, stack, false)) {
                    out.add(i);
                    break;
                }
            }
        }
        for (String name : OreDictBridge.modernNamesFor(stack)) {
            int id = getOreID(name);
            if (!out.contains(id)) out.add(id);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    @Deprecated
    public static int getOreID(ItemStack stack) {
        int[] ids = getOreIDs(stack);
        return ids.length == 0 ? -1 : ids[0];
    }

    /** All stacks registered under {@code name}, plus modern items in the equivalent tag. */
    public static ArrayList<ItemStack> getOres(String name) {
        drainPending();
        ArrayList<ItemStack> backing = idToStack.get(getOreID(name));
        ArrayList<ItemStack> out = new UnmodifiableArrayList<>(backing);
        for (ItemStack modern : OreDictBridge.modernItemsFor(name)) {
            boolean dupe = false;
            for (ItemStack s : out) if (itemMatches(s, modern, false)) dupe = true;
            if (!dupe) out.add(modern);
        }
        return out;
    }

    /**
     * Forge returns this view of a registration list; DragonAPI reaches the mutable backing list through the private
     * {@code list} field, so the field and the class name are part of the contract.
     */
    private static class UnmodifiableArrayList<E> extends ArrayList<E> {
        private final ArrayList<E> list;

        UnmodifiableArrayList(ArrayList<E> list) {
            super(list);
            this.list = list;
        }
    }

    /** The shared empty result for unknown names ({@link #getOres(String, boolean)} without creating the entry). */
    public static final ArrayList<ItemStack> EMPTY_LIST = new UnmodifiableArrayList<>(new ArrayList<>());

    /**
     * 1.7.10.2+: {@code alwaysCreateEntry} registers the name when it is unknown; otherwise an unknown name gives
     * {@link #EMPTY_LIST} (unless modern items carry the equivalent tag) and is not registered.
     */
    public static ArrayList<ItemStack> getOres(String name, boolean alwaysCreateEntry) {
        if (alwaysCreateEntry || name == null || nameToId.containsKey(name)) return getOres(name);
        List<ItemStack> modern = OreDictBridge.modernItemsFor(name);
        if (modern == null || modern.isEmpty()) return EMPTY_LIST;
        return new UnmodifiableArrayList<>(new ArrayList<>(modern));
    }

    /** Forge registered the vanilla ores here; the layer registers them from the modern tags on first lookup. */
    public static void initVanillaEntries() {
    }

    public static void rebakeMap() {
    }

    public static ArrayList<ItemStack> getOres(Integer id) {
        return getOres(getOreName(id));
    }

    public static boolean doesOreNameExist(String name) {
        return nameToId.containsKey(name);
    }

    public static boolean containsMatch(boolean strict, ItemStack[] inputs, ItemStack... targets) {
        for (ItemStack input : inputs) for (ItemStack target : targets) if (itemMatches(target, input, strict)) return true;
        return false;
    }

    public static boolean containsMatch(boolean strict, List<ItemStack> inputs, ItemStack... targets) {
        return containsMatch(strict, inputs.toArray(new ItemStack[0]), targets);
    }

    public static boolean itemMatches(ItemStack target, ItemStack input, boolean strict) {
        if (input == null && target != null || input != null && target == null) return false;
        if (input == null) return true;
        return target.getItem() == input.getItem()
                && (target.getItemDamage() == WILDCARD_VALUE && !strict || target.getItemDamage() == input.getItemDamage());
    }

    public static void registerOre(String name, Item ore) {
        registerOre(name, new ItemStack(ore));
    }

    public static void registerOre(String name, Block ore) {
        registerOre(name, new ItemStack(ore));
    }

    public static void registerOre(int id, ItemStack ore) {
        registerOre(getOreName(id), ore);
    }

    /**
     * 1.4.7 mods write a block's item straight into {@code Item.itemsList} and register the ore names of its subtypes at once, before the block is
     * registered (Forestry's ores): the stack has no item yet. Such registrations wait until the block has one, then count (they were dropped, so
     * oreCopper, oreTin and oreApatite never reached the ore tags, #382).
     */
    private static synchronized void drainPending() {
        if (PENDING.isEmpty()) return;
        for (var it = new ArrayList<>(PENDING).iterator(); it.hasNext();) {
            Object[] e = it.next();
            ItemStack stack = (ItemStack) e[1];
            if (stack.getItem() == null) continue;
            PENDING.remove(e);
            registerOre((String) e[0], stack);
        }
    }

    public static void registerOre(String name, ItemStack ore) {
        if (name != null && !name.isEmpty() && ore != null && ore.getItem() == null && ore.mcc$pendingBlock() != null) {
            synchronized (OreDictionary.class) {
                PENDING.add(new Object[] {name, ore});
            }
            return;
        }
        drainPending();
        if (name == null || name.isEmpty() || ore == null || ore.getItem() == null) return;
        int id = getOreID(name);
        ItemStack copy = ore.copy();
        idToStack.get(id).add(copy);
        int key = Item.getIdFromItem(copy.getItem());
        if (copy.getItemDamage() != WILDCARD_VALUE) key |= (copy.getItemDamage() + 1) << 16;
        List<Integer> ids = stackToId.computeIfAbsent(key, k -> new ArrayList<>());
        if (!ids.contains(id)) ids.add(id);
        OreDictBridge.onRegister(name, copy);
        if (name.length() > 3 && name.startsWith("ore") && Character.isUpperCase(name.charAt(3)) && copy.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock ib) {
            // a block registered as an ore generates deep too (deepslate twin); generators that build their WorldGenMinable while generating cannot register one then
            org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.oreRegisteredInOreDict(ib, copy.getItemDamage());
        }
        MinecraftForge.EVENT_BUS.post(new OreRegisterEvent(name, copy));
    }

    /** Snapshot of every legacy registration, for tag generation. */
    public static Map<String, List<ItemStack>> mcc$registrations() {
        drainPending();
        Map<String, List<ItemStack>> out = new HashMap<>();
        for (int i = 0; i < idToName.size(); i++) if (!idToStack.get(i).isEmpty()) out.put(idToName.get(i), idToStack.get(i));
        return out;
    }

    public static class OreRegisterEvent extends Event {
        public final String Name;
        public final ItemStack Ore;

        public OreRegisterEvent(String name, ItemStack ore) {
            this.Name = name;
            this.Ore = ore;
        }
    }

    /**
     * A recipe ingredient that is none of the types Forge's ore recipes accept. DragonAPI patches {@code ShapedOreRecipe} (RecipeStackParsing)
     * so that its {@code BlockKey} (a block with metadata) is an ingredient: it becomes the stack of that block. The raw key stayed in the
     * recipe here, and IndustrialCraft 2's recipe scan, which accepts stacks, ore names and stack lists only, ended the game at start-up
     * over 53 RotaryCraft/ChromatiCraft recipes. Any object that offers {@code asItemStack()} becomes that stack; others are kept.
     */
    public static Object mcc$ingredient(Object o) {
        if (o == null || o instanceof ItemStack || o instanceof String || o instanceof java.util.List) return o;
        try {
            java.lang.reflect.Method m = o.getClass().getMethod("asItemStack");
            if (ItemStack.class.isAssignableFrom(m.getReturnType())) {
                Object stack = m.invoke(o);
                if (stack != null) return stack;
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // not a stack-like ingredient: kept as it is
        }
        return o;
    }
}
