var thermalEntities = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122");
var thermalData = Java.type("net.minecraft.core.component.DataComponents");
var thermalPos = Java.type("net.minecraft.core.BlockPos");
var thermalRegistry = Java.type("net.minecraft.core.registries.BuiltInRegistries");

function thermalKey() {
    var legacyCode = Java.type("cofh.core.key.KeyBindingItemMultiMode").INSTANCE.getKey();
    var glfwCode = Java.type("org.kylepitcock.legacyconnector.v1_7_10.client.KeyCodes").toGlfw(legacyCode);
    var keyboard = Java.type("legacyconnector.v1_7_10.org.lwjgl.input.Keyboard");
    // CoFH polls the physical key inside its input event; keep that state consistent with the injected press and release.
    keyboard.mcc$forceKey(legacyCode, true);
    try {
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), glfwCode, 0, 1, 0);
    } finally {
        keyboard.mcc$forceKey(legacyCode, false);
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), glfwCode, 0, 0, 0);
    }
    return "mode key delivered";
}

function thermalMode(expected, notice) {
    var serverMode = -1;
    server.executeBlocking(function () {
        var player = server.getPlayerList().getPlayers().get(0);
        var held = thermalEntities.wrap(player).getHeldItemMainhand();
        serverMode = held.getItem().getMode(held);
        if (serverMode !== expected) throw new Error("Server mode " + serverMode + " expected " + expected);
    });
    var held = thermalEntities.wrap(mc.player).getHeldItemMainhand();
    var clientMode = held.getItem().getMode(held);
    var raw = mc.player.getMainHandItem().get(thermalData.CUSTOM_DATA);
    if (clientMode !== expected || raw === null || raw.copyTag().getByte("Mode") !== expected) throw new Error("Client mode " + clientMode + " expected " + expected + " tag=" + raw);
    if (notice) {
        var messages = mc.gui.getChat().getClass().getDeclaredField("allMessages");
        messages.setAccessible(true);
        var text = String(messages.get(mc.gui.getChat()).get(0).content().getString());
        var kind = String(held.getItem().getClass().getSimpleName()).replace("Item", "").toLowerCase();
        var wanted = String(Java.type("cofh.core.util.helpers.StringHelper").localize("info.thermalinnovation." + kind + ".c." + expected));
        if (text.indexOf(wanted) < 0) throw new Error("Notice '" + text + "' expected '" + wanted + "'");
        log.info("THERMAL311 server=" + serverMode + " client=" + clientMode + " notice=" + text);
    }
    return "mode " + expected + " synchronized";
}

function thermalBroken(expected) {
    var count = 0;
    server.executeBlocking(function () {
        for (var x = -2; x <= 2; x++) for (var y = 149; y <= 154; y++) for (var z = 3; z <= 5; z++) {
            if (server.overworld().getBlockState(new thermalPos(x, y, z)).isAir()) count++;
        }
    });
    if (count !== expected) throw new Error("Broke " + count + " blocks, expected " + expected);
    log.info("THERMAL311 actual block break count=" + count);
    return count + " blocks broken";
}

function thermalAttack() {
    var target = mc.hitResult.getBlockPos();
    if (target.getX() !== 0 || target.getY() !== 151 || target.getZ() !== 3) throw new Error("Unexpected mining target: " + target);
    server.executeBlocking(function () {
        var player = thermalEntities.wrap(server.getPlayerList().getPlayers().get(0));
        var state = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122").toLegacy(server.overworld().getBlockState(target));
        var pos = new (Java.type("legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos"))(target.getX(), target.getY(), target.getZ());
        var hardness = state.getBlockHardness(player.getEntityWorld(), pos);
        if (hardness <= 0) throw new Error("Mining fixture has no hardness: " + hardness);
        var held = player.getHeldItemMainhand();
        log.info("THERMAL311 target=" + target + " hardness=" + hardness + " canHarvest=" + held.getItem().canHarvestBlock(state, held));
    });
    log.info("THERMAL311 held=" + mc.player.getMainHandItem().get(thermalData.CUSTOM_DATA));
    mc.options.keyAttack.setDown(false);
    while (mc.options.keyAttack.consumeClick()) {}
    if (!mc.gameMode.startDestroyBlock(target, mc.hitResult.getDirection())) throw new Error("Client refused mining");
    return "tool attack queued";
}

