// Portal Gun (#128): a turret and a zombie in sight; does the turret find a target?
var lw = lworld(level);
var ET = T("portalgun.common.entity.EntityTurret");

var gy = level.getHeight(T("net.minecraft.world.level.levelgen.Heightmap$Types").MOTION_BLOCKING, 20, 20);
var t = new ET(lw, 20.5, gy, 20.5, 0.0, false, false, "PGB");
var ok = lw.spawnEntityInWorld(t);
var z = T("net.minecraft.world.entity.EntityType").CREEPER.create(level);
z.setPos(20.5, gy, 24.5);
z.setNoAi(true);
level.addFreshEntity(z);
G = { t: t, z: z };
"spawned " + ok + " gy=" + gy + " turret=" + t + " alive=" + t.isEntityAlive() + " type=" + t.getType();
