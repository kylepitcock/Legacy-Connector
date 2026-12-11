// Thermal Dynamics energy flow (#303): stirling dynamo (burning coal) -> 3 energy ducts -> redstone furnace; reports the furnace's RF
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var BP = Java.type("net.minecraft.core.BlockPos");
var RL = Java.type("net.minecraft.resources.ResourceLocation");
var Caps = Java.type("net.neoforged.neoforge.capabilities.Capabilities");
var X = 8, Z = 8, Y = 150;
function lv() { return server.overworld(); }
function out(s) { log.info("SERVERSCRIPT: " + s); }
function at(i) { return new BP(X, Y, Z + i); }
function block(id) { return R.BLOCK.get(RL.parse(id)); }
function energy(i) {
  var s = lv().getCapability(Caps.EnergyStorage.BLOCK, at(i), null);
  return s == null ? "no capability" : s.getEnergyStored();
}
function rep() {
  for (var i = 1; i < 4; i++) {
    var be = lv().getBlockEntity(at(i));
    var msg = "DUCT " + i + " be=" + (be == null ? "null" : be.getClass().getSimpleName());
    try { var g = be.getGrid(); msg += " grid=" + (g == null ? "null" : g.getClass().getSimpleName() + " nodes=" + g.getNodes().size()); } catch (e) { msg += " ERR " + e; }
    out(msg);
  }
  var Dir = Java.type("net.minecraft.core.Direction");
  for (var k = 1; k < 4; k += 2) {
    try {
      var be = lv().getBlockEntity(at(k)); var f = be.getClass().getSuperclass().getDeclaredField("connections"); f.setAccessible(true);
      out("duct " + k + " connections " + java.util.Arrays.toString(f.get(be)));
    } catch (e) { out("connections ERR " + e); }
  }
  var cN = lv().getCapability(Caps.EnergyStorage.BLOCK, at(4), Dir.NORTH); var cS = lv().getCapability(Caps.EnergyStorage.BLOCK, at(0), Dir.SOUTH);
  out("furnace NORTH cap " + (cN == null ? "null" : cN.getClass().getName() + " canReceive=" + cN.canReceive()) + "; dynamo SOUTH cap " + (cS == null ? "null" : cS.getClass().getName() + " canExtract=" + cS.canExtract()));
  var dN = lv().getCapability(Caps.EnergyStorage.BLOCK, at(1), Dir.NORTH); var dS = lv().getCapability(Caps.EnergyStorage.BLOCK, at(3), Dir.SOUTH);
  out("duct1 NORTH cap " + (dN == null ? "null" : dN.getClass().getName()) + "; duct3 SOUTH cap " + (dS == null ? "null" : dS.getClass().getName()));
  try {
    var FC = Java.type("legacyconnector.v1_20_1.net.minecraftforge.common.capabilities.ForgeCapabilities");
    var d1 = lv().getBlockEntity(at(1));
    var lo = d1.getCapability(FC.ENERGY, Dir.NORTH);
    out("legacy duct1.getCapability(ENERGY, NORTH) present=" + lo.isPresent());
    var g = d1.getGrid(); var lg = g.getCapability(FC.ENERGY); out("grid cap present=" + lg.isPresent() + " helper=" + (Java.type("cofh.thermal.lib.util.ThermalEnergyHelper").getBaseEnergySystem() == FC.ENERGY));
    var att = d1.getClass().getSuperclass().getDeclaredField("attachments"); att.setAccessible(true); out("attachment N " + att.get(d1)[Dir.NORTH.ordinal()]);
  } catch (e) { out("legacy probe ERR " + e); }
  out("energy: cell=" + energy(0) + " furnace=" + energy(4));
  var items = lv().getCapability(Caps.ItemHandler.BLOCK, at(4), null);
  out("furnace item handler (no side): " + (items == null ? "null" : items.getSlots() + " slots"));
}

var IS = Java.type("net.minecraft.world.item.ItemStack");
if (tick == 3) {
  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "forceload add " + X + " " + Z + " " + X + " " + (Z + 5));
  lv().getChunk(X >> 4, Z >> 4);
}
if (tick == 10) {
  var ds = block("thermal:dynamo_stirling").defaultBlockState();
  ds.getProperties().forEach(function (pr) { if (pr.getName() == "facing") ds = ds.setValue(pr, Java.type("net.minecraft.core.Direction").SOUTH); });
  out("dynamo state " + ds);
  lv().setBlock(at(0), ds, 3);
  lv().setBlock(at(4), block("thermal:machine_furnace").defaultBlockState(), 3);
  for (var i = 1; i < 4; i++) lv().setBlock(at(i), block("thermal:energy_duct").defaultBlockState(), 3);
}
if (tick == 15) {
  var h = lv().getCapability(Caps.ItemHandler.BLOCK, at(0), null);
  out("dynamo item handler: " + (h == null ? "null" : h.getSlots() + " slots"));
  if (h != null) out("insert coal -> remainder " + h.insertItem(0, new IS(R.ITEM.get(RL.parse("minecraft:coal")), 16), false));
}
if (tick % 100 == 0 && tick >= 20) {
  rep();
}
