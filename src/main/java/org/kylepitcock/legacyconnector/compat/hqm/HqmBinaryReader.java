package org.kylepitcock.legacyconnector.compat.hqm;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Compat label: Hardcore Questing Mode. Reads {@code quests.hqm}, HQM 4.x's bit stream (least significant bit first, the format of
 * {@code DataReader}/{@code DataBitHelper}, file versions {@code FileVersion.NO_ITEM_IDS_FIX} (17) to {@code CUSTOM_PRECISION_TYPES} (22)).
 * Reward bags (loot groups) after the quests are not read: nothing in the quest data refers to them.
 */
public final class HqmBinaryReader {
    /** First version whose item stacks are written by registry name (everything older used numeric ids or NBT and is not supported). */
    public static final int MIN_VERSION = 17;
    public static final int MAX_VERSION = 22;

    // FileVersion ordinals
    private static final int SETS = 2, LORE = 3, LOCK = 7, REPEATABLE_QUESTS = 13, TRIGGER_QUESTS = 14, OPTION_LINKS = 15, PARENT_COUNT = 18,
            REPUTATION = 19, REPUTATION_KILL = 20, REPUTATION_BARS = 21, CUSTOM_PRECISION_TYPES = 22;

    private final byte[] data;
    private int pos;
    private int buffer;
    private int bufferBits;
    private int version;

    private HqmBinaryReader(byte[] data) {
        this.data = data;
    }

    public static HqmBook read(byte[] bytes) throws IOException {
        try {
            return new HqmBinaryReader(bytes).readBook();
        } catch (RuntimeException e) {
            throw new IOException("Malformed quests.hqm: " + e, e);
        }
    }

    // ---- bit stream ------------------------------------------------------------------------------------------------

    private int bits(int count) throws IOException {
        int value = 0;
        for (int i = 0; i < count; i++) {
            if (bufferBits == 0) {
                if (pos >= data.length) throw new EOFException("quests.hqm ends inside a record");
                buffer = data[pos++] & 0xFF;
                bufferBits = 8;
            }
            value |= (buffer & 1) << i;
            buffer >>>= 1;
            bufferBits--;
        }
        return value;
    }

    private boolean bool() throws IOException {
        return bits(1) != 0;
    }

    /** HQM strings are length-prefixed platform-charset bytes: UTF-8 when valid, else Windows-1252 (written on Windows, section signs). */
    private String string(int lengthBits) throws IOException {
        int length = bits(lengthBits);
        if (length == 0) return null;
        byte[] raw = new byte[length];
        for (int i = 0; i < length; i++) raw[i] = (byte) bits(8);
        return decode(raw);
    }

