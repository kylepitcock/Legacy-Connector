var CrystalPos = Java.type("net.minecraft.core.BlockPos");
var crystalRegistry = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var crystalPositions = [];
var crystalBlock = null;
var crystalBlocks = crystalRegistry.BLOCK.iterator();
while (crystalBlocks.hasNext()) {
    var candidate = crystalBlocks.next();
    var id = crystalRegistry.BLOCK.getKey(candidate);
    if (String(id.getNamespace()).indexOf("xycraft") >= 0 && String(candidate.getDescriptionId()).toLowerCase().indexOf("crystal") >= 0) {
        crystalBlock = candidate;
        break;
    }
}
if (crystalBlock === null) throw new Error("Crystal block missing");
for (var c = 0; c < 6; c++) crystalPositions.push([-6 + c * 3, 150, 2, c, 1 + c % 3]);

function crystalPlace() {
    server.executeBlocking(function () {
        var direction = Java.type("net.minecraft.core.Direction");
        var blocks = Java.type("net.minecraft.world.level.block.Blocks");
        var meta = Java.type("org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter").META;
        var level = server.overworld();
        crystalPositions.forEach(function (p) {
            var pos = new CrystalPos(p[0], p[1], p[2]);
            level.setBlock(pos.relative(direction.from3DDataValue(p[3]).getOpposite()), blocks.STONE.defaultBlockState(), 3);
            var state = crystalBlock.defaultBlockState().setValue(meta, java.lang.Integer.valueOf(p[3]));
            level.setBlock(pos, state, 3);
            crystalBlock.setPlacedBy(level, pos, state, server.getPlayerList().getPlayers().get(0), new (Java.type("net.minecraft.world.item.ItemStack"))(crystalBlock));
            var host = level.getBlockEntity(pos);
            if (host === null) throw new Error("Crystal tile missing at " + p);
            host.legacy().quantity = p[4];
            host.setChanged();
            level.sendBlockUpdated(pos, state, state, 3);
        });
    });
    return "crystals placed";
}

function crystalCheck() {
    var random = Java.type("net.minecraft.util.RandomSource");
    var modelData = Java.type("net.neoforged.neoforge.client.model.data.ModelData");
    var renderType = Java.type("net.minecraft.client.renderer.RenderType");
    var count = 0;
    crystalPositions.forEach(function (p) {
        var pos = new CrystalPos(p[0], p[1], p[2]);
        var state = mc.level.getBlockState(pos);
        if (state.getBlock() !== crystalBlock) throw new Error("Crystal lost at " + p);
        var host = mc.level.getBlockEntity(pos);
        if (host === null || host.legacy().quantity !== p[4]) throw new Error("Crystal quantity did not sync at " + p);
        var model = mc.getBlockRenderer().getBlockModel(state);
        var data = model.getModelData(mc.level, pos, state, modelData.EMPTY);
        var quads = model.getQuads(state, null, random.create(1), data, renderType.cutout());
        if (quads.isEmpty()) quads = model.getQuads(state, null, random.create(1), data, renderType.translucent());
        if (quads.isEmpty()) throw new Error("Empty crystal model at " + p);
        var vertices = 0;
        for (var q = 0; q < quads.size(); q++) {
            var quad = quads.get(q);
            if (String(quad.getSprite().contents().name()).indexOf("missingno") >= 0) throw new Error("Missing crystal sprite");
            var raw = quad.getVertices();
            for (var v = 0; v < 4; v++) {
                var color = raw[v * 8 + 3];
                if ((color & 255) !== 0 || ((color >>> 8) & 255) === 0 || ((color >>> 16) & 255) === 0) throw new Error("Non-cyan crystal vertex: " + color);
                vertices++;
            }
        }
        log.info("CRYSTAL327 face=" + p[3] + " quantity=" + p[4] + " cyanVertices=" + vertices);
        count++;
    });
    return count + " cyan crystal models";
}
