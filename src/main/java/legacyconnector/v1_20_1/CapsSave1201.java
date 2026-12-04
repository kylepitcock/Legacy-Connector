package legacyconnector.v1_20_1;

import legacyconnector.v1_20_1.net.minecraftforge.common.capabilities.CapabilityDispatcher;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Saving of the capability providers mods attach through {@code AttachCapabilitiesEvent}, where Forge 1.20.1 kept it: {@code ForgeCaps} in the NBT of
 * entities, block entities and chunks, and {@code data/capabilities.dat} of each dimension for levels. Without it a mod's player data, or Thermal
 * Dynamics' duct grids (a level capability, #303), was gone after the world was reopened.
 */
public final class CapsSave1201 {
    private CapsSave1201() {
    }

    private static final String KEY = "ForgeCaps";
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Forge1201");
    private static volatile boolean active;
    private static int warnings;

    /** Called once when 1.20.1 mods are present; until then the save hooks do nothing. */
    public static void enable(net.neoforged.bus.api.IEventBus gameBus) {
        active = true;
        gameBus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, CapsSave1201::onLevelLoad);
        gameBus.addListener(CapsSave1201::onChunkLoad);
        gameBus.addListener(CapsSave1201::onChunkSave);
    }

    /** Adds the attached providers' data of an object to its save tag. */
    public static void save(Object object, CompoundTag tag) {
        if (!active || tag == null) return;
        CapabilityDispatcher saved = Caps1201.saved(object);
        if (saved == null) return;
        try {
            CompoundTag caps = saved.serializeNBT();
            if (!caps.isEmpty()) tag.put(KEY, caps);
        } catch (RuntimeException | LinkageError e) {
            warn("save", object, e);
        }
    }

    /** Attaches the providers of an object being loaded and gives them their saved data back. */
    public static void load(Object object, CompoundTag tag) {
        if (!active || tag == null || !tag.contains(KEY, 10)) return;
        restore(object, tag.getCompound(KEY));
    }

    private static void restore(Object object, CompoundTag caps) {
        try {
            Caps1201.attach(object);
            CapabilityDispatcher saved = Caps1201.saved(object);
            if (saved != null) saved.deserializeNBT(caps);
        } catch (RuntimeException | LinkageError e) {
            warn("load", object, e);
        }
    }

    private static void warn(String what, Object object, Throwable e) {
        if (warnings < 10) {
            warnings++;
            LOG.warn("Could not {} the attached capabilities of {}", what, object.getClass().getName(), e);
        }
    }

    private static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Caps1201.attach(level);
        if (Caps1201.saved(level) == null) return;
        level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(() -> new LevelCaps(level), (tag, provider) -> {
            restore(level, tag);
            return new LevelCaps(level);
        }), "capabilities");
    }

    private static void onChunkLoad(ChunkDataEvent.Load event) {
        if (event.getChunk() instanceof LevelChunk chunk) load(chunk, event.getData());
    }

    private static void onChunkSave(ChunkDataEvent.Save event) {
        if (event.getChunk() instanceof LevelChunk chunk) save(chunk, event.getData());
    }

    /** The level's providers as saved data: always written, since the providers do not tell when they change. */
    private static final class LevelCaps extends SavedData {
        private final ServerLevel level;

        LevelCaps(ServerLevel level) {
            this.level = level;
        }

        @Override
        public boolean isDirty() {
            return true;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            CapabilityDispatcher saved = Caps1201.saved(level);
            if (saved != null) {
                try {
                    tag.merge(saved.serializeNBT());
                } catch (RuntimeException | LinkageError e) {
                    warn("save", level, e);
                }
            }
            return tag;
        }
    }
}
