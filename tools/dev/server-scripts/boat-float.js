// Boat float probe (#233, IC2 Classic 1.12.2): builds a stone-bottomed pool two blocks deep high in the sky, spawns each entity type whose id
// contains "boat" (plus the vanilla oak boat) in it and logs its height over time. Output lines start with BOATPROBE.
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var BP = Java.type("net.minecraft.core.BlockPos");
var Blocks = Java.type("net.minecraft.world.level.block.Blocks");
function out(s) { log.info("BOATPROBE: " + s); }
var types = [];
if (tick == 30) {
  var lvl = server.overworld();
  lvl.getChunk(0, 0); lvl.getChunk(2, 0); lvl.getChunk(-2, 0);
  R.ENTITY_TYPE.entrySet().forEach(function (e) {
    var id = "" + e.getKey().location();
    if (id.indexOf("boat") >= 0 && id.indexOf("chest") < 0 && (id.indexOf("ic2") == 0 || id == "minecraft:oak_boat")) types.push(e.getValue());
  });
  gtypes = types;
  out("TYPES " + types.map(function (t) { return "" + R.ENTITY_TYPE.getKey(t); }).join(","));
  var base = 200;
  for (var i = 0; i < types.length; i++) {
    var cx = i * 8;
    for (var x = -3; x <= 3; x++) for (var z = -3; z <= 3; z++) {
      lvl.setBlock(new BP(cx + x, base, z), Blocks.STONE.defaultBlockState(), 3);
      lvl.setBlock(new BP(cx + x, base + 1, z), Blocks.WATER.defaultBlockState(), 3);
      lvl.setBlock(new BP(cx + x, base + 2, z), Blocks.WATER.defaultBlockState(), 3);
    }
    var ent = types[i].create(lvl);
    if (ent == null) { out("create failed " + R.ENTITY_TYPE.getKey(types[i])); continue; }
    ent.setPos(cx + 0.5, base + 3.2, 0.5);
    lvl.addFreshEntity(ent);
    out("spawned " + R.ENTITY_TYPE.getKey(types[i]) + " at " + ent.getY());
  }
}
if (tick == 60 || tick == 100 || tick == 150) {
  var lvl = server.overworld();
  var ts = (typeof gtypes === 'undefined') ? [] : gtypes;
  for (var i = 0; i < ts.length; i++) {
    var l = lvl.getEntities(ts[i], new (Java.type("net.minecraft.world.phys.AABB"))(i * 8 - 3, 190, -3, i * 8 + 4, 215, 4), function (e) { return true; });
    l.forEach(function (e) { out("tick " + tick + " " + R.ENTITY_TYPE.getKey(e.getType()) + " y=" + e.getY() + " minY=" + e.getBoundingBox().minY + " maxY=" + e.getBoundingBox().maxY + " h=" + e.getBbHeight()); });
  }
}
