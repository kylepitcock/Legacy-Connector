package legacyconnector.v1_12_2.net.minecraft.world.gen.structure;

import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * 1.12.2 generator of strongholds. The modern game places these structures itself, so this one starts none of its own; the queries
 * legacy code makes ({@code getNearestStructurePos}, {@code isInsideStructure}) answer from the modern structures (see
 * {@code Structures1122}).
 */
public class MapGenStronghold extends MapGenStructure {
    public MapGenStronghold() {
    }

    public MapGenStronghold(java.util.Map<String, String> options) {
    }

    @Override
    public String getStructureName() {
        return "Stronghold";
    }

    @Override
    protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
        return false;
    }

    @Override
    protected StructureStart getStructureStart(int chunkX, int chunkZ) {
        StructureStart start = StructureStart.mcc$empty(chunkX, chunkZ);
        // a mod's own stronghold generator takes the vanilla start and moves it: it gets a real one; the plain class leaves strongholds to the game
        if (getClass() != MapGenStronghold.class && this.world != null) {
            StructureStrongholdPieces.Stairs2 stairs = new StructureStrongholdPieces.Stairs2(0, this.rand, (chunkX << 4) + 2, (chunkZ << 4) + 2);
            start.components.add(stairs);
            stairs.buildComponent(stairs, start.components, this.rand);
            start.updateBoundingBox();
            start.markAvailableHeight(this.world, this.rand, 10);
        }
        return start;
    }

    @Override
    public BlockPos getNearestStructurePos(World worldIn, BlockPos pos, boolean findUnexplored) {
        this.world = worldIn;
        return org.kylepitcock.legacyconnector.v1_12_2.bridge.Structures1122.nearest(worldIn, "Stronghold", pos, findUnexplored);
    }

    @Override
    public boolean isInsideStructure(BlockPos pos) {
        return org.kylepitcock.legacyconnector.v1_12_2.bridge.Structures1122.inside(this.world, "Stronghold", pos) || super.isInsideStructure(pos);
    }
}
