// pick up the dropped ItemMulti entities with the fake player and count the inventory
var AABB = T("net.minecraft.world.phys.AABB");
var IE = Java.type("net.minecraft.world.entity.item.ItemEntity").class;
var items = level.getEntitiesOfClass(IE, new AABB(0, -64, 0, 60, 320, 20));
var r = "entities " + items.size() + "\n";
for (var i = 0; i < items.size(); i++) { var e = items.get(i); sp.setPos(e.getX(), e.getY(), e.getZ()); e.setNoPickUpDelay(); e.playerTouch(sp); r += " touched " + e.getItem() + " alive=" + e.isAlive() + "\n"; }
var inv = sp.getInventory(); for (var s = 0; s < inv.getContainerSize(); s++) { var q = inv.getItem(s); if (!q.isEmpty()) r += " inv " + s + ": " + q + "\n"; }
r;
