// Railcraft 1.4.7 probe (#323), -PserverTickScript on a headless server: ore tags (saltpeter ground tag, deepslate sulfur item) and the
// metal post's collision and outline shapes. Output lines start with RCPROBE.
var R = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var BP = Java.type("net.minecraft.core.BlockPos");
function out(s) { log.info("RCPROBE: " + s); }
if (tick == 20) {
  function tagsOf(h) { var t = []; h.tags().forEach(function (x) { t.push("" + x.location()); }); t.sort(); return t.join(" "); }
  R.ITEM.entrySet().forEach(function (e) {
    var id = "" + e.getKey().location(); if (id.indexOf("railcraft:") != 0) return;
    if (id.indexOf("ore") >= 0 || id.indexOf("deepslate") >= 0) out("ITEM " + id + " : " + tagsOf(e.getValue().builtInRegistryHolder()));
  });
  R.BLOCK.entrySet().forEach(function (e) {
    var id = "" + e.getKey().location(); if (id.indexOf("railcraft:") != 0) return;
    if (id.indexOf("ore") >= 0 || id.indexOf("deepslate") >= 0) out("BLOCK " + id + " : " + tagsOf(e.getValue().builtInRegistryHolder()));
  });
  // creative tabs: is the deepslate sulfur listed anywhere?
  try {
    Java.type("net.minecraft.world.item.CreativeModeTabs").tryRebuildTabContents(server.getWorldData().enabledFeatures(), true, server.registryAccess());
    var CT = Java.type("net.minecraft.core.registries.BuiltInRegistries").CREATIVE_MODE_TAB;
    var listed = [], listedAll = [];
    CT.forEach(function (tab) {
      try {
        var items = tab.getDisplayItems();
        items.forEach(function (st) {
          if (("" + R.ITEM.getKey(st.getItem())).indexOf("railcraft:") == 0) listedAll.push("" + R.ITEM.getKey(st.getItem()) + "@" + tab.getDisplayName().getString());
          var id = "" + R.ITEM.getKey(st.getItem());
          if (id.indexOf("railcraft:") == 0 && (id.indexOf("ore") >= 0 || id.indexOf("deepslate") >= 0)) listed.push(id);
        });
      } catch (err) { }
    });
    out("TABLISTED " + listed.join(","));
    out("TABALL " + listedAll.length + " " + listedAll.slice(0, 400).join(","));
  } catch (err) { out("tab scan failed " + err); }
}
if (tick == 40) {
  var lvl = server.overworld();
  var base = new BP(0, 120, 0);
  var posts = [];
  R.BLOCK.entrySet().forEach(function (e) {
    var id = "" + e.getKey().location();
    if (id.indexOf("railcraft:") == 0 && id.indexOf("post") >= 0) posts.push(e.getValue());
  });
  out("POSTS " + posts.length);
  posts.forEach(function (b) {
    var id = "" + R.BLOCK.getKey(b);
    b.getStateDefinition().getPossibleStates().forEach(function (st) {
      try {
        var bp = base;
        lvl.setBlock(bp, st, 3);
        var cs = st.getCollisionShape(lvl, bp);
        var sh = st.getShape(lvl, bp);
        if (id.indexOf("rcmetalpostblock") > 0 && typeof gonce === 'undefined') {
          gonce = true;
          try {
            var A = Java.type("org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter").class;
            var wm = A.getDeclaredMethod("world", Java.type("net.minecraft.world.level.LevelAccessor").class); wm.setAccessible(true);
            var lf = A.getDeclaredField("legacy"); lf.setAccessible(true);
            var legacy = lf.get(b); var w = wm.invoke(null, lvl);
            var m = null; legacy.getClass().getMethods().forEach(function (mm) { if (("" + mm.getName()) == "getCollisionBoundingBoxFromPool") m = mm; });
            out("LEGACY " + legacy.getClass().getName() + " method " + m);
            var box = m.invoke(legacy, w, 0, 120, 0);
            out("LEGACY BOX " + box);
          } catch (err) { var c = err; while (c.getCause && c.getCause()) c = c.getCause(); out("LEGACY FAIL " + c + " " + (c.getStackTrace ? c.getStackTrace()[0] + " " + c.getStackTrace()[1] : "")); }
        }
        out("POST " + id + " " + st + " collision " + cs.bounds() + " empty=" + cs.isEmpty() + " shape " + sh.bounds() + " empty=" + sh.isEmpty());
        lvl.setBlock(bp, Java.type("net.minecraft.world.level.block.Blocks").AIR.defaultBlockState(), 3);
      } catch (err) { out("POST " + id + " failed " + err); }
    });
  });
}
