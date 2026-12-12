// Ars Magica 2 1.7.10 (#143): ender boots flip gravity when the wearer jumps while sneaking (AMEventHandler on LivingJumpEvent, then LivingUpdate lifts motionY).
var _out = function (s) { log.info("SERVERSCRIPT: " + s); };
if (tick == 0) {
  var sp = realPlayer("AM2B");
  var lp = legacy(sp);
  var Items = T("am2.items.ItemsCommonProxy");
  var LIS = T("legacyconnector.v1_7_10.net.minecraft.item.ItemStack");
  var EP = T("am2.playerextensions.ExtendedProperties");
  var boots = new LIS(Items.enderBoots, 1, 0);
  _out("boots " + boots);
  var inv = T("legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer").mcc$get$inventory ? null : null;
  lp.setCurrentItemOrArmor(1, boots);
  _out("worn " + lp.getEquipmentInSlot(1) + " flipped before " + EP.For(lp).getIsFlipped());
  sp.setShiftKeyDown(true);
  _out("legacy sneaking=" + lp.isSneaking());
  var EPl = T("legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer");
  var ai = T("legacyconnector.v1_7_10.net.minecraft.entity.player.InventoryPlayer").mcc$get$armorInventory(lp.inventory);
  _out("armorInventory[0]=" + ai[0] + " len=" + ai.length);
  sp.setOnGround(true);
  sp.jumpFromGround();
  var BL = T("am2.buffs.BuffList");
  ["agility", "leap", "entangled", "haste"].forEach(function (n) { try { _out("potion " + n + " id=" + BL[n].field_76415_H + " active=" + lp.isPotionActive(BL[n].field_76415_H)); } catch (e) { _out("potion " + n + " EXC " + e); } });
  _out("instanceof EntityPlayer(am2 view)=" + (lp instanceof T("legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer")) + " flipRotation=" + EP.For(lp).getFlipRotation());
  _out("flipped after sneak-jump(real) " + EP.For(lp).getIsFlipped());
  var JE = T("legacyconnector.v1_7_10.net.minecraftforge.event.entity.living.LivingEvent$LivingJumpEvent");
  T("legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge").EVENT_BUS.post(new JE(lp));
  try { new (T("am2.AMEventHandler"))().onEntityJump(new JE(lp)); } catch (e) { _out("direct handler EXC " + e); var st = e.getStackTrace ? e.getStackTrace() : null; }
  EP.For(lp).toggleFlipped(); _out("after manual toggle " + EP.For(lp).getIsFlipped() + " sameObj=" + (EP.For(lp) === EP.For(lp)) + " isSneak=" + lp.isSneaking() + " item==" + (T("legacyconnector.v1_7_10.net.minecraft.entity.player.InventoryPlayer").mcc$get$armorInventory(lp.inventory)[0].getItem() == Items.enderBoots));
  _out("flipped after direct post " + EP.For(lp).getIsFlipped());
  G = { sp: sp, lp: lp, EP: EP, y0: sp.getDeltaMovement().y };
}
if (tick > 0 && tick < 6) {
  _out("tick " + tick + " flipped=" + G.EP.For(G.lp).getIsFlipped() + " motionY=" + G.sp.getDeltaMovement().y);
}
