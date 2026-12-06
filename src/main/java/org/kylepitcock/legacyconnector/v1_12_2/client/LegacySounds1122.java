package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.Map;
import java.util.WeakHashMap;
import legacyconnector.v1_12_2.net.minecraft.client.audio.ISound;
import legacyconnector.v1_12_2.net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** 1.12.2 sounds as modern sound instances: the sound event id is the same, tickable sounds are updated by the modern sound manager. */
public final class LegacySounds1122 {
    /**
     * Legacy sound to its modern instance. The instance is held WEAKLY: a tickable instance references its legacy sound (the key), so a strong value in a
     * WeakHashMap kept every key alive for good (SRParasites' Venkrol tornado creates a new looping sound whenever isSoundPlaying says no: 70 leaked per second).
     * While a sound plays the sound manager holds the instance, which holds the key, so the entry stays exactly that long.
     */
    private static final Map<ISound, java.lang.ref.WeakReference<SoundInstance>> PLAYING = new WeakHashMap<>();
    /** A freshly started sound is not active in the engine until its channel is acquired; legacy mods ask isSoundPlaying right after, and start another one. */
    private static final long START_GRACE_NANOS = 750_000_000L;
    private static final Map<SoundInstance, Long> STARTED = new WeakHashMap<>();

    private LegacySounds1122() {}

    private static SoundSource source(ISound sound) {
        try {
            return sound.getCategory() == null ? SoundSource.MASTER : SoundSource.valueOf(sound.getCategory().name());
        } catch (IllegalArgumentException e) {
            return SoundSource.MASTER;
        }
    }

    /** The modern instance for a legacy sound (made and remembered here); null for a sound without a name. */
    public static SoundInstance instance(ISound sound) {
        if (sound == null || sound.getSoundLocation() == null) return null;
        var id = sound.getSoundLocation().mcc$modern();
        net.minecraft.client.resources.sounds.Sound entry = fixedEntry(sound, id);
        SoundInstance instance;
        if (sound instanceof ITickableSound tickable) {
            instance = new Tickable(tickable, id, source(sound), entry);
        } else {
            boolean relative = sound.getAttenuationType() == ISound.AttenuationType.NONE;
            instance = new Simple(id, source(sound), sound.getVolume(), sound.getPitch(), sound.canRepeat(),
                    sound.getRepeatDelay(), relative ? SoundInstance.Attenuation.NONE : SoundInstance.Attenuation.LINEAR,
                    sound.getXPosF(), sound.getYPosF(), sound.getZPosF(), relative, entry);
        }
        synchronized (PLAYING) {
            PLAYING.put(sound, new java.lang.ref.WeakReference<>(instance));
        }
        return instance;
    }

