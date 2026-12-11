// Server tick script (-PserverTickScript=<this file> -PserverTickScriptFrom=200 -PautostopTicks=900): places every block of the mod namespaces below on a stone pad
// and right-clicks it as a fake player; "RPA:" lines in logs/latest.log report the result (a block that opens a menu shows the menu class).
var T = Java.type;
var BP = T("net.minecraft.core.BlockPos"), R = T("net.minecraft.core.registries.BuiltInRegistries"), RL = T("net.minecraft.resources.ResourceLocation");
var level = server.overworld();
if (typeof ST === "undefined") { ST = { step: 0, p: null, ids: null, i: 0 }; }
function rpa(s) { log.info("RPA: " + s); }
if (ST.step === 0) {
  var uuid = T("java.util.UUID"), GP = T("com.mojang.authlib.GameProfile");
  var prof = new GP(uuid.nameUUIDFromBytes(("OfflinePlayer:rpa").getBytes()), "rpa");
  var conn = new (T("net.minecraft.network.Connection"))(T("net.minecraft.network.protocol.PacketFlow").SERVERBOUND);
  var chan = new (T("io.netty.channel.embedded.EmbeddedChannel"))(conn);
  var P = new (T("net.minecraft.server.level.ServerPlayer"))(server, level, prof, T("net.minecraft.server.level.ClientInformation").createDefault());
  server.getConnection().getConnections().add(conn);
  T("net.neoforged.neoforge.network.registration.ChannelAttributes").getOrCreateAdHocChannels(conn).addAll(T("java.util.List").of(RL.parse("legacyconnector:handshake"), RL.parse("neoforge:advanced_open_screen"), RL.parse("legacyconnector:legacy")));
  server.getPlayerList().placeNewPlayer(conn, P, T("net.minecraft.server.network.CommonListenerCookie").createInitial(prof, false));
  ST.p = P; ST.chan = chan;
  P.setGameMode(T("net.minecraft.world.level.GameType").CREATIVE);
  ST.ids = [];
  R.BLOCK.keySet().forEach(function (k) { if (("" + k).indexOf("redpower") >= 0) ST.ids.push("" + k); });
  rpa("player joined, " + ST.ids.length + " blocks");
  ST.step = 1;
} else if (ST.step === 1 && ST.i < ST.ids.length) {
  var id = ST.ids[ST.i++];
  var P = ST.p;
  var pos = new BP(4 + (ST.i % 20) * 3, 150, 4);
  level.getChunk(pos);
  level.setBlock(pos, T("net.minecraft.world.level.block.Blocks").STONE.defaultBlockState(), 3);
  var up = pos.above();
  var b = R.BLOCK.get(RL.parse(id));
  level.setBlock(up, b.defaultBlockState(), 3);
  var hit = new (T("net.minecraft.world.phys.BlockHitResult"))(new (T("net.minecraft.world.phys.Vec3"))(up.getX() + 0.5, up.getY() + 0.5, up.getZ() + 0.5), T("net.minecraft.core.Direction").UP, up, false);
  P.teleportTo(up.getX() + 0.5, up.getY() + 2, up.getZ() + 3.5);
  try {
    var r = level.getBlockState(up).useWithoutItem(level, P, hit);
    var m = P.containerMenu;
    rpa(id + " -> " + r + " menu=" + (m === P.inventoryMenu ? "none" : m.getClass().getName()));
    if (m !== P.inventoryMenu) P.closeContainer();
  } catch (e) {
    var st = "";
    try { var sw = new (T("java.io.StringWriter"))(); (e.printStackTrace ? e : e.getCause ? e : e).printStackTrace(new (T("java.io.PrintWriter"))(sw)); st = ("" + sw).split("\n").slice(0, 14).join(" | "); } catch (e2) { st = "(no stack: " + e2 + ")"; }
    rpa(id + " THREW " + e + " :: " + st);
  }
} else if (ST.step === 1) { rpa("done"); ST.step = 2; }
