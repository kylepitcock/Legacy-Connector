// Server tick script for one run over ProjectE + Thaumcraft 4 (run with -PserverTickScript=<this file> -PserverTickScriptFrom=300):
//  A) #112: a fake player breaks leaves / tall grass / dead bush with the ProjectE matter shears (and vanilla shears for comparison),
//     reports whether the block dropped itself.
//  B) #75: golems with the cores fill..fish placed next to each other, ticked for 300 ticks; reports each golem's survival, position change and
//     the cores' own task state where visible. Errors the cores throw show in the log as Degraded/legacy_call warnings.
// Results: lines "SERVERSCRIPT: ..." in logs/latest.log.
var T = Java.type;
if (typeof ST === "undefined") {
  ST = { step: 0, out: [], lines: [], t0: 0 };
  var BP = T("net.minecraft.core.BlockPos"), R = T("net.minecraft.core.registries.BuiltInRegistries"), RL = T("net.minecraft.resources.ResourceLocation");
  var IS = T("net.minecraft.world.item.ItemStack"), Hand = T("net.minecraft.world.InteractionHand");
  var Hm = T("net.minecraft.world.level.levelgen.Heightmap$Types");
  var level = server.overworld();
  ST.level = level;
  ST.p = null;
  ST.log = function (s) { ST.lines.push(s); log.info("VB: " + s); };
}
function item(id) { var i = R.ITEM.get(RL.parse(id)); return i; }
function groundY(x, z) { return level.getHeight(Hm.WORLD_SURFACE, x, z); }
function golems() { var r = []; level.getAllEntities().forEach(function (e) { var t = ("" + e.getType()).toLowerCase(); if (t.indexOf("thaumcraft") >= 0 && t.indexOf("golem") >= 0) r.push(e); }); return r; }
function dropsAt(pos) { var r = []; level.getEntitiesOfClass(T("net.minecraft.world.entity.item.ItemEntity").class, new (T("net.minecraft.world.phys.AABB"))(pos).inflate(3)).forEach(function (e) { r.push("" + e.getItem()); }); return r; }

