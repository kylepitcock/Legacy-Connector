package legacyconnector.v1_7_10.net.minecraft.world;

/**
 * Grass tint by climate: the colour map a mod put in, else the game's. A dedicated server has no colour maps, so there the
 * map's gradient (a triangle between the hot wet, hot dry and cold corners) is computed. Mods whose biomes ask for their
 * climate's colour got the temperate green for every biome (LOTR, #370).
 */
public class ColorizerGrass {
    private static int[] grassBuffer;

    public static void setGrassBiomeColorizer(int[] buffer) {
        grassBuffer = buffer != null && buffer.length >= 65536 ? buffer : null;
    }

    public static int getGrassColor(double temperature, double humidity) {
        int[] map = grassBuffer;
        if (map == null) return mcc$gameColor(temperature, humidity);
        temperature = Math.max(0.0, Math.min(1.0, temperature));
        humidity = Math.max(0.0, Math.min(1.0, humidity)) * temperature;
        int x = (int) ((1.0 - temperature) * 255.0);
        int y = (int) ((1.0 - humidity) * 255.0);
        return map[y << 8 | x];
    }

    private static int mcc$gameColor(double temperature, double humidity) {
        double t = Math.max(0.0, Math.min(1.0, temperature)), h = Math.max(0.0, Math.min(1.0, humidity));
        int loaded = net.minecraft.world.level.GrassColor.get(t, h) & 0xFFFFFF;
        return loaded != 0 ? loaded : mcc$gradient(t, h, 0x47CD33, 0xBFB755, 0x80B497);
    }

    static int mcc$gradient(double t, double h, int hotWet, int hotDry, int cold) {
        double wet = h * t, dry = t - wet, chill = 1.0 - t;
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double c = wet * (hotWet >> shift & 255) + dry * (hotDry >> shift & 255) + chill * (cold >> shift & 255);
            out |= (int) Math.round(c) << shift;
        }
        return out;
    }
}
