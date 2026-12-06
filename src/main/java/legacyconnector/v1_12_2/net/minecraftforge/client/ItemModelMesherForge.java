package legacyconnector.v1_12_2.net.minecraftforge.client;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** Forge's item model mesher: the model location an item stack was registered with (ModelLoader or a mesh definition). */
public class ItemModelMesherForge extends legacyconnector.v1_12_2.net.minecraft.client.renderer.ItemModelMesher {
    /** Forge's model locations by item delegate and metadata; registration goes to ModelLoader here. Read by reflection (CodeChickenLib). */
    @SuppressWarnings("unused")
    private final java.util.Map<legacyconnector.v1_12_2.net.minecraftforge.registries.IRegistryDelegate<legacyconnector.v1_12_2.net.minecraft.item.Item>, it.unimi.dsi.fastutil.ints.Int2ObjectMap<ModelResourceLocation>> locations = new java.util.AbstractMap<>() {
        @Override public it.unimi.dsi.fastutil.ints.Int2ObjectMap<ModelResourceLocation> get(Object key) {
            return legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.mcc$registeredLocations(key);
        }

        @Override public java.util.Set<Entry<legacyconnector.v1_12_2.net.minecraftforge.registries.IRegistryDelegate<legacyconnector.v1_12_2.net.minecraft.item.Item>, it.unimi.dsi.fastutil.ints.Int2ObjectMap<ModelResourceLocation>>> entrySet() {
            return legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.mcc$registeredLocations().entrySet();
        }
    };

    public ItemModelMesherForge(legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelManager manager) {
        super(manager);
    }

    /** The registered model location of the stack's item and metadata, or null (the item's default model then). */
    public ModelResourceLocation getLocation(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.mcc$model(stack.getItem(), getMetadata(stack));
    }
}
