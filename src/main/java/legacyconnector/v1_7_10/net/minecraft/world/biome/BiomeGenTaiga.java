package legacyconnector.v1_7_10.net.minecraft.world.biome;

/** The taigas (1.7.10 {@code BiomeGenTaiga}): type 0 the taiga, 1 the mega taiga, 2 the mega spruce taiga; mods extend it for their own. */
public class BiomeGenTaiga extends BiomeGenBase {
    public BiomeGenTaiga(int id, int type) {
        super(id);
        this.theBiomeDecorator.treesPerChunk = 10;
        this.theBiomeDecorator.grassPerChunk = type == 1 || type == 2 ? 7 : 1;
        this.theBiomeDecorator.deadBushPerChunk = type == 1 || type == 2 ? 1 : 0;
        this.theBiomeDecorator.mushroomsPerChunk = type == 1 || type == 2 ? 3 : 1;
        setTemperatureRainfall(type == 0 ? 0.25F : 0.3F, 0.8F);
        this.spawnableCreatureList.add(new SpawnListEntry(legacyconnector.v1_7_10.net.minecraft.entity.passive.EntityWolf.class, 8, 4, 4));
    }
}
