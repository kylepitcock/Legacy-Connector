package legacyconnector.v1_12_2.net.minecraft.client.renderer.block.statemap;

import java.util.LinkedHashMap;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.ModelResourceLocation;

public abstract class StateMapperBase implements IStateMapper {
    /**
     * Looked up by any state of the block, the extended wrapper of a plain state included: Forge's valid states of an ExtendedBlockState were the
     * extended ones, so a mod asking for its block's default state (Botania's ModelHandler, naming a special flower's item model) found it.
     */
    protected Map<IBlockState, ModelResourceLocation> mapStateModelLocations = new LinkedHashMap<>() {
        @Override
        public ModelResourceLocation get(Object key) {
            ModelResourceLocation found = super.get(key);
            if (found == null && key instanceof IBlockState state) {
                found = super.get(org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122.canonical(state));
            }
            return found;
        }
    };

    @SuppressWarnings({"unchecked", "rawtypes"})
    public String getPropertyString(Map<IProperty<?>, Comparable<?>> values) {
        StringBuilder sb = new StringBuilder();
        java.util.List<Map.Entry<IProperty<?>, Comparable<?>>> entries = new java.util.ArrayList<>(values.entrySet());
        entries.sort((a, b) -> a.getKey().getName().compareTo(b.getKey().getName()));
        for (var e : entries) {
            if (sb.length() != 0) sb.append(',');
            sb.append(e.getKey().getName()).append('=').append(((IProperty) e.getKey()).getName((Comparable) e.getValue()));
        }
        if (sb.length() == 0) sb.append("normal");
        return sb.toString();
    }

    @Override
    public Map<IBlockState, ModelResourceLocation> putStateModelLocations(Block blockIn) {
        for (IBlockState state : blockIn.getBlockState().getValidStates()) mapStateModelLocations.put(state, getModelResourceLocation(state));
        return mapStateModelLocations;
    }

    protected abstract ModelResourceLocation getModelResourceLocation(IBlockState state);
}
