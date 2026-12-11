// Dumps the block and item tags of every block of the namespaces in the system property legacyconnector.dumpNs (default thermalfoundation,thermalexpansion) whose id
// or tags look like ores (#311). Run with -PserverTickScript on a headless server; output lines start with SERVERSCRIPT.
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
function out(s) { log.info("SERVERSCRIPT: " + s); }
if (tick == 5) {
  var ns = ("" + (java.lang.System.getProperty("legacyconnector.dumpNs") || "thermalfoundation,thermalexpansion")).split(",");
  R.BLOCK.entrySet().forEach(function (e) {
    var id = e.getKey().location(); if (ns.indexOf("" + id.getNamespace()) < 0) return;
    var tags = []; e.getValue().builtInRegistryHolder().tags().forEach(function (t) { tags.push("" + t.location()); });
    tags.sort();
    var ore = ("" + id).indexOf("ore") >= 0 || tags.join(",").indexOf("c:ores") >= 0;
    if (ore) out("BLOCK " + id + " : " + tags.join(" "));
  });
  R.ITEM.entrySet().forEach(function (e) {
    var id = e.getKey().location(); if (ns.indexOf("" + id.getNamespace()) < 0) return;
    var tags = []; e.getValue().builtInRegistryHolder().tags().forEach(function (t) { tags.push("" + t.location()); });
    tags.sort();
    var ore = ("" + id).indexOf("ore") >= 0 || tags.join(",").indexOf("c:ores") >= 0;
    if (ore) out("ITEM " + id + " : " + tags.join(" "));
  });
}
