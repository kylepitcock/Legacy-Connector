package legacyconnector.v1_12_2.morph.avaritia.block;

import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** The old field's concrete type. Placement and interaction use the registered native crafting table. */
public class BlockExtremeCraftingTable extends Block {
    public BlockExtremeCraftingTable() {
        super(Material.ROCK);
        var id = ResourceLocation.fromNamespaceAndPath("avaritia", "extreme_crafting_table");
        setRegistryName(id.toString());
        mcc$modern = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
    }
}
