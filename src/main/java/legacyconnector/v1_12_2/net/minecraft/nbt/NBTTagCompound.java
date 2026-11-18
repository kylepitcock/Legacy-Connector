package legacyconnector.v1_12_2.net.minecraft.nbt;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

@com.google.gson.annotations.JsonAdapter(org.kylepitcock.legacyconnector.v1_12_2.bridge.LegacyGson1122.CompoundAdapter.class)
public class NBTTagCompound extends NBTBase {
    private final CompoundTag mcc$tag;
    /** Child views handed out, so repeated getCompoundTag(key) calls return the same object like in 1.12.2. */
    private final Map<String, NBTBase> mcc$children = new HashMap<>();

    public NBTTagCompound() {
        this(new CompoundTag());
    }

    public NBTTagCompound(CompoundTag tag) {
        this.mcc$tag = tag;
    }

    /** Reuses an entity's persistent-data view while the modern capability keeps the same backing compound. */
    public static NBTTagCompound mcc$wrapPersistentData(CompoundTag tag, NBTTagCompound previous) {
        return previous != null && previous.mcc$tag == tag ? previous : new NBTTagCompound(tag);
    }

    @Override
    public CompoundTag mcc$modern() {
        return mcc$tag;
    }

    @Override
    public byte getId() {
        return 10;
    }

    /** 1.12's private tag reader: the payload of a tag of type {@code id} (the key and depth are only for the legacy size tracker). */
    public static NBTBase readNBT(byte id, String key, java.io.DataInput input, int depth, NBTSizeTracker sizeTracker) throws java.io.IOException {
        if (id == 0) return new NBTTagEnd();
        var type = net.minecraft.nbt.TagTypes.getType(id);
        var accounter = sizeTracker == null ? net.minecraft.nbt.NbtAccounter.unlimitedHeap() : sizeTracker.mcc$accounter();
        return NBTBase.mcc$wrap(type.load(input, accounter), null);
    }

    /** Phantom field: 1.12's private {@code tagMap} (mods read it reflectively-by-name); accesses go through {@link #mcc$get$tagMap}. */
    @Deprecated
    public Map<String, NBTBase> tagMap;

    /** A live view of the compound as 1.12's key-to-tag map: reads and writes go to the tag. */
    public static Map<String, NBTBase> mcc$get$tagMap(NBTTagCompound c) {
        return new java.util.AbstractMap<String, NBTBase>() {
            @Override
            public Set<Map.Entry<String, NBTBase>> entrySet() {
                Set<Map.Entry<String, NBTBase>> out = new java.util.LinkedHashSet<>();
                for (String key : new java.util.ArrayList<>(c.getKeySet())) out.add(new java.util.AbstractMap.SimpleEntry<>(key, c.getTag(key)) {
                    @Override
                    public NBTBase setValue(NBTBase v) {
                        NBTBase old = super.setValue(v);
                        c.mcc$putTag(key, v);
                        return old;
                    }
                });
                return out;
            }

            @Override
            public NBTBase get(Object key) {
                return key instanceof String k && c.hasKey(k) ? c.getTag(k) : null;
            }

            @Override
            public boolean containsKey(Object key) {
                return key instanceof String k && c.hasKey(k);
            }

            @Override
            public NBTBase put(String key, NBTBase value) {
                NBTBase old = get(key);
                c.mcc$putTag(key, value);
                return old;
            }

            @Override
            public NBTBase remove(Object key) {
                if (!(key instanceof String k)) return null;
                NBTBase old = get(k);
                c.mcc$dropTag(k);
                return old;
            }

            @Override
            public int size() {
                return c.getKeySet().size();
            }
        };
    }

    public static void mcc$set$tagMap(NBTTagCompound c, Map<String, NBTBase> map) {
        for (String key : new java.util.ArrayList<>(c.getKeySet())) c.mcc$dropTag(key);
        if (map != null) for (Map.Entry<String, NBTBase> e : map.entrySet()) c.mcc$putTag(e.getKey(), e.getValue());
    }

    public Set<String> getKeySet() {
        return mcc$tag.getAllKeys();
    }

    public void setTag(String key, NBTBase value) {
        mcc$putTag(key, value);
    }

    /** What 1.12's {@code tagMap.put} did, without the subclass's setTag override (a subclass that stores through its tagMap would recurse). */
    public final void mcc$putTag(String key, NBTBase value) {
        if (value == null) return; // legacy stored null and failed later when writing the tag
        mcc$children.remove(key);
        mcc$tag.put(key, value.mcc$modern());
        if (value instanceof NBTTagCompound || value instanceof NBTTagList) {
            // Keep the caller's object live: legacy code often mutates a tag after inserting it.
            Tag inserted = mcc$tag.get(key);
            NBTBase view = NBTBase.mcc$wrap(inserted, this);
            mcc$children.put(key, view);
            value.mcc$parent = this;
            if (value instanceof NBTTagCompound c && inserted instanceof CompoundTag) {
                mcc$children.put(key, c);
                mcc$tag.put(key, c.mcc$tag);
            } else if (value instanceof NBTTagList l && inserted instanceof ListTag) {
                mcc$children.put(key, l);
                mcc$tag.put(key, l.mcc$modern());
            }
        }
        mcc$markDirty();
    }

