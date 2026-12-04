package legacyconnector.v1_12_2.net.minecraft.entity.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;
import java.util.Map;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature;
import legacyconnector.v1_12_2.net.minecraft.pathfinding.PathNavigate;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RandomPositionGenerator1122Test {
    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        var dist = FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, Dist.CLIENT);
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void scoresPositionsWithTheLegacyCallbackAndKeepsTheEntityOffset() {
        var creature = new TestCreature();
        Vec3d pos = RandomPositionGenerator.findRandomTarget(creature, 1, 0);
        assertPosition(pos, 11.25);
        assertEquals(10, creature.scored);
    }

    @Test
    void honorsTheLegacyNavigatorsDestinationFilter() {
        var creature = new TestCreature();
        creature.rejectRight = true;
        assertPosition(RandomPositionGenerator.findRandomTarget(creature, 1, 0), 9.25);
        assertEquals(5, creature.scored);
    }

    @Test
    void towardsAndAwayKeepTheirLegacyDirectionConstraint() {
        var target = new Vec3d(20, 20.5, 30.75);
        assertPosition(RandomPositionGenerator.findRandomTargetBlockTowards(new TestCreature(), 1, 0, target), 11.25);
        assertPosition(RandomPositionGenerator.findRandomTargetBlockAwayFrom(new TestCreature(), 1, 0, target), 9.25);
    }

    @Test
    void rejectsAHighlyScoredPositionOutsideTheNearbyHome() {
        var creature = new TestCreature();
        creature.preferLeft = true;
        creature.setHomePosAndDistance(new BlockPos(11, 20, 30), 2);
        assertPosition(RandomPositionGenerator.findRandomTarget(creature, 1, 0), 11.25);
    }

    private static void assertPosition(Vec3d pos, double x) {
        assertNotNull(pos);
        assertEquals(x, pos.x);
        assertEquals(20.5, pos.y);
        assertEquals(30.75, pos.z);
    }

    private static final class TestCreature extends EntityCreature {
        boolean rejectRight;
        boolean preferLeft;
        int scored;
        private final Random random = new Random() {
            private int calls;

            @Override
            public int nextInt(int bound) {
                int call = calls++;
                return switch (call % 3) {
                    case 0 -> call / 3 % 2 == 0 ? 0 : 2;
                    case 1 -> 0;
                    default -> 1;
                };
            }
        };
        private final PathNavigate navigation = new PathNavigate(this, null) {
            @Override
            public boolean canEntityStandOnPos(BlockPos pos) {
                return !rejectRight || pos.getX() < 10;
            }
        };

        TestCreature() {
            super((net.minecraft.world.entity.LivingEntity) null);
            Entity.mcc$set$posX(this, 10.25);
            Entity.mcc$set$posY(this, 20.5);
            Entity.mcc$set$posZ(this, 30.75);
        }

        @Override
        public PathNavigate getNavigator() {
            return navigation;
        }

        @Override
        public Random getRNG() {
            return random;
        }

        @Override
        public float getBlockPathWeight(BlockPos pos) {
            scored++;
            return preferLeft ? -pos.getX() : pos.getX();
        }
    }
}
