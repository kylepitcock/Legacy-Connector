var FluiductPos = Java.type("net.minecraft.core.BlockPos");
var fluiductPositions = [];
for (var x = -2; x <= 2; x++) fluiductPositions.push([x, 149, 2, 9]);
for (var x = 6; x <= 37; x++) fluiductPositions.push([x, 149, 2, 11]);
for (var y = 150; y <= 160; y++) fluiductPositions.push([6, y, 2, 11]);

function fluiductPlace() {
    server.executeBlocking(function () {
        var registry = Java.type("net.minecraft.core.registries.BuiltInRegistries");
        var id = Java.type("net.minecraft.resources.ResourceLocation");
        var block = registry.BLOCK.get(id.parse("thermalexpansion_transport:block.transport.conduit_1"));
        fluiductPositions.forEach(function (p) {
            server.overworld().setBlock(new FluiductPos(p[0], p[1], p[2]), block.defaultBlockState(), 3);
        });
    });
    return "placed";
}

function fluiductFill() {
    server.executeBlocking(function () {
        var liquid = Java.type("legacyconnector.v1_6_4.net.minecraftforge.liquids.LiquidStack");
        [0, 5].forEach(function (i) {
            var p = fluiductPositions[i];
            var tile = server.overworld().getBlockEntity(new FluiductPos(p[0], p[1], p[2])).legacy();
            var amount = tile.fill(0, new liquid(p[3], 21500, 0), true);
            if (amount <= 0) throw new Error("Fluiduct did not accept fluid at " + p);
        });
    });
    return "filled";
}

function fluiductCheck() {
    var serverLevels = [];
    var errors = [];
    server.executeBlocking(function () {
        fluiductPositions.forEach(function (p) {
            var host = server.overworld().getBlockEntity(new FluiductPos(p[0], p[1], p[2]));
            var tile = host == null ? null : host.legacy();
            serverLevels.push(tile == null ? 0 : tile.liquidLevel);
            if (tile == null || tile.liquidID != p[3] || tile.myGrid.getLiquidAmount() <= 0) errors.push("server empty at " + p);
        });
    });
    fluiductPositions.forEach(function (p, i) {
        var host = mc.level.getBlockEntity(new FluiductPos(p[0], p[1], p[2]));
        var tile = host == null ? null : host.legacy();
        var liquid = tile == null ? null : tile.getRenderLiquid();
        if (liquid == null || liquid.itemID != p[3] || liquid.amount <= 0 || tile.getRenderLiquidLevel() <= 0 || tile.getRenderLiquidLevel() != serverLevels[i]) {
            errors.push("client mismatch at " + p + " level=" + (tile == null ? "missing" : tile.getRenderLiquidLevel()) + " server=" + serverLevels[i]);
        }
    });
    return errors.length ? errors.join("\n") : "48 matching fluids";
}

function fluiductQueueInitialThenUpdate() {
    var chunkPacket = Java.type("net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket");
    var forgetPacket = Java.type("net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket");
    server.executeBlocking(function () {
        var level = server.overworld();
        var chunk = level.getChunk(0, 0);
        var tiles = [];
        var levels = [];
        fluiductPositions.forEach(function (p) {
            if ((p[0] >> 4) != 0 || (p[2] >> 4) != 0) return;
            var host = chunk.getBlockEntity(new FluiductPos(p[0], p[1], p[2]));
            var tile = host.legacy();
            tiles.push(tile);
            levels.push(tile.liquidLevel);
        });
        var snapshot;
        try {
            // The original readFromNBT restores fluid but leaves its render level at zero until the first grid tick.
            tiles.forEach(function (tile) { tile.liquidLevel = 0; });
            snapshot = new chunkPacket(chunk, level.getLightEngine(), null, null);
        } finally {
            tiles.forEach(function (tile, i) { tile.liquidLevel = levels[i]; });
        }
        var player = server.getPlayerList().getPlayers().get(0);
        player.connection.send(new forgetPacket(chunk.getPos()));
        player.connection.send(snapshot);
        tiles.forEach(function (tile) { tile.sendDescPacket(); });
    });
    // Both real network packets must be queued before the render thread resumes, exposing an executor-based reorder.
    Java.type("java.lang.Thread").sleep(250);
    return "queued";
}