    /**
     * The sound file a legacy sound plays when its name is no sound event, or null. 1.12's SoundManager played {@code getSound()}, the entry
     * {@code createAccessor} picked, and a sound may answer that entry's own name as its location (a music handler's wrapper that forces one
     * track of an event does): played by that name the modern engine found no event and stayed silent.
     */
    private static net.minecraft.client.resources.sounds.Sound fixedEntry(ISound sound, net.minecraft.resources.ResourceLocation id) {
        try {
            if (Minecraft.getInstance().getSoundManager().getSoundEvent(id) != null) return null;
            var entry = sound.getSound();
            if (entry == null) {
                sound.createAccessor(legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft().getSoundHandler());
                entry = sound.getSound();
            }
            if (entry == null || entry == legacyconnector.v1_12_2.net.minecraft.client.audio.SoundHandler.MISSING_SOUND || entry.getSoundLocation() == null
                    || entry.getType() != legacyconnector.v1_12_2.net.minecraft.client.audio.Sound.Type.FILE) return null;
            return new net.minecraft.client.resources.sounds.Sound(entry.getSoundLocation().mcc$modern(),
                    net.minecraft.util.valueproviders.ConstantFloat.of(entry.getVolume()), net.minecraft.util.valueproviders.ConstantFloat.of(entry.getPitch()),
                    entry.getWeight(), net.minecraft.client.resources.sounds.Sound.Type.FILE, entry.isStreaming(), false, 16);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The sound event of an instance that plays a fixed file ({@link #fixedEntry}): resolving gives that file. */
    private static net.minecraft.client.sounds.WeighedSoundEvents resolveFixed(net.minecraft.resources.ResourceLocation id) {
        return new net.minecraft.client.sounds.WeighedSoundEvents(id, null);
    }

    /** A plain legacy sound; with an entry, it plays that file instead of resolving its name. */
    private static final class Simple extends SimpleSoundInstance {
        private final net.minecraft.client.resources.sounds.Sound entry;

        Simple(net.minecraft.resources.ResourceLocation id, SoundSource source, float volume, float pitch, boolean looping, int delay,
                SoundInstance.Attenuation attenuation, double x, double y, double z, boolean relative, net.minecraft.client.resources.sounds.Sound entry) {
            super(id, source, volume, pitch, RandomSource.create(), looping, delay, attenuation, x, y, z, relative);
            this.entry = entry;
        }

        @Override
        public net.minecraft.client.sounds.WeighedSoundEvents resolve(net.minecraft.client.sounds.SoundManager manager) {
            if (entry == null) return super.resolve(manager);
            this.sound = entry;
            return resolveFixed(getLocation());
        }
    }

    /** The legacy sound a modern instance plays, or a record standing in for a modern sound (for PlaySoundEvent handlers). */
    public static ISound legacy(SoundInstance instance) {
        synchronized (PLAYING) {
            for (var e : PLAYING.entrySet()) if (e.getValue().get() == instance) return e.getKey();
        }
        var id = instance.getLocation();
        legacyconnector.v1_12_2.net.minecraft.util.SoundCategory category;
        try {
            category = legacyconnector.v1_12_2.net.minecraft.util.SoundCategory.valueOf(instance.getSource().name());
        } catch (IllegalArgumentException e) {
            category = legacyconnector.v1_12_2.net.minecraft.util.SoundCategory.MASTER;
        }
        boolean resolved = instance.getSound() != null;
        return new legacyconnector.v1_12_2.net.minecraft.client.audio.PositionedSoundRecord(
                new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(id.getNamespace(), id.getPath()), category,
                resolved ? instance.getVolume() : 1.0F, resolved ? instance.getPitch() : 1.0F, instance.isLooping(), instance.getDelay(),
                instance.getAttenuation() == SoundInstance.Attenuation.NONE ? ISound.AttenuationType.NONE : ISound.AttenuationType.LINEAR,
                (float) instance.getX(), (float) instance.getY(), (float) instance.getZ());
    }

    public static void play(ISound sound, int delay) {
        SoundInstance instance = instance(sound);
        if (instance == null) return;
        var manager = Minecraft.getInstance().getSoundManager();
        synchronized (PLAYING) {
            STARTED.put(instance, System.nanoTime());
        }
        if (delay > 0) manager.playDelayed(instance, delay);
        else manager.play(instance);
    }

    public static boolean isPlaying(ISound sound) {
        SoundInstance instance;
        Long started;
        synchronized (PLAYING) {
            var ref = PLAYING.get(sound);
            instance = ref == null ? null : ref.get();
            started = instance == null ? null : STARTED.get(instance);
        }
        if (instance == null) return false;
        if (Minecraft.getInstance().getSoundManager().isActive(instance)) return true;
        return started != null && System.nanoTime() - started < START_GRACE_NANOS && !(instance instanceof AbstractTickableSoundInstance t && t.isStopped());
    }

    /**
     * The legacy sounds still playing, each with a source name (1.12's {@code SoundManager.invPlayingSounds}: sound to paulscode source).
     * A snapshot: changing it changes nothing.
     */
    public static Map<ISound, String> playing() {
        Map<ISound, String> out = new java.util.LinkedHashMap<>();
        var manager = Minecraft.getInstance().getSoundManager();
        synchronized (PLAYING) {
            for (var e : PLAYING.entrySet()) {
                var value = e.getValue().get();
                if (value != null && manager.isActive(value)) out.put(e.getKey(), Integer.toHexString(System.identityHashCode(value)));
            }
        }
        return out;
    }

    public static void stop(ISound sound) {
        SoundInstance instance;
        synchronized (PLAYING) {
            var ref = PLAYING.remove(sound);
            instance = ref == null ? null : ref.get();
        }
        if (instance != null) Minecraft.getInstance().getSoundManager().stop(instance);
    }

    /** A tickable legacy sound: each tick runs its update and copies its position, volume and pitch. */
    private static final class Tickable extends AbstractTickableSoundInstance {
        private final ITickableSound legacy;
        private final net.minecraft.client.resources.sounds.Sound entry;

        Tickable(ITickableSound legacy, net.minecraft.resources.ResourceLocation id, SoundSource source, net.minecraft.client.resources.sounds.Sound entry) {
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id), source, RandomSource.create());
            this.legacy = legacy;
            this.entry = entry;
            this.looping = legacy.canRepeat();
            this.delay = legacy.getRepeatDelay();
            this.relative = legacy.getAttenuationType() == ISound.AttenuationType.NONE;
            this.attenuation = relative ? Attenuation.NONE : Attenuation.LINEAR;
            copy();
        }

        private void copy() {
            this.x = legacy.getXPosF();
            this.y = legacy.getYPosF();
            this.z = legacy.getZPosF();
            this.volume = legacy.getVolume();
            this.pitch = legacy.getPitch();
        }

        @Override
        public net.minecraft.client.sounds.WeighedSoundEvents resolve(net.minecraft.client.sounds.SoundManager manager) {
            if (entry == null) return super.resolve(manager);
            this.sound = entry;
            return resolveFixed(getLocation());
        }

        @Override
        public void tick() {
            try {
                legacy.update();
                copy();
                if (legacy.isDonePlaying()) stop();
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Sound").warn("A legacy moving sound failed and was stopped: {}", e.toString());
                stop();
            }
        }
    }
}
