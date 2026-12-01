package legacyconnector.v1_12_2.net.minecraft.block.state;

import static org.junit.jupiter.api.Assertions.*;

import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty;
import legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyBool;
import legacyconnector.v1_12_2.net.minecraft.block.properties.PropertyInteger;
import org.junit.jupiter.api.Test;

/**
 * A mod's own state container that subclasses BlockStateContainer with no properties and builds its states itself, linking them only through
 * {@code buildPropertyValueTable} (IC2 Classic's BlockStateContainerIC2 does so): withProperty must move between those states, as in 1.12.
 */
class ModStateContainer1122Test {
    private static final PropertyInteger META = PropertyInteger.create("metadata", 0, 15);
    private static final PropertyBool ACTIVE = PropertyBool.create("active");

    @Test
    void withPropertyFollowsThePropertyValueTable() {
        List<BlockStateContainer.StateImplementation> states = new ArrayList<>();
        Map<Map<IProperty<?>, Comparable<?>>, BlockStateContainer.StateImplementation> byValues = new LinkedHashMap<>();
        for (int meta = 0; meta < 16; meta++) {
            for (boolean active : new boolean[] {false, true}) {
                Map<IProperty<?>, Comparable<?>> values = new HashMap<>();
                values.put(META, meta);
                values.put(ACTIVE, active);
                var s = new BlockStateContainer.StateImplementation(null, ImmutableMap.copyOf(values));
                byValues.put(values, s);
                states.add(s);
            }
        }
        for (var s : states) s.buildPropertyValueTable(byValues);
        IBlockState base = states.get(0);
        IBlockState seven = base.withProperty(META, 7);
        assertEquals(7, seven.getValue(META));
        assertEquals(Boolean.FALSE, seven.getValue(ACTIVE));
        IBlockState sevenActive = seven.withProperty(ACTIVE, true);
        assertEquals(7, sevenActive.getValue(META));
        assertEquals(Boolean.TRUE, sevenActive.getValue(ACTIVE));
        assertSame(base, sevenActive.withProperty(META, 0).withProperty(ACTIVE, false));

        // a copy made with the table constructor (IC2's IC2BlockState) moves the same way
        var source = (BlockStateContainer.StateImplementation) seven;
        var copy = new BlockStateContainer.StateImplementation(null, source.getProperties(), source.getPropertyValueTable());
        assertEquals(3, copy.withProperty(META, 3).getValue(META));
    }
}
