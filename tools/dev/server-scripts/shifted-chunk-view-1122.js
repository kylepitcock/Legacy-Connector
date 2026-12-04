// Run only on an isolated disposable server with this checkout's build.
// tools/dev/js.sh -f tools/dev/server-scripts/shifted-chunk-view-1122.js
var test = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.ShiftedChunkViewSelfTest1122");
log.info("SHIFTED CHUNK VIEW 1122: " + test.run(server.overworld()));