function thermalCachePlace() {
    server.executeBlocking(function () {
        var level = server.overworld();
        var pos = new thermalPos(0, 149, 3);
        var block = thermalRegistry.BLOCK.get(Java.type("net.minecraft.resources.ResourceLocation").parse("thermalexpansion:cache"));
        level.setBlock(pos, block.defaultBlockState(), 3);
        block.setPlacedBy(level, pos, level.getBlockState(pos), server.getPlayerList().getPlayers().get(0), new (Java.type("net.minecraft.world.item.ItemStack"))(block));
        var host = level.getBlockEntity(pos);
        var tile = host.legacy();
        tile.setFacing(2, true);
        var stack = new (Java.type("net.minecraft.world.item.ItemStack"))(Java.type("net.minecraft.world.item.Items").DIAMOND, 64);
        tile.insertItem(Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122").fromModern(stack), false);
        host.setChanged();
        level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
        if (tile.getStoredCount() !== 64) throw new Error("Cache insert failed");
    });
    return "cache filled";
}

function thermalCacheCheck() {
    var host = mc.level.getBlockEntity(new thermalPos(0, 149, 3));
    var tile = host === null ? null : host.legacy();
    if (tile === null || tile.getStoredCount() !== 64 || tile.getStoredInstance().isEmpty()) throw new Error("Cache contents did not sync");
    log.info("THERMAL311 cache=" + tile.getStoredInstance().getDisplayName() + " count=" + tile.getStoredCount() + " facing=" + tile.getFacing());
    return "cache contents synchronized";
}

function thermalCacheGeometry() {
    var tile = mc.level.getBlockEntity(new thermalPos(0, 149, 3)).legacy();
    var dispatcher = Java.type("legacyconnector.v1_12_2.net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher").instance;
    var renderer = dispatcher.getRenderer(tile);
    if (renderer === null) throw new Error("Cache renderer was not registered");
    var vertices = [];
    var sink;
    var Consumer = Java.extend(Java.type("com.mojang.blaze3d.vertex.VertexConsumer"));
    sink = new Consumer({
        addVertex: function (x, y, z) { vertices.push([x, y, z]); return sink; },
        setColor: function () { return sink; },
        setUv: function () { return sink; },
        setUv1: function () { return sink; },
        setUv2: function () { return sink; },
        setNormal: function () { return sink; }
    });
    var Source = Java.extend(Java.type("net.minecraft.client.renderer.MultiBufferSource"));
    var source = new Source({getBuffer: function () { return sink; }});
    var context = Java.type("org.kylepitcock.legacyconnector.v1_7_10.client.RenderContext");
    var itemRenderer = Java.type("legacyconnector.v1_12_2.net.minecraft.client.renderer.RenderItem").mcc$instance();
    var previousZ = itemRenderer.zLevel;
    context.beginWorld(new (Java.type("com.mojang.blaze3d.vertex.PoseStack"))(), source, 15728880, 655360);
    try {
        dispatcher.render(tile, 0, 0, 0, 0, -1, 1);
    } finally {
        context.end();
    }
    if (itemRenderer.zLevel !== previousZ) throw new Error("GUI item rendering leaked its temporary depth");
    if (vertices.length === 0) throw new Error("Original Cache renderer emitted no vertices: " + renderer.getClass().getName());
    var min = [1e9, 1e9, 1e9], max = [-1e9, -1e9, -1e9];
    vertices.forEach(function (v) { for (var a = 0; a < 3; a++) { min[a] = Math.min(min[a], v[a]); max[a] = Math.max(max[a], v[a]); } });
    if (max[2] >= 0 || min[2] <= -0.05) throw new Error("Cache icon must lie just outside the north face: min=" + min + " max=" + max);
    log.info("THERMAL311 cache renderer=" + renderer.getClass().getName() + " vertices=" + vertices.length + " min=" + min + " max=" + max);
    return "cache geometry recorded";
}
