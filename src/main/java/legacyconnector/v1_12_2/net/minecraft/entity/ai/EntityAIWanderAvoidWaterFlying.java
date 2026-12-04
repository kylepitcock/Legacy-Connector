package legacyconnector.v1_12_2.net.minecraft.entity.ai;

/** Flies to random spots away from water (the modern water-avoiding flying goal). */
public class EntityAIWanderAvoidWaterFlying extends EntityAIWanderAvoidWater {
    public EntityAIWanderAvoidWaterFlying(legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature creature, double speed) {
        super(creature, speed, 0.001F, pathfinder(m -> new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal(m, speed)));
    }
}
