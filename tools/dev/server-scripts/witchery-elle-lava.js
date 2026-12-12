// Fire-immune mob pathing into lava (#107): a Witchery follower (Elle) spawned beside a 7x7 lava pool is told to move to its middle; the script logs where it
// gets to and whether the navigator found a path. Output lines start with ELLEPROBE. Run with -PserverTickScriptFrom=30 on a server with Witchery.
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var BP = Java.type("net.minecraft.core.BlockPos");
var Blocks = Java.type("net.minecraft.world.level.block.Blocks");
function out(s) { log.info("ELLEPROBE: " + s); }
if (tick == 30) {
  var lvl = server.overworld();
  lvl.getChunk(0, 0); lvl.getChunk(-1, 0); lvl.getChunk(0, -1); lvl.getChunk(-1, -1);
  var base = 200;
  for (var x = -10; x <= 10; x++) for (var z = -10; z <= 10; z++) {
    lvl.setBlock(new BP(x, base, z), Blocks.STONE.defaultBlockState(), 3);
    for (var y = 1; y <= 4; y++) lvl.setBlock(new BP(x, base + y, z), Blocks.AIR.defaultBlockState(), 3);
    if (x >= 0 && x <= 6 && z >= 0 && z <= 6) {
      lvl.setBlock(new BP(x, base, z), Blocks.STONE.defaultBlockState(), 3);
      lvl.setBlock(new BP(x, base + 1, z), Blocks.LAVA.defaultBlockState(), 3);
    }
  }
  var type = null;
  R.ENTITY_TYPE.entrySet().forEach(function (e) { var id = "" + e.getKey().location(); if (id.indexOf("follower") >= 0) { type = e.getValue(); out("type " + id); } });
  if (type == null) { out("no follower type"); } else {
    var ent = type.create(lvl);
    ent.setPos(-3.5, base + 1, 3.5);
    lvl.addFreshEntity(ent);
    egid = ent.getUUID();
    out("spawned immuneToFire=" + ent.fireImmune() + " class " + ent.getClass().getName());
    var ok = ent.getNavigation().moveTo(3.5, base + 1, 3.5, 1.0);
    out("moveTo accepted " + ok + " path " + ent.getNavigation().getPath());
  }
}
if (tick > 30 && tick <= 230 && tick % 20 == 0 && typeof egid !== 'undefined') {
  var lvl = server.overworld();
  var e = lvl.getEntity(egid);
  if (e == null) out("tick " + tick + " entity gone");
  else out("tick " + tick + " pos " + e.getX().toFixed(2) + "," + e.getY().toFixed(2) + "," + e.getZ().toFixed(2) + " health " + e.getHealth() + " navDone " + e.getNavigation().isDone() + " onFire " + e.isOnFire());
}
