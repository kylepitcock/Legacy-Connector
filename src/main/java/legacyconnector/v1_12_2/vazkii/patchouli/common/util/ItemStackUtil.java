package legacyconnector.v1_12_2.vazkii.patchouli.common.util;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Patchouli's 1.12 internal helper, retained for old addons against modern Patchouli builds. */
public final class ItemStackUtil {
    private ItemStackUtil() {}

    public static String serializeStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        net.minecraft.world.item.ItemStack modern = Stacks1122.toModern(stack);
        if (modern == null || modern.isEmpty()) return "";
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(modern.getItem()).toString();
        return modern.getCount() == 1 ? id : id + "#" + modern.getCount();
    }
}