    static String decode(byte[] raw) {
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(raw)).toString();
        } catch (CharacterCodingException e) {
            return new String(raw, java.nio.charset.Charset.forName("windows-1252"));
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** @return the decoded NBT (a Map), null when absent */
    private Object nbt() throws IOException {
        if (!bool()) return null;
        int length = bits(15);
        byte[] raw = new byte[length];
        for (int i = 0; i < length; i++) raw[i] = (byte) bits(8);
        try {
            return Nbt.read(raw);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private HqmBook.Stack stack(boolean withSize) throws IOException {
        String id = string(16);
        int size = withSize ? bits(16) : 1;
        int damage = bits(16);
        Object tag = nbt();
        if (id == null) return null;
        return new HqmBook.Stack(id, damage, size, tag instanceof Map<?, ?> m && !m.isEmpty());
    }

    /** An item without a stack size, as the icons and task items are written (item, damage, NBT). */
    private HqmBook.Stack icon() throws IOException {
        String id = string(16);
        int damage = bits(16);
        Object tag = nbt();
        if (id == null) return null;
        return new HqmBook.Stack(id, damage, 1, tag instanceof Map<?, ?> m && !m.isEmpty());
    }

    // ---- book ------------------------------------------------------------------------------------------------------

    private HqmBook readBook() throws IOException {
        HqmBook book = new HqmBook();
        version = bits(8);
        if (version < MIN_VERSION || version > MAX_VERSION) {
            throw new IOException("quests.hqm file version " + version + " is not supported (" + MIN_VERSION + " to " + MAX_VERSION + ")");
        }
        book.fileVersion = version;
        if (version >= LOCK) string(7); // pass code of the book editor, not needed
        if (version >= LORE) book.description = nz(string(16));
        int setCount = bits(5);
        for (int i = 0; i < setCount; i++) {
            HqmBook.QuestSet set = new HqmBook.QuestSet();
            set.name = nz(string(5));
            set.description = nz(string(16));
            if (version >= REPUTATION_BARS) {
                int bars = bits(8);
                for (int b = 0; b < bars; b++) bits(32);
            }
            book.sets.add(set);
        }
        if (version >= REPUTATION) readReputations(book);
        int count = bits(10);
        for (int id = 0; id < count; id++) {
            if (!bool()) continue;
            HqmBook.Quest quest = new HqmBook.Quest();
            quest.id = id;
            quest.name = nz(string(5));
            quest.description = nz(string(16));
            quest.x = bits(9);
            quest.y = bits(8);
            quest.bigIcon = bool();
            quest.set = bits(5);
            quest.icon = bool() ? icon() : null;
            if (bool()) {
                int n = bits(10);
                for (int i = 0; i < n; i++) quest.requirements.add(bits(10));
            }
            if (version >= OPTION_LINKS && bool()) {
                int n = bits(10);
                for (int i = 0; i < n; i++) quest.optionLinks.add(bits(10));
            }
            if (version >= REPEATABLE_QUESTS) {
                quest.repeatType = bits(2);
                if (quest.repeatType >= 2) quest.repeatHours = bits(32);
            }
            if (version >= TRIGGER_QUESTS) {
                quest.triggerType = bits(2);
                if (quest.triggerType == 2) quest.triggerTasks = bits(4);
            }
            if (version >= PARENT_COUNT && bool()) quest.parentRequirement = bits(10);
            int tasks = bits(4);
            for (int t = 0; t < tasks; t++) quest.tasks.add(readTask());
            quest.rewards = readRewards();
            quest.rewardChoices = readRewards();
            if (version >= REPUTATION) {
                int n = bits(3);
                for (int i = 0; i < n; i++) quest.reputationRewards.add(new HqmBook.ReputationReward(bits(8), bits(32)));
            }
            book.quests.put(id, quest);
        }
        for (HqmBook.Quest quest : book.quests.values()) {
            if (quest.set >= book.sets.size()) throw new IOException("quest " + quest.name + " names the missing set " + quest.set);
        }
        return book;
    }

    private void readReputations(HqmBook book) throws IOException {
        int count = bits(8);
        for (int i = 0; i < count; i++) {
            int id = bits(8);
            String name = nz(string(5));
            String neutral = nz(string(5));
            int markerCount = bits(5);
            List<HqmBook.Marker> markers = new ArrayList<>();
            for (int m = 0; m < markerCount; m++) markers.add(new HqmBook.Marker(nz(string(5)), bits(32)));
            // HQM keeps the markers sorted by value; marker indices in tasks refer to that order (the neutral marker is last)
            markers.sort(Comparator.comparingInt(HqmBook.Marker::value));
            book.reputations.add(new HqmBook.Reputation(id, name, neutral, markers));
        }
    }

    private List<HqmBook.Stack> readRewards() throws IOException {
        if (!bool()) return new ArrayList<>();
        int count = bits(3);
        List<HqmBook.Stack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            HqmBook.Stack stack = stack(true);
            if (stack != null) out.add(stack);
        }
        return out;
    }

    private HqmBook.Task readTask() throws IOException {
        HqmBook.Task task = new HqmBook.Task();
        int type = bits(version >= REPUTATION_KILL ? 4 : 3);
        if (type >= HqmBook.TaskType.values().length) throw new IOException("unknown task type " + type);
        task.type = HqmBook.TaskType.values()[type];
        task.name = nz(string(5));
        task.description = nz(string(16));
        switch (task.type) {
            case CONSUME, CRAFT, CONSUME_QDS, DETECT -> {
                int count = bits(6);
                for (int i = 0; i < count; i++) {
                    if (bool()) {
                        String id = string(16);
                        int damage = bits(16);
                        Object tag = nbt();
                        long required = bits(32) & 0xFFFFFFFFL;
                        HqmBook.Precision precision;
                        if (version < CUSTOM_PRECISION_TYPES) {
                            int old = bits(2);
                            precision = old == 1 ? HqmBook.Precision.NBT_FUZZY : old == 2 ? HqmBook.Precision.FUZZY
                                    : old == 3 ? HqmBook.Precision.ORE_DICTIONARY : HqmBook.Precision.PRECISE;
                        } else {
                            String name = string(30);
                            precision = precision(name);
                        }
                        if (id != null) {
                            task.items.add(new HqmBook.ItemRequirement(new HqmBook.Stack(id, damage, 1, tag instanceof Map<?, ?> m && !m.isEmpty()), null,
                                    required, precision));
                        }
                    } else {
                        Object tag = nbt();
                        if (tag instanceof Map<?, ?> m && m.get("FluidName") instanceof String fluid) {
                            long amount = m.get("Amount") instanceof Number n ? n.longValue() : 1000;
                            task.items.add(new HqmBook.ItemRequirement(null, fluid, amount, HqmBook.Precision.PRECISE));
                        }
                    }
                }
            }
            case LOCATION -> {
                int count = bits(3);
                for (int i = 0; i < count; i++) {
                    HqmBook.Stack icon = bool() ? icon() : null;
                    String name = nz(string(5));
                    int x = bits(32), y = bits(32), z = bits(32), radius = bits(32);
                    int visibility = bits(2);
                    int dimension = bits(32);
                    task.locations.add(new HqmBook.Location(icon, name, x, y, z, radius, visibility, dimension));
                }
            }
            case KILL -> {
                int count = bits(3);
                for (int i = 0; i < count; i++) {
                    HqmBook.Stack icon = bool() ? icon() : null;
                    String name = nz(string(5));
                    String mob = nz(string(10));
                    int kills = bits(16);
                    boolean exact = bool();
                    task.mobs.add(new HqmBook.Mob(icon, name, mob, kills, exact));
                }
            }
            case DEATH -> task.deaths = bits(12);
            case REPUTATION, REPUTATION_KILL -> {
                int count = bits(3);
                for (int i = 0; i < count; i++) {
                    int reputation = bits(8);
                    int lower = bool() ? bits(5) : -1;
                    int upper = bool() ? bits(5) : -1;
                    boolean inverted = bool();
                    task.reputation.add(new HqmBook.ReputationSetting(reputation, lower, upper, inverted));
                }
                if (task.type == HqmBook.TaskType.REPUTATION_KILL) task.kills = bits(12);
            }
        }
        return task;
    }

    static HqmBook.Precision precision(String name) {
        if (name == null) return HqmBook.Precision.PRECISE;
        return switch (name.toUpperCase(java.util.Locale.ROOT)) {
            case "NBT_FUZZY" -> HqmBook.Precision.NBT_FUZZY;
            case "FUZZY" -> HqmBook.Precision.FUZZY;
            case "ORE_DICTIONARY" -> HqmBook.Precision.ORE_DICTIONARY;
            default -> HqmBook.Precision.PRECISE;
        };
    }

    // ---- NBT (gzip-compressed compound of an item or fluid stack) --------------------------------------------------

    /** The few NBT tag types HQM stack data uses, decoded to Map / List / String / Number. */
    static final class Nbt {
        private Nbt() {}

        static Object read(byte[] compressed) throws IOException {
            try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(compressed)))) {
                int type = in.readByte();
                if (type != 10) return null;
                in.readUTF();
                return payload(in, 10, 0);
            }
        }

        private static Object payload(DataInputStream in, int type, int depth) throws IOException {
            if (depth > 64) throw new IOException("NBT nested too deeply");
            switch (type) {
                case 1: return in.readByte();
                case 2: return in.readShort();
                case 3: return in.readInt();
                case 4: return in.readLong();
                case 5: return in.readFloat();
                case 6: return in.readDouble();
                case 7: { byte[] b = new byte[in.readInt()]; in.readFully(b); return b; }
                case 8: return in.readUTF();
                case 9: {
                    int inner = in.readByte();
                    int n = in.readInt();
                    List<Object> list = new ArrayList<>();
                    for (int i = 0; i < n; i++) list.add(payload(in, inner, depth + 1));
                    return list;
                }
                case 10: {
                    Map<String, Object> map = new HashMap<>();
                    for (;;) {
                        int t = in.readByte();
                        if (t == 0) return map;
                        String name = in.readUTF();
                        map.put(name, payload(in, t, depth + 1));
                    }
                }
                case 11: { int[] a = new int[in.readInt()]; for (int i = 0; i < a.length; i++) a[i] = in.readInt(); return a; }
                case 12: { long[] a = new long[in.readInt()]; for (int i = 0; i < a.length; i++) a[i] = in.readLong(); return a; }
                default: throw new IOException("unknown NBT tag " + type);
            }
        }
    }
}
