// AVP mob AI probe (#337): a facehugger and a xenomorph spawned next to each other; logs for 400 ticks whether the facehugger rides or targets the
// xenomorph (the original selector keeps parasites off aliens), and a facehugger next to a zombie for comparison. Output lines start with AVPPROBE.
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var BP = Java.type("net.minecraft.core.BlockPos");
var Blocks = Java.type("net.minecraft.world.level.block.Blocks");
function out(s) { log.info("AVPPROBE: " + s); }
function find(part) { var r = null; R.ENTITY_TYPE.entrySet().forEach(function (e) { var id = "" + e.getKey().location(); if (r == null && id.indexOf(part) >= 0) r = e.getValue(); }); return r; }
if (tick == 30) {
  var lvl = server.overworld();
  lvl.getChunk(0, 0); lvl.getChunk(-1, 0); lvl.getChunk(0, -1); lvl.getChunk(-1, -1);
  var base = 200;
  for (var x = -12; x <= 12; x++) for (var z = -12; z <= 12; z++) {
    lvl.setBlock(new BP(x, base, z), Blocks.STONE.defaultBlockState(), 3);
    for (var y = 1; y <= 5; y++) lvl.setBlock(new BP(x, base + y, z), Blocks.AIR.defaultBlockState(), 3);
  }
  var ids = [];
  R.ENTITY_TYPE.entrySet().forEach(function (e) { var id = "" + e.getKey().location(); if (id.indexOf("avp:") == 0 || id.indexOf("alien") >= 0) ids.push(id); });
  out("TYPES " + ids.join(","));
  var hugger = find("facehugger"), drone = find("drone"), zombie = find("minecraft:zombie");
  gents = {};
  function spawn(name, type, x, z) {
    if (type == null) { out("no type for " + name); return; }
    var ent = type.create(lvl); ent.setPos(x, base + 1, z); lvl.addFreshEntity(ent); gents[name] = ent.getUUID(); out("spawned " + name + " " + R.ENTITY_TYPE.getKey(type));
  }
  spawn("hugger1", hugger, -6.5, 0.5); spawn("drone", drone, -4.5, 0.5);
  spawn("hugger2", hugger, 6.5, 0.5); spawn("zombie", Java.type("net.minecraft.world.entity.EntityType").ZOMBIE, 4.5, 0.5);
}
if (tick > 30 && tick <= 430 && tick % 40 == 0 && typeof gents !== 'undefined') {
  var lvl = server.overworld();
  for (var k in gents) {
    var e = lvl.getEntity(gents[k]);
    if (e == null) { out("tick " + tick + " " + k + " gone"); continue; }
    var tgt = null; try { tgt = e.getTarget ? e.getTarget() : null; } catch (err) {}
    out("tick " + tick + " " + k + " pos " + e.getX().toFixed(1) + "," + e.getZ().toFixed(1) + " hp " + (e.getHealth ? e.getHealth() : "?") + " vehicle " + e.getVehicle() + " passengers " + e.getPassengers().size() + " target " + tgt);
  }
}