var steps = [];
// player
steps.push(function () {
  var Mod = T("net.minecraft.server.level.ServerPlayer");
  var uuid = T("java.util.UUID"), GP = T("com.mojang.authlib.GameProfile");
  var prof = new GP(uuid.nameUUIDFromBytes(("OfflinePlayer:vb").getBytes()), "vb");
  var conn = new (T("net.minecraft.network.Connection"))(T("net.minecraft.network.protocol.PacketFlow").SERVERBOUND);
  var chan = new (T("io.netty.channel.embedded.EmbeddedChannel"))(conn);
  var P = new Mod(server, level, prof, T("net.minecraft.server.level.ClientInformation").createDefault());
  server.getConnection().getConnections().add(conn);
  T("net.neoforged.neoforge.network.registration.ChannelAttributes").getOrCreateAdHocChannels(conn).addAll(T("java.util.List").of(RL.parse("legacyconnector:handshake")));
  server.getPlayerList().placeNewPlayer(conn, P, T("net.minecraft.server.network.CommonListenerCookie").createInitial(prof, false));
  ST.p = P; ST.chan = chan;
  P.setGameMode(T("net.minecraft.world.level.GameType").SURVIVAL);
  var y = groundY(0, 0);
  P.teleportTo(0.5, y + 1, 0.5);
  ST.base = y;
  var names = []; R.ITEM.keySet().forEach(function (k) { var s = "" + k; if (s.indexOf("projecte") >= 0 && s.toLowerCase().indexOf("shear") >= 0) names.push(s); });
  ST.shears = names; ST.log("projecte shears items: " + names.join(","));
  var cores = []; R.ITEM.keySet().forEach(function (k) { var s = "" + k; if (s.indexOf("itemgolemcore") >= 0) cores.push(s); });
  ST.cores = cores; ST.log("golem cores: " + cores.join(","));
});
// A) shears
var blocksToBreak = ["minecraft:oak_leaves", "minecraft:short_grass", "minecraft:dead_bush", "minecraft:vine"];
// the shear tests are generated lazily so the shears list is known
steps.push(function () {
  var ids = ST.shears.concat(["minecraft:shears"]);
  var extra = [];
  ids.forEach(function (id) {
    blocksToBreak.forEach(function (bid, i) {
      extra.push(function () {
        var p = ST.p, y = ST.base + 2, x = 4 + i * 2, z = 4;
        var pos = new BP(x, y, z);
        level.setBlock(pos.below(), T("net.minecraft.world.level.block.Blocks").GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(pos, R.BLOCK.get(RL.parse(bid)).defaultBlockState(), 3);
        p.setItemInHand(Hand.MAIN_HAND, new IS(item(id)));
        p.teleportTo(x + 0.5, y, z + 2.5);
        var ok = p.gameMode.destroyBlock(pos);
        ST.cur = { id: id + " on " + bid, pos: pos, ok: ok };
      });
      extra.push(function () {
        var c = ST.cur;
        ST.log("SHEARS " + c.id + ": destroyBlock=" + c.ok + " blockNow=" + level.getBlockState(c.pos).getBlock() + " drops=" + dropsAt(c.pos).join("|"));
        level.getEntitiesOfClass(T("net.minecraft.world.entity.item.ItemEntity").class, new (T("net.minecraft.world.phys.AABB"))(c.pos).inflate(3)).forEach(function (e) { e.discard(); });
      });
    });
  });
  Array.prototype.splice.apply(steps, [ST.step, 0].concat(extra));
});
// B) golems: one per core, 12 apart, with a chest of cobble, a logs column and a cow nearby for the specific cores
steps.push(function () {
  var p = ST.p; ST.golems = [];
  var coreIds = ST.cores.filter(function (s) { return true; });
  coreIds.forEach(function (cid, i) {
    var x = -40 + i * 8, z = 40, y = groundY(x, z);
    // flat pad
    for (var dx = -2; dx <= 2; dx++) for (var dz = -2; dz <= 2; dz++) { level.setBlock(new BP(x + dx, y - 1, z + dz), T("net.minecraft.world.level.block.Blocks").STONE.defaultBlockState(), 3); level.setBlock(new BP(x + dx, y, z + dz), T("net.minecraft.world.level.block.Blocks").AIR.defaultBlockState(), 3); }
    p.setItemInHand(Hand.MAIN_HAND, new IS(item("thaumcraft:itemgolemplacer_1")));
    p.teleportTo(x + 0.5, y, z + 3.5);
    var before = golems().length;
    var Hit = T("net.minecraft.world.phys.BlockHitResult"), V = T("net.minecraft.world.phys.Vec3"), Dir = T("net.minecraft.core.Direction");
    var st = p.getMainHandItem();
    p.gameMode.useItemOn(p, level, st, Hand.MAIN_HAND, new Hit(new V(x + 0.5, y, z + 0.5), Dir.UP, new BP(x, y - 1, z), false));
    var after = golems(); var g = null; after.forEach(function (e) { if (g == null && e.distanceToSqr(x + 0.5, y, z + 0.5) < 9) g = e; });
    if (g == null) { ST.log("GOLEM " + cid + ": no golem spawned (" + before + "->" + after.length + ")"); return; }
    var core = new IS(item(cid)); p.setItemInHand(Hand.MAIN_HAND, core);
    var r = p.interactOn(g, Hand.MAIN_HAND);
    ST.golems.push({ id: cid, g: g, x0: g.getX(), z0: g.getZ(), x: x, y: y, z: z, r: "" + r });
    // task material
    if (cid.indexOf("lumber") >= 0 || /_7$/.test(cid)) { for (var k = 0; k < 4; k++) level.setBlock(new BP(x + 3, y + k, z), T("net.minecraft.world.level.block.Blocks").OAK_LOG.defaultBlockState(), 3); }
    if (/_10$/.test(cid)) { for (var dx2 = 3; dx2 <= 6; dx2++) for (var dz2 = -2; dz2 <= 2; dz2++) level.setBlock(new BP(x + dx2, y - 1, z + dz2), T("net.minecraft.world.level.block.Blocks").WATER.defaultBlockState(), 3); }
  });
  ST.tg = 0;
});
steps.push(function () { ST.tg++; if (ST.tg < 300) { ST.step--; return; } });
steps.push(function () {
  ST.golems.forEach(function (o) {
    var g = o.g;
    ST.log("GOLEM " + o.id + ": interact=" + o.r + " alive=" + g.isAlive() + " moved=" + Math.sqrt(Math.pow(g.getX() - o.x0, 2) + Math.pow(g.getZ() - o.z0, 2)).toFixed(1) + " hand=" + (g.getMainHandItem ? g.getMainHandItem() : "?"));
  });
  ST.log("DONE");
});

if (ST.step < steps.length) {
  var st = steps[ST.step];
  ST.step++;
  try { st(); } catch (e) { ST.log("step " + (ST.step - 1) + " threw " + e); }
}
try { if (ST.chan) { var m; while ((m = ST.chan.readOutbound()) != null) { if (m instanceof T("net.minecraft.network.protocol.common.ClientboundKeepAlivePacket")) { try { ST.p.connection.handleKeepAlive(new (T("net.minecraft.network.protocol.common.ServerboundKeepAlivePacket"))(m.getId())); } catch (e) {} } } } } catch (e) {}
ST.lines.length > 0 && ST.step == steps.length ? ST.lines.join("\n") : "";
