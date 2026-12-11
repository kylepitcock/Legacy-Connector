// Server tick script for one run over ProjectE + Thaumcraft 4 (-PserverTickScript=<this file> -PserverTickScriptFrom=300 -PautostopTicks=1800).
// The file is evaluated once per tick, so the step list is rebuilt every tick and only ST (kept between ticks) holds state.
//  A) #112: a fake player breaks leaves / short grass / dead bush / vine with the ProjectE matter shears (and vanilla shears for comparison)
//     and reports whether the block dropped itself.
//  B) #75: one golem per core (fill ... fish), each on its own pad, ticked for 300 ticks; reports alive/moved. Errors thrown by the cores show in
//     the log as Degraded / legacy_call warnings.
// Results: "VB:" lines in logs/latest.log.
var T = Java.type;
var BP = T("net.minecraft.core.BlockPos"), R = T("net.minecraft.core.registries.BuiltInRegistries"), RL = T("net.minecraft.resources.ResourceLocation");
var IS = T("net.minecraft.world.item.ItemStack"), Hand = T("net.minecraft.world.InteractionHand");
var Hm = T("net.minecraft.world.level.levelgen.Heightmap$Types");
var BL = T("net.minecraft.world.level.block.Blocks");
var AABB = T("net.minecraft.world.phys.AABB"), ItemEntity = T("net.minecraft.world.entity.item.ItemEntity");
var level = server.overworld();
if (typeof ST === "undefined") { ST = { step: 0, p: null, chan: null, golems: [], tg: 0 }; }
function vb(s) { log.info("VB: " + s); }
function item(id) { return R.ITEM.get(RL.parse(id)); }
function groundY(x, z) { return level.getHeight(Hm.WORLD_SURFACE, x, z); }
function golems() { var r = []; level.getAllEntities().forEach(function (e) { var t = ("" + e.getType()).toLowerCase(); if (t.indexOf("thaumcraft") >= 0 && t.indexOf("golem") >= 0) r.push(e); }); return r; }
function itemsAt(pos) { var r = []; level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).forEach(function (e) { r.push("" + e.getItem()); }); return r; }
function clearItems(pos) { level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).forEach(function (e) { e.discard(); }); }

