// Dev probe (-PserverTickScript, from tick 90): at tick 100 scans 8x8 chunks around 0,0 of the overworld block by block and logs "COLSCAN empty(blocks) N of M" (columns with no non-air block); found the reused-array race of #344.
if (tick == 100) {
  try {
    var lvl = server.overworld();
    var HT = Java.type("net.minecraft.world.level.levelgen.Heightmap.Types");
    var BP = Java.type("net.minecraft.core.BlockPos");
    var below = 0, empty = 0, total = 0, hmBad = 0, onlyBedrock = 0;
    var perChunk = [];
    for (var cx = -4; cx < 4; cx++) for (var cz = -4; cz < 4; cz++) {
      var ch = lvl.getChunk(cx, cz);
      var e = 0;
      for (var x = 0; x < 16; x++) for (var z = 0; z < 16; z++) {
        total++;
        var top = -999;
        for (var y = lvl.getMaxBuildHeight() - 1; y >= lvl.getMinBuildHeight(); y--) {
          if (!ch.getBlockState(new BP(cx * 16 + x, y, cz * 16 + z)).isAir()) { top = y; break; }
        }
        if (top <= lvl.getMinBuildHeight()) { empty++; e++; }
        if (ch.getBlockState(new BP(cx * 16 + x, -10, cz * 16 + z)).isAir()) below++;
        var h = ch.getHeight(HT.WORLD_SURFACE, x, z) - 1;
        if (h != top) hmBad++;
      }
      perChunk.push(e);
    }
    log.info("COLSCAN empty(blocks) " + empty + " of " + total + " air-at-y-10 " + below + " heightmap-mismatch " + hmBad + " per chunk " + perChunk.join(","));
  } catch (err) { log.info("COLSCAN failed: " + err); }
}
