// Electroblob's Wizardry 1.12.2 (#183): arcane workbench container, spell books -> wand through onApplyButtonPressed, NBT on the wand.
// run: cat lib.js wizardry-workbench.js > run.js; ./gradlew runServerSubTest -PselfTests=false -PautostopTicks=200 -PserverTickScriptFrom=60 -PserverTickScript=<abs run.js>
function out(s) { log.info("SERVERSCRIPT: " + s); }
if (tick == 0) {
  var LItem = T("legacyconnector.v1_12_2.net.minecraft.item.Item");
  var LIS = T("legacyconnector.v1_12_2.net.minecraft.item.ItemStack");
  var BR = T("net.minecraft.core.registries.BuiltInRegistries");
  var names = [];
  BR.ITEM.keySet().forEach(function (k) { if (k.getNamespace() == "ebwizardry" && /wand|book|crystal|scroll/.test(k.getPath())) names.push(k.getPath()); });
  out("items: " + names.slice(0, 40).join(","));
  var level = server.overworld();
  var sp = realPlayer("EBW");
  var lp = T("org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122").wrap(sp);
  var BP = T("net.minecraft.core.BlockPos");
  var pos = new BP(8, 100, 8);
  level.getChunk(0, 0);
  var blk = BR.BLOCK.get(T("net.minecraft.resources.ResourceLocation").parse("ebwizardry:arcane_workbench"));
  level.setBlock(pos, blk.defaultBlockState(), 3);
  var te = level.getBlockEntity(pos).legacy();
  out("tile " + te.getClass().getName());
  var wand = new LIS(LItem.getByNameOrId("ebwizardry:magic_wand"), 1, 0);
  var book = new LIS(LItem.getByNameOrId("ebwizardry:spell_book"), 1, 0);
  out("wand=" + wand + " book=" + book + " bookDamage=" + book.getMetadata());
  var C = T("electroblob.wizardry.inventory.ContainerArcaneWorkbench");
  var cont = new C(T("legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer").mcc$get$inventory(lp), te);
  out("slots " + cont.inventorySlots.size());
  te.setInventorySlotContents(C.CENTRE_SLOT, wand);
  var H = T("electroblob.wizardry.util.WandHelper");
  var Spells = T("electroblob.wizardry.registry.Spells");
  out("wand spells before: " + java.util.Arrays.toString(H.getSpells(wand)));
  // a spell book for magic missile
  var ItemBook = T("electroblob.wizardry.item.ItemSpellBook");
  var wb = ItemBook.getStack ? null : null;
  var bk = new LIS(LItem.getByNameOrId("ebwizardry:spell_book"), 1, Spells.magic_missile.metadata());
  te.setInventorySlotContents(0, bk);
  cont.detectAndSendChanges();
  cont.onApplyButtonPressed(lp);
  var w2 = te.getStackInSlot(C.CENTRE_SLOT);
  out("after apply: wand spells " + java.util.Arrays.toString(H.getSpells(w2)) + " nbt=" + w2.getTagCompound());
}
