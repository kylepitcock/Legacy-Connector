package legacyconnector.v1_12_2.net.minecraft.block.state;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty;

/** All states of a block: one per combination of its properties' values. */
public class BlockStateContainer {
    private final Block block;
    private final ImmutableList<IProperty<?>> properties;
    private final ImmutableList<IBlockState> validStates;

    public BlockStateContainer(Block block, IProperty<?>... properties) {
        this.block = block;
        List<IProperty<?>> sorted = new ArrayList<>(List.of(properties));
        sorted.sort((a, b) -> a.getName().compareTo(b.getName()));
        this.properties = ImmutableList.copyOf(sorted);
        List<StateImplementation> states = new ArrayList<>();
        combine(states, new LinkedHashMapHolder(), 0);
        Map<Map<IProperty<?>, Comparable<?>>, StateImplementation> byValues = new java.util.LinkedHashMap<>();
        for (StateImplementation s : states) byValues.put(s.getProperties(), s);
        for (StateImplementation s : states) {
            s.link(byValues);
            s.buildPropertyValueTable(byValues);
        }
        this.validStates = ImmutableList.copyOf(states);
    }

    private static final java.util.regex.Pattern NAME_PATTERN = java.util.regex.Pattern.compile("^[a-z0-9_]+$");

    /**
     * Vanilla's property check (mods' own containers call it while building states): the property's name. Invalid names are logged,
     * not thrown as in 1.12, since the states are only stored as one {@code meta} property here and loading the block matters more.
     */
    public static String validateProperty(Block block, IProperty<?> property) {
        String name = property.getName();
        if (!NAME_PATTERN.matcher(name).matches()) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/BlockState").debug("Block {} has an invalidly named property: {}",
                    block == null ? null : block.getClass().getName(), name);
        }
        return name;
    }

    /** Forge's {@code ExtendedBlockState} super call: listed properties plus unlisted ones (unlisted values live in the states' extended part). */
    public BlockStateContainer(Block block, IProperty<?>[] properties,
            ImmutableMap<legacyconnector.v1_12_2.net.minecraftforge.common.property.IUnlistedProperty<?>, java.util.Optional<?>> unlistedProperties) {
        this(block, properties);
    }

    /** Forge's builder: listed properties, plus unlisted ones (which make it an {@code ExtendedBlockState}). */
    public static class Builder {
        private final Block block;
        private final List<IProperty<?>> listed = new ArrayList<>();
        private final List<legacyconnector.v1_12_2.net.minecraftforge.common.property.IUnlistedProperty<?>> unlisted = new ArrayList<>();

        public Builder(Block block) {
            this.block = block;
        }

        public Builder add(IProperty<?>... props) {
            for (IProperty<?> p : props) if (p != null) listed.add(p);
            return this;
        }

        public Builder add(legacyconnector.v1_12_2.net.minecraftforge.common.property.IUnlistedProperty<?>... props) {
            for (var p : props) if (p != null) unlisted.add(p);
            return this;
        }

        public BlockStateContainer build() {
            IProperty<?>[] l = listed.toArray(new IProperty<?>[0]);
            if (unlisted.isEmpty()) return new BlockStateContainer(block, l);
            return new legacyconnector.v1_12_2.net.minecraftforge.common.property.ExtendedBlockState(block, l,
                    unlisted.toArray(new legacyconnector.v1_12_2.net.minecraftforge.common.property.IUnlistedProperty<?>[0]));
        }
    }

    /** Subclasses return their own state class (it must extend {@link StateImplementation}). */
    protected StateImplementation createState(Block block, ImmutableMap<IProperty<?>, Comparable<?>> properties) {
        return new StateImplementation(block, properties);
    }

    /** Forge's form with the unlisted properties' values (null for a plain container); mods override it to make their own states. */
    protected StateImplementation createState(Block block, ImmutableMap<IProperty<?>, Comparable<?>> properties,
            ImmutableMap<legacyconnector.v1_12_2.net.minecraftforge.common.property.IUnlistedProperty<?>, java.util.Optional<?>> unlistedProperties) {
        return createState(block, properties);
    }

    /** Insertion-ordered value assignment being built. */
    private static final class LinkedHashMapHolder {
        final Map<IProperty<?>, Comparable<?>> values = new java.util.LinkedHashMap<>();
    }

    private void combine(List<StateImplementation> out, LinkedHashMapHolder current, int index) {
        if (index == properties.size()) {
            out.add(createState(block, ImmutableMap.copyOf(current.values), null));
            return;
        }
        IProperty<?> p = properties.get(index);
        for (Comparable<?> v : p.getAllowedValues()) {
            current.values.put(p, v);
            combine(out, current, index + 1);
        }
        current.values.remove(p);
    }

    public ImmutableList<IBlockState> getValidStates() {
        return validStates;
    }

    public IBlockState getBaseState() {
        return validStates.get(0);
    }

    public Block getBlock() {
        return block;
    }

    public Collection<IProperty<?>> getProperties() {
        return properties;
    }

    public IProperty<?> getProperty(String name) {
        for (IProperty<?> p : properties) if (p.getName().equals(name)) return p;
        return null;
    }

    public static class StateImplementation extends BlockStateBase {
        private final Block block;
        private final ImmutableMap<IProperty<?>, Comparable<?>> values;
        private final Map<String, StateImplementation> neighbours = new HashMap<>();

        protected StateImplementation(Block block, ImmutableMap<IProperty<?>, Comparable<?>> values) {
            this.block = block;
            this.values = values;
        }

        /** Forge: a state with its neighbour table already built (mods' own state containers copy states this way). */
        protected StateImplementation(Block block, ImmutableMap<IProperty<?>, Comparable<?>> values,
                com.google.common.collect.ImmutableTable<IProperty<?>, Comparable<?>, IBlockState> propertyValueTable) {
            this(block, values);
            this.propertyValueTable = propertyValueTable;
        }

        /** The state for each other value of each property (vanilla's neighbour table; mods' state classes read it). */
        protected com.google.common.collect.ImmutableTable<IProperty<?>, Comparable<?>, IBlockState> propertyValueTable;

        public com.google.common.collect.ImmutableTable<IProperty<?>, Comparable<?>, IBlockState> getPropertyValueTable() {
            return propertyValueTable;
        }

        /** Builds {@link #propertyValueTable} from all states of the container by their property values. */
        public void buildPropertyValueTable(Map<Map<IProperty<?>, Comparable<?>>, StateImplementation> map) {
            com.google.common.collect.Table<IProperty<?>, Comparable<?>, IBlockState> table = com.google.common.collect.HashBasedTable.create();
            for (var entry : values.entrySet()) {
                IProperty<?> property = entry.getKey();
                for (Comparable<?> value : property.getAllowedValues()) {
                    if (value.equals(entry.getValue())) continue;
                    Map<IProperty<?>, Comparable<?>> wanted = new HashMap<>(values);
                    wanted.put(property, value);
                    StateImplementation other = map.get(wanted);
                    if (other != null) table.put(property, value, other);
                }
            }
            this.propertyValueTable = com.google.common.collect.ImmutableTable.copyOf(table);
        }

        /** Neighbour table key: the value's serialized name (an enum's own text may be shared: quartz lines_x, lines_y and lines_z all print "lines"). */
        @SuppressWarnings({"unchecked", "rawtypes"})
        private static String neighbourKey(IProperty<?> property, Object value) {
            String name;
            try {
                name = ((IProperty) property).getName((Comparable) value);
            } catch (RuntimeException e) {
                name = String.valueOf(value);
            }
            return property.getName() + "=" + name;
        }

        /**
         * Fills the neighbour table: for every property and every other allowed value, the state that differs in exactly that property. One hash lookup per
         * (property, value), not a scan of all states (a fence with many properties has tens of thousands of states: the scan took minutes).
         */
        void link(Map<Map<IProperty<?>, Comparable<?>>, StateImplementation> byValues) {
            for (var entry : values.entrySet()) {
                IProperty<?> property = entry.getKey();
                for (Comparable<?> value : property.getAllowedValues()) {
                    if (value.equals(entry.getValue())) continue;
                    Map<IProperty<?>, Comparable<?>> wanted = new HashMap<>(values);
                    wanted.put(property, value);
                    StateImplementation other = byValues.get(wanted);
                    if (other != null) neighbours.put(neighbourKey(property, value), other);
                }
            }
        }

        @Override
        public Collection<IProperty<?>> getPropertyKeys() {
            return values.keySet();
        }

        @SuppressWarnings("unchecked")
        @Override
        public <T extends Comparable<T>> T getValue(IProperty<T> property) {
            Comparable<?> v = values.get(property);
            if (v == null) {
                // a vanilla block carries no properties here: the first allowed value stands in (a state read must not fail loading)
                var allowed = property == null ? null : property.getAllowedValues();
                return allowed == null || allowed.isEmpty() ? null : allowed.iterator().next();
            }
            return (T) v;
        }

        @Override
        public <T extends Comparable<T>, V extends T> IBlockState withProperty(IProperty<T> property, V value) {
            Comparable<?> current = property == null ? null : values.get(property);
            if (current == null) return this; // vanilla blocks carry no properties here: the state stays as it is
            if (current.equals(value)) return this;
            StateImplementation next = neighbours.get(neighbourKey(property, value));
            if (next != null) return next;
            // a mod's own state container (subclassing this one with no properties, then building its states itself) fills only the
            // property value table through buildPropertyValueTable or the copying constructor, as vanilla 1.12's withProperty reads it
            var table = propertyValueTable;
            IBlockState fromTable = table == null ? null : table.get(property, value);
            return fromTable != null ? fromTable : this;
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        @Override
        public <T extends Comparable<T>> IBlockState cycleProperty(IProperty<T> property) {
            List<T> allowed = new ArrayList<>(property.getAllowedValues());
            T current = getValue(property);
            return withProperty(property, allowed.get((allowed.indexOf(current) + 1) % allowed.size()));
        }

        @Override
        public ImmutableMap<IProperty<?>, Comparable<?>> getProperties() {
            return values;
        }

        @Override
        public Block getBlock() {
            return block;
        }

        @Override
        public Material getMaterial() {
            Material m = block.getMaterialLegacy();
            return m != null ? m : Material.ROCK;
        }

        @Override
        public String toString() {
            return block.getRegistryName() + values.toString();
        }
    }
}
