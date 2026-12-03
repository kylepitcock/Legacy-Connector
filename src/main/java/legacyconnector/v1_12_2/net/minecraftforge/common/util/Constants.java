package legacyconnector.v1_12_2.net.minecraftforge.common.util;

/** Constants exposed by Forge 1.12.2 to legacy code and scripting languages. */
public class Constants {
    public static class NBT {
        public static final int TAG_END = 0;
        public static final int TAG_BYTE = 1;
        public static final int TAG_SHORT = 2;
        public static final int TAG_INT = 3;
        public static final int TAG_LONG = 4;
        public static final int TAG_FLOAT = 5;
        public static final int TAG_DOUBLE = 6;
        public static final int TAG_BYTE_ARRAY = 7;
        public static final int TAG_STRING = 8;
        public static final int TAG_LIST = 9;
        public static final int TAG_COMPOUND = 10;
        public static final int TAG_INT_ARRAY = 11;
        public static final int TAG_LONG_ARRAY = 12;
        public static final int TAG_ANY_NUMERIC = 99;
    }
    public static class BlockFlags {
        public static final int NOTIFY_NEIGHBORS = 1;
        public static final int SEND_TO_CLIENTS = 2;
        public static final int NO_RERENDER = 4;
        public static final int RERENDER_MAIN_THREAD = 8;
        public static final int NO_OBSERVERS = 16;
        public static final int DEFAULT = 3;
        public static final int DEFAULT_AND_RERENDER = 11;
    }
    public static class AiMutexBits {
        public static final int MOVE = 1;
        public static final int LOOK = 2;
        public static final int JUMP = 4;
    }
    public static class AttributeModifierOperation {
        public static final int ADD = 0;
        public static final int ADD_MULTIPLE = 1;
        public static final int MULTIPLY = 2;
    }
    public static class EntityFlags {
        public static final int BURNING = 0;
        public static final int SNEAKING = 1;
        public static final int SPRINTING = 3;
        public static final int INVISIBLE = 5;
        public static final int GLOWING = 6;
        public static final int ELYTRA_FLYING = 7;
    }
    public static class WorldEvents {
        public static final int DISPENSER_DISPENSE_SOUND = 1000;
        public static final int DISPENSER_FAIL_SOUND = 1001;
        public static final int DISPENSER_LAUNCH_SOUND = 1002;
        public static final int ENDEREYE_LAUNCH_SOUND = 1003;
        public static final int FIREWORK_SHOOT_SOUND = 1004;
        public static final int IRON_DOOR_OPEN_SOUND = 1005;
        public static final int WOODEN_DOOR_OPEN_SOUND = 1006;
        public static final int WOODEN_TRAPDOOR_OPEN_SOUND = 1007;
        public static final int FENCE_GATE_OPEN_SOUND = 1008;
        public static final int FIRE_EXTINGUISH_SOUND = 1009;
        public static final int PLAY_RECORD_SOUND = 1010;
        public static final int IRON_DOOR_CLOSE_SOUND = 1011;
        public static final int WOODEN_DOOR_CLOSE_SOUND = 1012;
        public static final int WOODEN_TRAPDOOR_CLOSE_SOUND = 1013;
        public static final int FENCE_GATE_CLOSE_SOUND = 1014;
        public static final int GHAST_WARN_SOUND = 1015;
        public static final int GHAST_SHOOT_SOUND = 1016;
        public static final int ENDERDRAGON_SHOOT_SOUND = 1017;
        public static final int BLAZE_SHOOT_SOUND = 1018;
        public static final int ZOMBIE_ATTACK_DOOR_WOOD_SOUND = 1019;
        public static final int ZOMBIE_ATTACK_DOOR_IRON_SOUND = 1020;
        public static final int ZOMBIE_BREAK_DOOR_WOOD_SOUND = 1021;
        public static final int WITHER_BREAK_BLOCK_SOUND = 1022;
        public static final int WITHER_BREAK_BLOCK = 1023;
        public static final int WITHER_SHOOT_SOUND = 1024;
        public static final int BAT_TAKEOFF_SOUND = 1025;
        public static final int ZOMBIE_INFECT_SOUND = 1026;
        public static final int ZOMBIE_VILLAGER_CONVERTED_SOUND = 1027;
        public static final int ANVIL_DESTROYED_SOUND = 1029;
        public static final int ANVIL_USE_SOUND = 1030;
        public static final int ANVIL_LAND_SOUND = 1031;
        public static final int PORTAL_TRAVEL_SOUND = 1032;
        public static final int CHORUS_FLOWER_GROW_SOUND = 1033;
        public static final int CHORUS_FLOWER_DEATH_SOUND = 1034;
        public static final int BREWING_STAND_BREW_SOUND = 1035;
        public static final int IRON_TRAPDOOR_CLOSE_SOUND = 1036;
        public static final int IRON_TRAPDOOR_OPEN_SOUND = 1037;
        public static final int DISPENSER_SMOKE = 2000;
        public static final int BREAK_BLOCK_EFFECTS = 2001;
        public static final int SPLASH_POTION_EFFECT = 2002;
        public static final int ENDER_EYE_SHATTER = 2003;
        public static final int MOB_SPAWNER_PARTICLES = 2004;
        public static final int BONEMEAL_PARTICLES = 2005;
        public static final int DRAGON_FIREBALL_HIT = 2006;
        public static final int LINGERING_POTION_EFFECT = 2007;
        public static final int GATEWAY_SPAWN_EFFECTS = 3000;
        public static final int ENDERMAN_GROWL_SOUND = 3001;
    }
}
