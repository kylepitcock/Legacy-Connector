package legacyconnector.v1_12_2.net.minecraft.entity.ai;

/** Wanders, staying out of water (the modern water-avoiding stroll goal). */
public class EntityAIWanderAvoidWater extends EntityAIWander {
    protected final float probability;

    public EntityAIWanderAvoidWater(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed) {
        this(creature, speed, 0.001F);
    }

    public EntityAIWanderAvoidWater(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed, float probability) {
        this(creature, speed, probability, pathfinder(m -> new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(m, speed, probability)));
    }

    protected EntityAIWanderAvoidWater(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed, float probability,
            java.util.function.Function<net.minecraft.world.entity.Mob, net.minecraft.world.entity.ai.goal.Goal> goal) {
        super(creature, speed, 120, goal);
        this.probability = probability;
    }
}
