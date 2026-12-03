package legacyconnector.v1_7_10.net.minecraft.world;

/** Foliage tint by climate: the colour map a mod put in, else the game's (computed where there is none, as {@link ColorizerGrass}). */
public class ColorizerFoliage {
    private static int[] foliageBuffer;

    public static void setFoliageBiomeColorizer(int[] buffer) {
        foliageBuffer = buffer != null && buffer.length >= 65536 ? buffer : null;
    }

    public static int getFoliageColor(double temperature, double humidity) {
        int[] map = foliageBuffer;
        if (map == null) return mcc$gameColor(temperature, humidity);
        temperature = Math.max(0.0, Math.min(1.0, temperature));
        humidity = Math.max(0.0, Math.min(1.0, humidity)) * temperature;
        int x = (int) ((1.0 - temperature) * 255.0);
        int y = (int) ((1.0 - humidity) * 255.0);
        return map[y << 8 | x];
    }

    private static int mcc$gameColor(double temperature, double humidity) {
        double t = Math.max(0.0, Math.min(1.0, temperature)), h = Math.max(0.0, Math.min(1.0, humidity));
        int loaded = net.minecraft.world.level.FoliageColor.get(t, h) & 0xFFFFFF;
        return loaded != 0 ? loaded : ColorizerGrass.mcc$gradient(t, h, 0x1ABF00, 0xAEA42A, 0x60A17B);
    }

    public static int getFoliageColorPine() {
        return 0x619961;
    }

    public static int getFoliageColorBirch() {
        return 0x80A755;
    }

    public static int getFoliageColorBasic() {
        return 0x48B518;
    }
}