var steps = [];
steps.push(function () {
  var uuid = T("java.util.UUID"), GP = T("com.mojang.authlib.GameProfile");
  var prof = new GP(uuid.nameUUIDFromBytes(("OfflinePlayer:vb").getBytes()), "vb");
  var conn = new (T("net.minecraft.network.Connection"))(T("net.minecraft.network.protocol.PacketFlow").SERVERBOUND);
  var chan = new (T("io.netty.channel.embedded.EmbeddedChannel"))(conn);
  var P = new (T("net.minecraft.server.level.ServerPlayer"))(server, level, prof, T("net.minecraft.server.level.ClientInformation").createDefault());
  server.getConnection().getConnections().add(conn);
  T("net.neoforged.neoforge.network.registration.ChannelAttributes").getOrCreateAdHocChannels(conn).addAll(T("java.util.List").of(RL.parse("legacyconnector:handshake")));
  server.getPlayerList().placeNewPlayer(conn, P, T("net.minecraft.server.network.CommonListenerCookie").createInitial(prof, false));
  ST.p = P; ST.chan = chan;
  P.setGameMode(T("net.minecraft.world.level.GameType").SURVIVAL);
  ST.base = groundY(0, 0);
  P.teleportTo(0.5, ST.base + 1, 0.5);
  vb("player joined, ground y=" + ST.base);
});
var blocksToBreak = ["minecraft:oak_leaves", "minecraft:short_grass", "minecraft:dead_bush", "minecraft:vine"];
["projecte:item.pe_dm_shears", "projecte:item.pe_rm_shears", "minecraft:shears"].forEach(function (id) {
  blocksToBreak.forEach(function (bid, i) {
    steps.push(function () {
      var p = ST.p, y = ST.base + 2, x = 4 + i * 2, z = 4;
      var pos = new BP(x, y, z);
      level.setBlock(pos.below(), BL.GRASS_BLOCK.defaultBlockState(), 3);
      level.setBlock(pos, R.BLOCK.get(RL.parse(bid)).defaultBlockState(), 3);
      p.setItemInHand(Hand.MAIN_HAND, new IS(item(id)));
      p.teleportTo(x + 0.5, y, z + 2.5);
      var ok = p.gameMode.destroyBlock(pos);
      ST.cur = { id: id + " on " + bid, pos: pos, ok: ok };
    });
    steps.push(function () {
      var c = ST.cur;
      vb("SHEARS " + c.id + ": destroyBlock=" + c.ok + " blockNow=" + level.getBlockState(c.pos).getBlock() + " drops=" + itemsAt(c.pos).join("|"));
      clearItems(c.pos);
    });
  });
});
var CORES = ["", "_1", "_2", "_3", "_4", "_5", "_6", "_7", "_8", "_9", "_10", "_11", "_100"].map(function (x) { return "thaumcraft:itemgolemcore" + x; });
CORES.forEach(function (cid, i) {
  var x = -40 + i * 8, z = 40;
  steps.push(function () {
    var p = ST.p, y = groundY(x, z);
    for (var dx = -2; dx <= 2; dx++) for (var dz = -2; dz <= 2; dz++) { level.setBlock(new BP(x + dx, y - 1, z + dz), BL.STONE.defaultBlockState(), 3); level.setBlock(new BP(x + dx, y, z + dz), BL.AIR.defaultBlockState(), 3); }
    p.setItemInHand(Hand.MAIN_HAND, new IS(item("thaumcraft:itemgolemplacer_1")));
    p.teleportTo(x + 0.5, y, z + 3.5);
    var Hit = T("net.minecraft.world.phys.BlockHitResult"), V = T("net.minecraft.world.phys.Vec3"), Dir = T("net.minecraft.core.Direction");
    var r = p.gameMode.useItemOn(p, level, p.getMainHandItem(), Hand.MAIN_HAND, new Hit(new V(x + 0.5, y, z + 0.5), Dir.UP, new BP(x, y - 1, z), false));
    ST["pad" + i] = { x: x, y: y, z: z, place: "" + r };
    if (/_7$/.test(cid)) { for (var k = 0; k < 4; k++) level.setBlock(new BP(x + 3, y + k, z), BL.OAK_LOG.defaultBlockState(), 3); }
    if (/_10$/.test(cid)) { for (var dx2 = 3; dx2 <= 6; dx2++) for (var dz2 = -2; dz2 <= 2; dz2++) level.setBlock(new BP(x + dx2, y - 1, z + dz2), BL.WATER.defaultBlockState(), 3); }
  });
  steps.push(function () {
    var p = ST.p, pad = ST["pad" + i], g = null;
    golems().forEach(function (e) { if (g == null && e.distanceToSqr(pad.x + 0.5, pad.y, pad.z + 0.5) < 9) g = e; });
    if (g == null) { vb("GOLEM " + cid + ": no golem spawned, placer=" + pad.place); return; }
    p.setItemInHand(Hand.MAIN_HAND, new IS(item(cid)));
    var r = p.interactOn(g, Hand.MAIN_HAND);
    ST.golems.push({ id: cid, g: g, x0: g.getX(), z0: g.getZ(), r: "" + r });
  });
});
steps.push(function () { if (++ST.tg < 300) ST.step--; });
steps.push(function () {
  ST.golems.forEach(function (o) {
    var g = o.g;
    vb("GOLEM " + o.id + ": interact=" + o.r + " alive=" + g.isAlive() + " moved=" + Math.sqrt(Math.pow(g.getX() - o.x0, 2) + Math.pow(g.getZ() - o.z0, 2)).toFixed(1));
  });
  vb("DONE");
});

if (ST.step < steps.length) {
  var cur = ST.step++;
  try { steps[cur](); } catch (e) { vb("step " + cur + " threw " + e); }
}
try { if (ST.chan) { var m; while ((m = ST.chan.readOutbound()) != null) { if (m instanceof T("net.minecraft.network.protocol.common.ClientboundKeepAlivePacket")) { try { ST.p.connection.handleKeepAlive(new (T("net.minecraft.network.protocol.common.ServerboundKeepAlivePacket"))(m.getId())); } catch (e) {} } } } } catch (e) {}
"";
