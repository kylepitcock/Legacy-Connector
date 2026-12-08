package legacyconnector.v1_12_2.net.minecraft.world.gen.structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.ModernPiece1122;

/**
 * 1.12.2 stronghold pieces, built from the modern game's own: a mod's stronghold generator starts with {@link Stairs2} and either lets it
 * lay out a whole stronghold or sets {@link #strongComponentType} to ask for one room (a portal room right behind the stairs).
 */
public class StructureStrongholdPieces {
    /** The piece the next {@code getNextComponentNormal} must build; null for the ordinary layout. */
    public static Class<?> strongComponentType;

    public static void registerStrongholdPieces() {
        MapGenStructureIO.registerStructureComponent(ModernPiece1122.class, "MCCModern");
    }

    public static void prepareStructurePieces() {
        strongComponentType = null;
    }

    public static class PortalRoom extends ModernPiece1122 {
        public PortalRoom() {
        }

        PortalRoom(StructurePiece piece) {
            super(piece);
        }
    }

    public static class Stairs2 extends ModernPiece1122 {
        public List<StructureComponent> pendingChildren = new ArrayList<>();
        private int mcc$x;
        private int mcc$z;

        public Stairs2() {
        }

        public Stairs2(int type, Random rand, int x, int z) {
            super(new StrongholdPieces.StartPiece(RandomSource.create(rand.nextLong()), x, z));
            this.mcc$x = x;
            this.mcc$z = z;
        }

        @Override
        public void buildComponent(StructureComponent componentIn, List<StructureComponent> listIn, Random rand) {
            mcc$layOut(listIn, rand);
        }

        public StructureComponent getNextComponentNormal(Stairs2 start, List<StructureComponent> listIn, Random rand, int x, int y) {
            if (strongComponentType != PortalRoom.class) return mcc$layOut(listIn, rand);
            strongComponentType = null;
            StructureBoundingBox b = getBoundingBox();
            var facing = getCoordBaseMode();
            if (facing == null) return null;
            var direction = facing.mcc$modern();
            int px = direction == net.minecraft.core.Direction.WEST ? b.minX - 1 : direction == net.minecraft.core.Direction.EAST ? b.maxX + 1 : b.minX + x;
            int pz = direction == net.minecraft.core.Direction.NORTH ? b.minZ - 1 : direction == net.minecraft.core.Direction.SOUTH ? b.maxZ + 1 : b.minZ + x;
            StructurePiece room = StrongholdPieces.PortalRoom.createPiece(new StructurePiecesBuilder(), px, b.minY + y, pz, direction, getComponentType() + 1);
            if (room == null) return null;
            PortalRoom out = new PortalRoom(room);
            listIn.add(out);
            pendingChildren.add(out);
            return out;
        }

        /** A whole stronghold behind these stairs, laid out as the modern game does until it has a portal room. */
        private StructureComponent mcc$layOut(List<StructureComponent> listIn, Random rand) {
            RandomSource random = RandomSource.create(rand.nextLong());
            for (int attempt = 0; attempt < 32; attempt++) {
                StrongholdPieces.resetPieces();
                StrongholdPieces.StartPiece start = new StrongholdPieces.StartPiece(random, mcc$x, mcc$z);
                StructurePiecesBuilder builder = new StructurePiecesBuilder();
                builder.addPiece(start);
                start.addChildren(start, builder, random);
                while (!start.pendingChildren.isEmpty()) start.pendingChildren.remove(random.nextInt(start.pendingChildren.size())).addChildren(start, builder, random);
                if (start.portalRoomPiece == null && attempt < 31) continue;
                mcc$use(start);
                StructureComponent first = null;
                for (StructurePiece piece : builder.build().pieces()) {
                    if (piece == start) continue;
                    StructureComponent c = new ModernPiece1122(piece);
                    if (first == null) first = c;
                    listIn.add(c);
                }
                return first;
            }
            return null;
        }
    }
}
