var thermalOreEntities = Java.type("net.minecraft.world.entity.item.ItemEntity");
var thermalOreXp = Java.type("net.minecraft.world.entity.ExperienceOrb");
var thermalOreAabb = Java.type("net.minecraft.world.phys.AABB");
var thermalOreRegistry = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var thermalOreId = Java.type("net.minecraft.resources.ResourceLocation");
var thermalOrePos = Java.type("net.minecraft.core.BlockPos");
var thermalOreStates = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122");
var thermalOreWorld = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122");
var thermalOrePlayers = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122");
var thermalOreEnchants = Java.type("net.minecraft.world.item.enchantment.Enchantments");
var thermalOreRegistries = Java.type("net.minecraft.core.registries.Registries");
var thermalOreBounds = new thermalOreAabb(-4, 147, -2, 5, 157, 8);
var thermalOreFixture, thermalOreEvents, thermalOreListener, thermalOreMiningListener;
var thermalOreMining = null;

function thermalOreWatch() {
    thermalOreListener = new (Java.type("java.util.function.Consumer"))(function (event) {
        var pos = event.getPos();
        if (pos.getX() < -2 || pos.getX() > 2 || pos.getY() < 148 || pos.getY() > 154 || pos.getZ() < 3 || pos.getZ() > 5) return;
        var enchants = event.getLevel().registryAccess().registryOrThrow(thermalOreRegistries.ENCHANTMENT);
        thermalOreEvents.push({
            block: String(thermalOreRegistry.BLOCK.getKey(event.getState().getBlock())),
            fortune: event.getTool().getEnchantmentLevel(enchants.getHolderOrThrow(thermalOreEnchants.FORTUNE)),
            silk: event.getTool().getEnchantmentLevel(enchants.getHolderOrThrow(thermalOreEnchants.SILK_TOUCH)),
            xp: event.getDroppedExperience()
        });
        if (thermalOreFixture.cancel) event.setCanceled(true);
    });
    Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.addListener(Java.type("net.neoforged.neoforge.event.level.BlockDropsEvent").class, thermalOreListener);
    // Advance the client's normal mining state machine without depending on desktop mouse focus.
    thermalOreMiningListener = new (Java.type("java.util.function.Consumer"))(function (event) {
        if (thermalOreMining === null) return;
        if (mc.level.getBlockState(thermalOreMining.pos).isAir() || ++thermalOreMining.ticks > 60) {
            mc.gameMode.stopDestroyBlock();
            thermalOreMining = null;
        } else {
            mc.gameMode.continueDestroyBlock(thermalOreMining.pos, thermalOreMining.face);
        }
    });
    Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.addListener(Java.type("net.neoforged.neoforge.client.event.ClientTickEvent$Post").class, thermalOreMiningListener);
    return "native loot observer ready";
}

