// Ars Magica 2 1.7.10 (#143): the server half of the ender boots flip. The mod predicts the flip on the client (Am2GravityFix keeps the server from toggling on its own jump) and sends ExProp command 4 (packet id 16); this feeds that packet to AMPacketProcessorServer and prints whether the flip arrives. Run: LIBS=lib bash tools/dev/run-server-script.sh <this file>.
var _out = function (s) { log.info("SERVERSCRIPT: " + s); };
if (tick == 0) {
  var sp = realPlayer("AM2B"); var lp = legacy(sp);
  var EP = T("am2.playerextensions.ExtendedProperties");
  var FPP = T("legacyconnector.v1_7_10.cpw.mods.fml.common.network.internal.FMLProxyPacket");
  var Side = T("legacyconnector.v1_7_10.cpw.mods.fml.relauncher.Side");
  var NHS = T("legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer");
  var EV = T("legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLNetworkEvent$ServerCustomPacketEvent");
  var Unpooled = T("io.netty.buffer.Unpooled");
  var buf = Unpooled.buffer(); buf.writeByte(16); buf.writeInt(4);
  var pk = new FPP(buf, "AM2"); pk.setTarget(Side.SERVER); pk.mcc$setHandler(new NHS(lp));
  var h = new NHS(lp);
  _out("flipped before " + EP.For(lp).getIsFlipped());
  try { new (T("am2.network.AMPacketProcessorServer"))().onServerPacketData(new EV(null, pk, h)); } catch (e) { _out("EXC " + e); e.printStackTrace(); }
  _out("SkillData " + T("am2.playerextensions.SkillData").For(lp)); _out("flipped after packet " + EP.For(lp).getIsFlipped());
}