    public void setByte(String key, byte value) {
        mcc$tag.putByte(key, value);
        mcc$markDirty();
    }

    public void setShort(String key, short value) {
        mcc$tag.putShort(key, value);
        mcc$markDirty();
    }

    public void setInteger(String key, int value) {
        mcc$tag.putInt(key, value);
        mcc$markDirty();
    }

    public void setLong(String key, long value) {
        mcc$tag.putLong(key, value);
        mcc$markDirty();
    }

    public void setFloat(String key, float value) {
        mcc$tag.putFloat(key, value);
        mcc$markDirty();
    }

    public void setDouble(String key, double value) {
        mcc$tag.putDouble(key, value);
        mcc$markDirty();
    }

    public void setString(String key, String value) {
        mcc$tag.putString(key, value);
        mcc$markDirty();
    }

    public void setByteArray(String key, byte[] value) {
        mcc$tag.putByteArray(key, value);
        mcc$markDirty();
    }

    public void setIntArray(String key, int[] value) {
        mcc$tag.putIntArray(key, value);
        mcc$markDirty();
    }

    public void setBoolean(String key, boolean value) {
        setByte(key, (byte) (value ? 1 : 0));
    }

    public NBTBase getTag(String key) {
        NBTBase child = mcc$children.get(key);
        if (child != null && mcc$tag.get(key) == child.mcc$modern()) return child;
        Tag tag = mcc$tag.get(key);
        if (tag == null) return null;
        NBTBase view = NBTBase.mcc$wrap(tag, this);
        if (view instanceof NBTTagCompound || view instanceof NBTTagList) mcc$children.put(key, view);
        return view;
    }

    public byte getTagId(String key) {
        Tag tag = mcc$tag.get(key);
        return tag == null ? 0 : tag.getId();
    }

    public boolean hasKey(String key) {
        return mcc$tag.contains(key);
    }

    public boolean hasKey(String key, int type) {
        return mcc$tag.contains(key, type);
    }

    public byte getByte(String key) {
        return mcc$tag.getByte(key);
    }

    public short getShort(String key) {
        return mcc$tag.getShort(key);
    }

    public int getInteger(String key) {
        return mcc$tag.getInt(key);
    }

    public long getLong(String key) {
        return mcc$tag.getLong(key);
    }

    public float getFloat(String key) {
        return mcc$tag.getFloat(key);
    }

    public double getDouble(String key) {
        return mcc$tag.getDouble(key);
    }

    public String getString(String key) {
        return mcc$tag.getString(key);
    }

    public byte[] getByteArray(String key) {
        return mcc$tag.get(key) instanceof ByteArrayTag b ? b.getAsByteArray() : new byte[0];
    }

    public int[] getIntArray(String key) {
        return mcc$tag.get(key) instanceof IntArrayTag i ? i.getAsIntArray() : new int[0];
    }

    /** Returns a live view; a missing key yields a detached empty compound, as in 1.12.2. */
    public NBTTagCompound getCompoundTag(String key) {
        NBTBase tag = getTag(key);
        return tag instanceof NBTTagCompound c ? c : new NBTTagCompound();
    }

    public NBTTagList getTagList(String key, int type) {
        NBTBase tag = getTag(key);
        if (tag instanceof NBTTagList list && (list.tagCount() == 0 || list.getTagType() == type)) return list;
        return new NBTTagList();
    }

    public boolean getBoolean(String key) {
        return getByte(key) != 0;
    }

    public void removeTag(String key) {
        mcc$dropTag(key);
    }

    /** What 1.12's {@code tagMap.remove} did, without the subclass's removeTag override. */
    public final void mcc$dropTag(String key) {
        mcc$children.remove(key);
        mcc$tag.remove(key);
        mcc$markDirty();
    }

    public boolean hasNoTags() {
        return mcc$tag.isEmpty();
    }

    /** {@link #hasNoTags} under the name later 1.12 mappings gave it. */
    public boolean isEmpty() {
        return hasNoTags();
    }

    @Override
    public NBTTagCompound copy() {
        return new NBTTagCompound(mcc$tag.copy());
    }

    public int getSize() {
        return mcc$tag.size();
    }

    public void setUniqueId(String key, java.util.UUID value) {
        if (value == null) return; // 1.12 threw a NullPointerException here (Galacticraft's laser turret without an owner); an unset id reads back as absent
        setLong(key + "Most", value.getMostSignificantBits());
        setLong(key + "Least", value.getLeastSignificantBits());
    }

    public java.util.UUID getUniqueId(String key) {
        return new java.util.UUID(getLong(key + "Most"), getLong(key + "Least"));
    }

    public boolean hasUniqueId(String key) {
        return hasKey(key + "Most", 4) && hasKey(key + "Least", 4);
    }

    public void merge(NBTTagCompound other) {
        for (String key : other.getKeySet()) {
            NBTBase value = other.getTag(key);
            if (value instanceof NBTTagCompound inner && hasKey(key, 10)) {
                getCompoundTag(key).merge(inner);
            } else {
                setTag(key, value.copy());
            }
        }
    }
}
