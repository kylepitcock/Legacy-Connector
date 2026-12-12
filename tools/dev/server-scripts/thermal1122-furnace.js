// Thermal Expansion 1.12.2 Redstone Furnace table (#293): does the manager hold the host game's smelting recipes (kelp, raw iron, deepslate ores...)?
// run: ./gradlew runServerSubTest -PsubTestDir=<dir with mods/1.12.2 Thermal set> -PselfTests=false -PautostopTicks=100 -PserverTickScriptFrom=50 -PserverTickScript=<abs path>
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var RL = Java.type("net.minecraft.resources.ResourceLocation");
var MS = Java.type("net.minecraft.world.item.ItemStack");
var St = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122");
function out(s) { log.info("SERVERSCRIPT: " + s); }
if (tick == 0) {
  var FM = Java.type("cofh.thermalexpansion.util.managers.machine.FurnaceManager");
  var FR = Java.type("legacyconnector.v1_12_2.net.minecraft.item.crafting.FurnaceRecipes");
  out("vanilla list size " + FR.instance().getSmeltingList().size());
  ["minecraft:kelp", "minecraft:raw_iron", "minecraft:iron_ore", "minecraft:deepslate_iron_ore", "minecraft:oak_log", "minecraft:sand", "minecraft:cobblestone", "minecraft:porkchop", "minecraft:potato"].forEach(function (id) {
    try {
      var it = R.ITEM.get(RL.parse(id));
      var ls = St.fromModern(new MS(it));
      out(id + " manager.recipeExists=" + FM.recipeExists(ls, false) + " smeltingResult=" + FR.instance().getSmeltingResult(ls));
    } catch (e) { out(id + " ERR " + e); }
  });
}
