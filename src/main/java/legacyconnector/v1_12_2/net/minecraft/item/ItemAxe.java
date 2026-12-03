package legacyconnector.v1_12_2.net.minecraft.item;

import com.google.common.collect.Sets;

public class ItemAxe extends ItemTool {
    private static final java.util.Set<legacyconnector.v1_12_2.net.minecraft.block.Block> EFFECTIVE_ON = Sets.newHashSet();

    public ItemAxe(ToolMaterial material) {
        super(6.0F, -3.2F, material, EFFECTIVE_ON);
    }

    protected ItemAxe(ToolMaterial material, float damage, float speed) {
        super(damage, speed, material, EFFECTIVE_ON);
    }

    /** 1.12: every block of wood, plant or vine material is mined at the tool material's speed, whatever tool the block names. */
    @Override
    public float getDestroySpeed(ItemStack stack, legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState state) {
        var material = state == null ? null : state.getMaterial();
        if (material != null && (material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.WOOD || material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.PLANTS || material == legacyconnector.v1_12_2.net.minecraft.block.material.Material.VINE)) return efficiency;
        return super.getDestroySpeed(stack, state);
    }
}
