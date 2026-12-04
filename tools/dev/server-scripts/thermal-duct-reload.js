// Thermal Dynamics ducts across a world reload (#303): the first run places energy cell -> 3 energy ducts -> redstone furnace and feeds the cell,
// the second run (same world) reports the grids and the furnace's energy, then breaks the middle duct. Also reports the furnace's NeoForge item handler (#383).
// run twice: ./gradlew runServerSubTest -PsubTestDir=<dir with the Thermal 1.20.1 jars> -PautostopTicks=200 -PserverTickScriptFrom=0 -PserverTickScript=<abs path>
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
  out("energy: cell=" + energy(0) + " furnace=" + energy(4));
  var items = lv().getCapability(Caps.ItemHandler.BLOCK, at(4), null);
  out("furnace item handler (no side): " + (items == null ? "null" : items.getSlots() + " slots"));
}
if (tick == 3) {
  server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "forceload add " + X + " " + Z + " " + X + " " + (Z + 5));
  lv().getChunk(X >> 4, Z >> 4);
}
if (tick == 10) {
  var second = lv().getBlockState(at(1)).getBlock() == block("thermal:energy_duct");
  out(second ? "RUN 2 (reloaded)" : "RUN 1 (placing)");
  if (!second) {
    lv().setBlock(at(0), block("thermal:energy_cell").defaultBlockState(), 3);
    lv().setBlock(at(4), block("thermal:machine_furnace").defaultBlockState(), 3);
    for (var i = 1; i < 4; i++) lv().setBlock(at(i), block("thermal:energy_duct").defaultBlockState(), 3);
  }
  globalThis_second = second;
}
if (tick == 20) {
  var s = lv().getCapability(Caps.EnergyStorage.BLOCK, at(0), null);
  out("fed cell: " + (s == null ? "no capability" : s.receiveEnergy(100000, false)));
  // energy pushed into the first duct's free end reaches the furnace through the grid
  var d = lv().getCapability(Caps.EnergyStorage.BLOCK, at(1), Java.type("net.minecraft.core.Direction").NORTH);
  out("fed duct: " + (d == null ? "no capability" : d.receiveEnergy(1000, false)));
}
if (tick == 25) rep();
if (tick == 80) rep();
if (tick == 90 && globalThis_second) {
  out("removing middle duct");
  try { lv().removeBlock(at(2), false); } catch (e) { out("remove failed " + e); }
}
if (tick == 110) rep();
