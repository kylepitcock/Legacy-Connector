package legacyconnector.v1_12_2.paulscode.sound;

import java.net.URL;
import org.kylepitcock.legacyconnector.v1_12_2.client.LegacySoundSystem1122;

/**
 * 1.12's paulscode sound system as mods drive it by source name: the type of {@code SoundManager.sndSystem} (its
 * {@code SoundSystemStarterThread} extends this, as in 1.12), which mods take by reflection and cast to this class (IC2 Classic's machine
 * loops). Sources play on the game's engine through {@link LegacySoundSystem1122}; calls are ignored off the client.
 */
public class SoundSystem {
    /** paulscode's generator; mods test it for null to see whether the sound system is still alive. */
    public java.util.Random randomNumberGenerator = new java.util.Random();

    public SoundSystem() {
    }

    private static boolean client() {
        return net.neoforged.fml.loading.FMLEnvironment.dist.isClient();
    }

    private static URL resource(String filename) {
        if (filename == null) return null;
        URL url = SoundSystem.class.getClassLoader().getResource(filename);
        return url != null ? url : Thread.currentThread().getContextClassLoader().getResource(filename);
    }

    public void newSource(boolean priority, String sourcename, URL url, String identifier, boolean toLoop, float x, float y, float z, int attModel,
            float distOrRoll) {
        if (client()) LegacySoundSystem1122.newSource(priority, sourcename, url, identifier, toLoop, x, y, z, attModel, distOrRoll);
    }

    public void newSource(boolean priority, String sourcename, String filename, boolean toLoop, float x, float y, float z, int attModel, float distOrRoll) {
        newSource(priority, sourcename, resource(filename), filename, toLoop, x, y, z, attModel, distOrRoll);
    }

    /** A streamed source (music); played as {@link #newSource} does, which streams too. */
    public void newStreamingSource(boolean priority, String sourcename, URL url, String identifier, boolean toLoop, float x, float y, float z,
            int attModel, float distOrRoll) {
        newSource(priority, sourcename, url, identifier, toLoop, x, y, z, attModel, distOrRoll);
    }

    public void newStreamingSource(boolean priority, String sourcename, String filename, boolean toLoop, float x, float y, float z, int attModel,
            float distOrRoll) {
        newSource(priority, sourcename, filename, toLoop, x, y, z, attModel, distOrRoll);
    }

    /** Plays a file on a temporary source; its name, so it can be changed while it plays. */
    public String quickPlay(boolean priority, URL url, String identifier, boolean toLoop, float x, float y, float z, int attModel, float distOrRoll) {
        return client() ? LegacySoundSystem1122.quickPlay(url, identifier, toLoop, x, y, z, attModel, distOrRoll) : null;
    }

    public String quickPlay(boolean priority, String filename, boolean toLoop, float x, float y, float z, int attModel, float distOrRoll) {
        return quickPlay(priority, resource(filename), filename, toLoop, x, y, z, attModel, distOrRoll);
    }

    public String quickStream(boolean priority, URL url, String identifier, boolean toLoop, float x, float y, float z, int attModel, float distOrRoll) {
        return quickPlay(priority, url, identifier, toLoop, x, y, z, attModel, distOrRoll);
    }

    public void play(String sourcename) {
        if (client()) LegacySoundSystem1122.play(sourcename);
    }

    /** Pausing stops the source; playing it again starts it over (the modern engine resumes no single sound). */
    public void pause(String sourcename) {
        stop(sourcename);
    }

    public void stop(String sourcename) {
        if (client()) LegacySoundSystem1122.stop(sourcename);
    }

    public void rewind(String sourcename) {
    }

    public void flush(String sourcename) {
    }

    /** Culling frees the source's channel: it stops (activate re-enables it for the next play). */
    public void cull(String sourcename) {
        stop(sourcename);
    }

    /** Re-enables a culled source; sources are never culled for good here. */
    public void activate(String sourcename) {
    }

    public void removeSource(String sourcename) {
        if (client()) LegacySoundSystem1122.removeSource(sourcename);
    }

    public void removeTemporarySources() {
    }

    public boolean playing(String sourcename) {
        return client() && LegacySoundSystem1122.playing(sourcename);
    }

    public void setPosition(String sourcename, float x, float y, float z) {
        if (client()) LegacySoundSystem1122.setPosition(sourcename, x, y, z);
    }

    public void setVolume(String sourcename, float value) {
        if (client()) LegacySoundSystem1122.setVolume(sourcename, value);
    }

    public float getVolume(String sourcename) {
        return client() ? LegacySoundSystem1122.getVolume(sourcename) : 0.0F;
    }

    public void setPitch(String sourcename, float value) {
        if (client()) LegacySoundSystem1122.setPitch(sourcename, value);
    }

    public float getPitch(String sourcename) {
        return client() ? LegacySoundSystem1122.getPitch(sourcename) : 1.0F;
    }

    public void setLooping(String sourcename, boolean loop) {
    }

    public void setAttenuation(String sourcename, int model) {
    }

    public void setDistOrRoll(String sourcename, float distOrRoll) {
    }

    public void setPriority(String sourcename, boolean priority) {
    }

    public void setVelocity(String sourcename, float x, float y, float z) {
    }

    public void setListenerPosition(float x, float y, float z) {
    }

    public void setListenerOrientation(float lookX, float lookY, float lookZ, float upX, float upY, float upZ) {
    }

    public void setMasterVolume(float volume) {
    }

    public float getMasterVolume() {
        return 1.0F;
    }

    public void cleanup() {
    }
}
