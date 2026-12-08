package legacyconnector.v1_7_10.net.minecraftforge.common;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityMinecart;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/** Forge before 1.5: which item each cart class (and cart type) drops, and which cart an item stands for. */
public class MinecartRegistry {
    private record Key(Class<?> cart, int type) {}

    private static final Map<Key, ItemStack> ITEMS = new LinkedHashMap<>();

    public static void registerMinecart(Class cart, ItemStack item) {
        registerMinecart(cart, 0, item);
    }

    public static void registerMinecart(Class cart, int type, ItemStack item) {
        if (cart != null && item != null) ITEMS.put(new Key(cart, type), item);
    }

    public static void removeMinecart(Class cart, int type) {
        ITEMS.remove(new Key(cart, type));
    }

    public static ItemStack getItemForCart(Class cart) {
        return getItemForCart(cart, 0);
    }

    public static ItemStack getItemForCart(Class cart, int type) {
        ItemStack item = ITEMS.get(new Key(cart, type));
        return item == null ? null : item.copy();
    }

    public static ItemStack getItemForCart(EntityMinecart cart) {
        return getItemForCart(cart.getClass(), cart.getMinecartType());
    }

    private static Key keyFor(ItemStack item) {
        if (item == null) return null;
        for (var e : ITEMS.entrySet()) {
            if (e.getValue().isItemEqual(item)) return e.getKey();
        }
        return null;
    }

    public static Class getCartClassForItem(ItemStack item) {
        Key key = keyFor(item);
        return key == null ? null : key.cart();
    }

    public static int getCartTypeForItem(ItemStack item) {
        Key key = keyFor(item);
        return key == null ? -1 : key.type();
    }

    public static Set<ItemStack> getAllCartItems() {
        Map<Object, ItemStack> all = new HashMap<>();
        for (ItemStack item : List.copyOf(ITEMS.values())) all.put(item, item);
        return new java.util.HashSet<>(all.values());
    }
}
