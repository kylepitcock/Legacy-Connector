var AABB = T("net.minecraft.world.phys.AABB"); var IE = Java.type("net.minecraft.world.entity.item.ItemEntity").class;
var m = G.t.mcc$entity; var lv = server.overworld();
var before = lv.getEntitiesOfClass(IE, new AABB(10, -64, 10, 30, 10, 30)).size();
m.hurt(lv.damageSources().generic(), 1000);
var items = lv.getEntitiesOfClass(IE, new AABB(10, -64, 10, 30, 10, 30));
var n = []; for (var i = 0; i < items.size(); i++) n.push(items.get(i).getItem().toString());
"alive=" + m.isAlive() + " items " + before + "->" + items.size() + " " + n.join(",");
