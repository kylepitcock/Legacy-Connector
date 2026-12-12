// Sync 7.1.0 (1.12.2, #501): treadmill + shell constructor in survival. Places a constructor and a treadmill next to it, puts a pig on the
// treadmill (spawn egg use or direct spawn), ticks and prints latch / power / construction progress.
function out(s) { log.info("SERVERSCRIPT: " + s); }
var MODE = typeof SYNC_MODE == "undefined" ? "egg" : SYNC_MODE; // "egg" (spawn egg right-click) or "lead" (a leashed pig)
var BR = T("net.minecraft.core.registries.BuiltInRegistries");
var RL = T("net.minecraft.resources.ResourceLocation");
if (tick == 0) {
  var level = server.overworld();
  level.getChunk(0, 0); level.getChunk(1, 0);
  var names = [];
  BR.ITEM.keySet().forEach(function (k) { if (k.getNamespace() == "sync") names.push(k.getPath()); });
  out("sync items: " + names.join(","));
  var Blocks = T("net.minecraft.world.level.block.Blocks");
  for (var x = 2; x <= 14; x++) for (var z = 2; z <= 14; z++) { level.setBlock(bp(x, 100, z), Blocks.STONE.defaultBlockState(), 2); for (var y = 101; y < 106; y++) level.setBlock(bp(x, y, z), Blocks.AIR.defaultBlockState(), 2); }
  var sp = realPlayer("SyncP");
  sp.setGameMode(T("net.minecraft.world.level.GameType").SURVIVAL);
  sp.teleportTo(level, 8.5, 101, 12.5, 0, 0);
  for (var cx = -1; cx <= 1; cx++) for (var cz = -1; cz <= 1; cz++) level.setChunkForced(cx, cz, true);
  G = { level: level, sp: sp, n: 0 };
  var r1 = placeItem(sp, level, byName("sync:item_shell_constructor"), 8, 100, 8);
  out("constructor placed: " + r1 + " block=" + level.getBlockState(bp(8, 101, 8)));
  var r2 = placeItem(sp, level, byName("sync:item_treadmill"), 9, 100, 8);
  out("treadmill placed: " + r2 + " block=" + level.getBlockState(bp(9, 101, 8)) + " / " + level.getBlockState(bp(9, 101, 9)) + " / " + level.getBlockState(bp(11, 101, 8)) + " / " + level.getBlockState(bp(10, 101, 7)));
}
function tiles() {
  var res = {};
  var lv = G.level;
  for (var x = 7; x <= 12; x++) for (var z = 6; z <= 10; z++) for (var y = 101; y <= 102; y++) {
    var be = lv.getBlockEntity(bp(x, y, z));
    if (be != null && be.legacy) res[x + "," + y + "," + z] = be.legacy();
  }
  return res;
}
if (tick == 3) {
  G.tl = tiles();
  for (var k in G.tl) out("tile " + k + " " + G.tl[k].getClass().getSimpleName());
  // spawn a pig on the treadmill
  var tm = null, tmk = null;
  for (var k in G.tl) if (("" + G.tl[k].getClass().getSimpleName()) == "TileEntityTreadmill") { out("treadmill " + k + " back=" + G.tl[k].back + " face=" + G.tl[k].face); }
  if (MODE == "lead") {
    var pig = T("net.minecraft.world.entity.EntityType").PIG.create(G.level);
    pig.setPos(9.5, 101.0, 11.0);
    G.level.addFreshEntity(pig);
    pig.setLeashedTo(G.sp, true);
    out("pig leashed to player: " + pig.isLeashed() + " holder=" + pig.getLeashHolder());
    var Hand = T("net.minecraft.world.InteractionHand"); var BHR = T("net.minecraft.world.phys.BlockHitResult"); var Vec3 = T("net.minecraft.world.phys.Vec3"); var Dir = T("net.minecraft.core.Direction");
    G.sp.setItemInHand(Hand.MAIN_HAND, T("net.minecraft.world.item.ItemStack").EMPTY);
    var hit = new BHR(new Vec3(9.5, 102, 8.5), Dir.UP, bp(9, 101, 8), false);
    var r = G.sp.gameMode.useItemOn(G.sp, G.level, T("net.minecraft.world.item.ItemStack").EMPTY, Hand.MAIN_HAND, hit);
    var lat = null; for (var k in G.tl) if (G.tl[k].getClass().getSimpleName() == "TileEntityTreadmill" && !G.tl[k].back) lat = G.tl[k].latchedEnt;
    out("lead use result " + r + " latched=" + lat);
  } else {
  // 1) right-click the treadmill with a pig spawn egg (creative)
  var egg = byName("minecraft:pig_spawn_egg");
  var stk = T("org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122").fromModern(egg);
  var it = stk.getItem();
  out("egg legacy item class " + it.getClass().getName() + " isMonsterPlacer=" + (it instanceof T("legacyconnector.v1_12_2.net.minecraft.item.ItemMonsterPlacer")));
  try { out("getNamedIdFrom=" + T("legacyconnector.v1_12_2.net.minecraft.item.ItemMonsterPlacer").getNamedIdFrom(stk)); } catch (e) { out("getNamedIdFrom EXC " + e); }
  G.sp.setGameMode(T("net.minecraft.world.level.GameType").CREATIVE);
  var rr = placeItem(G.sp, G.level, egg, 9, 101, 8);
  out("egg use result " + rr + " latched=" + G.tm0 + " tmLatched=" + (function () { for (var k in G.tl) if (G.tl[k].getClass().getSimpleName() == "TileEntityTreadmill" && !G.tl[k].back) return G.tl[k].latchedEnt; })());
  G.sp.setGameMode(T("net.minecraft.world.level.GameType").SURVIVAL);
  }
  for (var k in G.tl) if (G.tl[k].getClass().getSimpleName() == "TileEntityTreadmill") { if (!G.tl[k].back) G.tm = G.tl[k]; G.tm2 = G.tl[k]; }
  G.pig = { position: function () { return G.tm.latchedEnt == null ? "none" : G.tm.latchedEnt.posX + "," + G.tm.latchedEnt.posY + "," + G.tm.latchedEnt.posZ; } };
  for (var k in G.tl) if (G.tl[k].getClass().getSimpleName() == "TileEntityShellConstructor" && !G.tl[k].top) G.sc = G.tl[k];
  out("constructor playerName=" + (G.sc ? G.sc.playerName : "none"));
}
if (tick == 10 && G.tm && false) {
  var lw = G.tm.getWorld();
  var Ent = T("me.ichun.mods.sync.common.tileentity.TileEntityTreadmill");
  var wp = T("org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122").wrap(G.pig);
  out("valid=" + Ent.isEntityValidForTreadmill(wp) + " wrapClass=" + wp.getClass().getName() + " isLiving=" + (wp instanceof T("legacyconnector.v1_12_2.net.minecraft.entity.EntityLiving")));
  var AABB = T("legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB");
  var l = lw.getEntitiesWithinAABB(T("legacyconnector.v1_12_2.net.minecraft.entity.EntityLiving").class, new AABB(9.0, 100.0, 7.0, 12.0, 104.0, 11.0));
  out("entities in box " + l.size());
  out("midcoords x=" + G.tm.getMidCoord(0) + " z=" + G.tm.getMidCoord(2) + " resync=" + G.tm.resync + " latchedEntId=" + G.tm.latchedEntId + " world remote=" + lw.isRemote);
}
if (tick == 8 && G.sc) {
  // the player steps into the open constructor (survival): right-click it with an empty hand
  var Hand = T("net.minecraft.world.InteractionHand"); var BHR = T("net.minecraft.world.phys.BlockHitResult"); var Vec3 = T("net.minecraft.world.phys.Vec3"); var Dir = T("net.minecraft.core.Direction");
  G.sp.setItemInHand(Hand.MAIN_HAND, T("net.minecraft.world.item.ItemStack").EMPTY);
  G.sp.setPos(8.5, 101, 11.5);
  var hit = new BHR(new Vec3(8.5, 101.5, 8.9), Dir.SOUTH, bp(8, 101, 8), false);
  var res = G.sp.gameMode.useItemOn(G.sp, G.level, T("net.minecraft.world.item.ItemStack").EMPTY, Hand.MAIN_HAND, hit);
  out("constructor right-click -> " + res + " playerName=" + G.sc.playerName + " doorOpen=" + G.sc.doorOpen);
}
if (tick > 3 && tick % 20 == 0 && G.tm) {
  G.n++;
  out("t" + tick + " pig pos " + G.pig.position() + " latched=" + G.tm.latchedEnt + " back.latched=" + (G.tm2 ? G.tm2.latchedEnt : "-") + " tmPower=" + G.tm.powerOutput() + " | constructor powerAmount=" + (G.sc ? G.sc.powerAmount() : "?") + " isPowered=" + (G.sc ? G.sc.isPowered() : "?") + " progress=" + (G.sc ? G.sc.constructionProgress : "?"));
}

if (tick == 100 && G.sc) {
  var be = G.level.getBlockEntity(bp(8, 101, 8));
  var tag = be.getUpdateTag(G.level.registryAccess());
  out("modern update tag " + tag);
  var pk = be.getUpdatePacket();
  out("update packet " + pk + (pk != null ? " tag=" + pk.getTag() : ""));
  var le = be.legacy();
  var lp2 = le.getUpdatePacket();
  out("legacy getUpdatePacket " + lp2 + " legacy getUpdateTag " + le.getUpdateTag());
}

// what the client would be told: the block entity packets sent to the (embedded) player's connection
if (tick > 9 && G.sc && tick % 10 == 0) {
  var ch = G.sp.connection.getConnection().channel();
  var pk, cnt = {};
  while ((pk = ch.readOutbound()) != null) {
    var nm = "" + pk.getClass().getSimpleName();
    cnt[nm] = (cnt[nm] || 0) + 1;
    if (nm == "ClientboundBlockEntityDataPacket") {
      var pos = pk.getPos();
      if (pos.getY() == 101) out("BE packet " + pos + " for tile at tick " + tick + " tag=" + pk.getTag());
    }
  }
  var keys = []; for (var k in cnt) keys.push(k + "x" + cnt[k]);

}