function thermalOrePrepare(mode, blockId, enchantment, cancel) {
    server.executeBlocking(function () {
        var level = server.overworld();
        var player = server.getPlayerList().getPlayers().get(0);
        Java.from(level.getEntitiesOfClass(thermalOreEntities.class, thermalOreBounds).toArray()).forEach(function (entity) { entity.discard(); });
        Java.from(level.getEntitiesOfClass(thermalOreXp.class, thermalOreBounds).toArray()).forEach(function (entity) { entity.discard(); });
        var air = Java.type("net.minecraft.world.level.block.Blocks").AIR.defaultBlockState();
        for (var x = -2; x <= 2; x++) for (var y = 148; y <= 154; y++) for (var z = 3; z <= 5; z++) level.setBlock(new thermalOrePos(x, y, z), air, 3);
        var state = thermalOreRegistry.BLOCK.get(thermalOreId.parse(blockId)).defaultBlockState();
        var radius = mode === 4 ? 2 : 1;
        var centerY = mode === 4 ? 151 : 150;
        var cells = [];
        for (var x = -radius; x <= radius; x++) for (var y = centerY - radius; y <= centerY + radius; y++) for (var z = 3; z <= (mode === 3 ? 5 : 3); z++) {
            var pos = new thermalOrePos(x, y, z);
            level.setBlock(pos, state, 3);
            cells.push(pos);
        }
        var tool = new (Java.type("net.minecraft.world.item.ItemStack"))(thermalOreRegistry.ITEM.get(thermalOreId.parse("thermalinnovation:drill_4")));
        var tag = new (Java.type("net.minecraft.nbt.CompoundTag"))();
        tag.putInt("Energy", 1000000);
        tag.putByte("Mode", mode);
        tool.set(Java.type("net.minecraft.core.component.DataComponents").CUSTOM_DATA, Java.type("net.minecraft.world.item.component.CustomData").of(tag));
        if (enchantment) {
            var key = enchantment === "silk" ? thermalOreEnchants.SILK_TOUCH : thermalOreEnchants.FORTUNE;
            tool.enchant(level.registryAccess().registryOrThrow(thermalOreRegistries.ENCHANTMENT).getHolderOrThrow(key), enchantment === "silk" ? 1 : 3);
        }
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, tool);
        player.inventoryMenu.broadcastChanges();
        thermalOreFixture = {mode: mode, block: blockId, cells: cells, enchantment: enchantment, cancel: !!cancel, xpBefore: player.totalExperience};
        thermalOreEvents = [];
    });
    return "ore fixture prepared";
}

function thermalOreAttack() {
    var target = mc.hitResult.getBlockPos();
    if (target.getX() !== 0 || target.getY() !== 150 || target.getZ() !== 3) throw new Error("Unexpected mining target: " + target);
    if (mc.player.isCreative()) throw new Error("Ore drops require survival mode");
    thermalOreMining = {pos: target.immutable(), face: mc.hitResult.getDirection(), ticks: 0};
    if (!mc.gameMode.startDestroyBlock(thermalOreMining.pos, thermalOreMining.face)) throw new Error("Client refused mining");
    return "survival attack queued";
}

function thermalOreDrops(itemId, min, max, xpExpected) {
    var count = 0, xp = 0;
    server.executeBlocking(function () {
        var level = server.overworld();
        thermalOreFixture.cells.forEach(function (pos) { if (!level.getBlockState(pos).isAir()) throw new Error("Unbroken ore at " + pos); });
        var entities = level.getEntitiesOfClass(thermalOreEntities.class, thermalOreBounds);
        for (var i = 0; i < entities.size(); i++) {
            var stack = entities.get(i).getItem();
            var key = String(thermalOreRegistry.ITEM.getKey(stack.getItem()));
            if (key !== itemId) throw new Error("Unexpected drop " + key + "x" + stack.getCount());
            count += stack.getCount();
        }
        var player = server.getPlayerList().getPlayers().get(0);
        xp = player.totalExperience - thermalOreFixture.xpBefore;
        var orbs = level.getEntitiesOfClass(thermalOreXp.class, thermalOreBounds);
        for (var i = 0; i < orbs.size(); i++) xp += orbs.get(i).getValue();
    });
    if (count < min || count > max) throw new Error("Expected " + itemId + " count " + min + ".." + max + ", got " + count + " events=" + thermalOreEvents.length + " xp=" + xp);
    if (thermalOreEvents.length !== thermalOreFixture.cells.length) throw new Error("Expected " + thermalOreFixture.cells.length + " loot events, got " + thermalOreEvents.length);
    thermalOreEvents.forEach(function (event) {
        if (event.block !== thermalOreFixture.block || event.fortune !== (thermalOreFixture.enchantment === "fortune" ? 3 : 0) || event.silk !== (thermalOreFixture.enchantment === "silk" ? 1 : 0)) throw new Error("Wrong loot context: " + JSON.stringify(event));
    });
    if (xpExpected ? xp <= 0 : xp !== 0) throw new Error("Unexpected experience: " + xp);
    log.info("THERMAL311 mode=" + thermalOreFixture.mode + " block=" + thermalOreFixture.block + " enchantment=" + thermalOreFixture.enchantment + " canceled=" + thermalOreFixture.cancel + " drops=" + itemId + "x" + count + " events=" + thermalOreEvents.length + " xp=" + xp);
    return "ore drops passed";
}

