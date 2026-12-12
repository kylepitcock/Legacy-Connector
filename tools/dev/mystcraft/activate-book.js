// Mystcraft (#308): activate a descriptive book from a player's slot three times; one age must be created, the book keeps its dimension.
var BR = T("net.minecraft.core.registries.BuiltInRegistries");
var ids = []; BR.ITEM.keySet().forEach(function (k) { if (k.getNamespace() == "mystcraft" || k.getNamespace() == "myst") ids.push(k.toString()); });
var out = ["items: " + ids.join(",")];
var sp = realPlayer("MYST");
var level = server.overworld();
var lp = legacy(sp);
var bookId = null; ids.forEach(function (n) { if (n.indexOf("agebook") >= 0) bookId = n; });
var st = byName(bookId, 1);
sp.getInventory().setItem(0, st);
sp.getInventory().selected = 0;
var LIS = T("legacyconnector.v1_7_10.net.minecraft.item.ItemStack");
var DU = T("com.xcompwiz.mystcraft.linking.DimensionUtils");
var lw = lworld(level);
for (var i = 0; i < 3; i++) {
  var slotStack = LIS.mcc$wrap(sp.getInventory().getItem(0));
  out.push("round " + i + " slot item=" + sp.getInventory().getItem(0) + " tag=" + (slotStack ? slotStack.getTagCompound() : null));
  if (slotStack) { try { slotStack.getItem().onUpdate(slotStack, lw, lp, 0, true); } catch (e) { out.push("update EXC " + e); } }
  slotStack = LIS.mcc$wrap(sp.getInventory().getItem(0));
  try { slotStack.getItem().activate(slotStack, lw, lp); } catch (e) { out.push("activate EXC " + e); }
  var a = LIS.mcc$wrap(sp.getInventory().getItem(0)); out.push("  after: dim=" + sp.level().dimension().location() + " slot0=" + sp.getInventory().getItem(0) + " tag=" + (a ? a.getTagCompound() : null));
  var drops = sp.level().getEntitiesOfClass(Java.type("net.minecraft.world.entity.item.ItemEntity").class, sp.getBoundingBox().inflate(8)); for (var d = 0; d < drops.size(); d++) { var ds = LIS.mcc$wrap(drops.get(d).getItem()); out.push("  dropped " + drops.get(d).getItem() + " tag=" + (ds ? ds.getTagCompound() : null)); }
  // back to the overworld for the next round
  if (i == 0) { var de = sp.level().getEntitiesOfClass(Java.type("net.minecraft.world.entity.item.ItemEntity").class, sp.getBoundingBox().inflate(8)); if (de.size() > 0) sp.getInventory().setItem(0, de.get(0).getItem().copy()); }
  sp.teleportTo(level, 0.5, 70, 0.5, 0, 0);
}
var dims = []; server.levelKeys().forEach(function (k) { dims.push(k.location().toString()); });
out.push("levels: " + dims.join(","));
out.join("\n");
