package legacyconnector.v1_12_2.morph.avaritia.init;

import committee.nova.mods.avaritia.init.registry.ModDataComponents;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;

public class ModItems {
    public static final ItemStack redstoneSingularity = redstone();

    private static ItemStack redstone() {
        var stack = committee.nova.mods.avaritia.init.registry.ModItems.singularity.toStack();
        stack.set(ModDataComponents.SINGULARITY_ID, ResourceLocation.fromNamespaceAndPath("avaritia", "redstone"));
        return Stacks1122.fromModern(stack);
    }
}
