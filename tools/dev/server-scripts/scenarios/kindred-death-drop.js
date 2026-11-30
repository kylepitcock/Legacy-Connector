// #113: a tamed Kindred Legacy mob that dies hands its owner the summon item (its setDead() override, which 1.12's death animation ends in).
// usage: LIBS=lib tools/dev/run-server-script.sh kindred-death-drop 300 100   (Kindred Legacy jar in run-subtest/mods/1.12.2)
if (typeof KD === "undefined") KD = { stage: 0 };
if (KD.stage === 0 && tick >= 50) {
  KD.stage = 1;
  KD.sp = realPlayer("kdowner");
  var lvl = server.overworld();
  var BR = T("net.minecraft.core.registries.BuiltInRegistries");
  var type = null;
  BR.ENTITY_TYPE.keySet().forEach(function (k) { if (("" + k).indexOf("kindredlegacy:") == 0 && ("" + k).indexOf("umbreon") >= 0 && !type) type = BR.ENTITY_TYPE.get(k); });
  log.info("SERVERSCRIPT: type " + type);
  KD.sp.teleportTo(lvl, 0.5, 100, 0.5, 0, 0);
  KD.mob = type.create(lvl);
  KD.mob.moveTo(3.5, 100, 3.5, 0, 0);
  lvl.addFreshEntity(KD.mob);
  var lp = T("org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122").wrap(KD.sp);
  var lm = KD.mob.mcc$legacy();
  lm.setTamedBy(lp);
  log.info("SERVERSCRIPT: owner=" + lm.getOwner() + " tamed=" + lm.isTamed());
}
if (KD.stage === 1 && tick >= 60) {
  KD.stage = 2;
  var lvl = server.overworld();
  KD.mob.hurt(lvl.damageSources().genericKill(), 10000.0);
  log.info("SERVERSCRIPT: killed, health=" + KD.mob.getHealth());
}
if (KD.stage === 2 && tick >= 120) {
  KD.stage = 3;
  var inv = KD.sp.getInventory(), s = "";
  for (var i = 0; i < inv.getContainerSize(); i++) { var st = inv.getItem(i); if (!st.isEmpty()) s += st + " "; }
  var AABB = T("net.minecraft.world.phys.AABB");
  var ents = server.overworld().getEntities(null, new AABB(-10, 90, -10, 10, 120, 10)), d = "";
  Java.from(ents.toArray()).forEach(function (e) { if (("" + e.getClass().getSimpleName()).indexOf("ItemEntity") >= 0) d += e.getItem() + " "; });
  log.info("SERVERSCRIPT: RESULT inventory=[" + s + "] ground=[" + d + "] mobRemoved=" + KD.mob.isRemoved());
}
