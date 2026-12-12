// Portal Gun (#128): place each ItemMulti subtype, break it as a player, count the item entities that appear.
var PG = T("portalgun.common.PortalGun");
var LIS = T("legacyconnector.v1_7_10.net.minecraft.item.ItemStack");
var level = server.overworld();
server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "forceload add 0 0 32 32");
var sp = realPlayer("PGB");
var out = [];
for (var meta = 0; meta <= 13; meta++) {
  var x = 4 + meta * 2, z = 4;
  var y = level.getHeight(T("net.minecraft.world.level.levelgen.Heightmap$Types").MOTION_BLOCKING, x, z);
  try {
    var st = modern(new LIS(PG.itemMulti, 1, meta));
    var r = placeItem(sp, level, st, x, y - 1, z);
    var pos = bp(x, y, z);
    var placed = level.getBlockState(pos);
    var AABB = T("net.minecraft.world.phys.AABB");
    var before = level.getEntitiesOfClass(Java.type("net.minecraft.world.entity.item.ItemEntity").class, new AABB(x - 3, y - 3, z - 3, x + 4, y + 4, z + 4)).size();
    sp.gameMode.destroyBlock(pos);
    var items = level.getEntitiesOfClass(Java.type("net.minecraft.world.entity.item.ItemEntity").class, new AABB(x - 3, y - 3, z - 3, x + 4, y + 4, z + 4));
    var names = [];
    for (var i = 0; i < items.size(); i++) names.push(items.get(i).getItem().toString());
    out.push("meta " + meta + " place=" + r + " block=" + placed + " items " + before + "->" + items.size() + " " + names.join(","));
  } catch (e) { out.push("meta " + meta + " EXC " + e); }
}
out.join("\n");