function thermalOreLegacyDrops() {
    server.executeBlocking(function () {
        var level = server.overworld(), world = thermalOreWorld.wrap(level);
        var player = thermalOrePlayers.wrap(server.getPlayerList().getPlayers().get(0));
        var pos = new (Java.type("legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos"))(7, 150, 3);
        var nativeState = Java.type("net.minecraft.world.level.block.Blocks").DEEPSLATE_IRON_ORE.defaultBlockState();
        level.setBlock(pos.mcc$modern(), nativeState, 3);
        var state = thermalOreStates.toLegacy(nativeState);
        if (!state.getBlock().removedByPlayer(state, world, pos, player, true)) throw new Error("Native removal failed");
        var cache = thermalOreRegistry.BLOCK.get(thermalOreId.parse("thermalexpansion:cache"));
        level.setBlock(pos.mcc$modern(), cache.defaultBlockState(), 3);
        cache.setPlacedBy(level, pos.mcc$modern(), level.getBlockState(pos.mcc$modern()), player.mcc$player(), new (Java.type("net.minecraft.world.item.ItemStack"))(cache));
        var host = level.getBlockEntity(pos.mcc$modern());
        host.legacy().insertItem(Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122").fromModern(new (Java.type("net.minecraft.world.item.ItemStack"))(Java.type("net.minecraft.world.item.Items").DIAMOND, 3)), false);
        if (host.legacy().getStoredCount() !== 3) throw new Error("Cache fixture did not store its items");
        var cacheState = thermalOreStates.toLegacy(level.getBlockState(pos.mcc$modern()));
        var custom = cacheState.getBlock();
        var expectedTag = custom.getItemStackTag(world, pos).mcc$modern().copy();
        var drops = Java.type("legacyconnector.v1_12_2.net.minecraft.block.Block").mcc$captureSpawns(new (Java.type("java.lang.Runnable"))(function () {
            custom.harvestBlock(world, player, pos, cacheState, host.legacy(), player.getHeldItemMainhand());
        }));
        if (drops.size() !== 1 || drops.get(0).getCount() !== 1 || drops.get(0).getTagCompound() === null || !drops.get(0).getTagCompound().mcc$modern().equals(expectedTag)) throw new Error("Custom Cache getDrops did not retain its contents: " + drops);
        // Replacing the removed cell invalidates its native variant, even within the same tick.
        level.setBlock(pos.mcc$modern(), Java.type("net.minecraft.world.level.block.Blocks").IRON_ORE.defaultBlockState(), 3);
        if (world.mcc$takeRemovedBlock(pos, state.getBlock(), player) !== null) throw new Error("Replaced block kept an obsolete removal");
        level.setBlock(pos.mcc$modern(), nativeState, 3);
        if (!state.getBlock().removedByPlayer(state, world, pos, player, true)) throw new Error("Capture removal failed");
        var captured = Java.type("legacyconnector.v1_12_2.net.minecraft.block.Block").mcc$captureSpawns(new (Java.type("java.lang.Runnable"))(function () {
            state.getBlock().harvestBlock(world, player, pos, state, null, player.getHeldItemMainhand());
        }));
        if (captured.size() !== 1 || captured.get(0).getCount() !== 1 || String(thermalOreRegistry.ITEM.getKey(Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122").toModern(captured.get(0)).getItem())) !== "minecraft:raw_iron") throw new Error("Native drops escaped legacy capture: " + captured);
    });
    return "legacy drops and removal isolation passed";
}

function thermalOreUnwatch() {
    Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.unregister(thermalOreListener);
    Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.unregister(thermalOreMiningListener);
    return "loot observer removed";
}
