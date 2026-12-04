var primitiveRegistry = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var primitiveId = Java.type("net.minecraft.resources.ResourceLocation");
var primitiveSpawnType = Java.type("net.minecraft.world.entity.MobSpawnType");
var primitiveBridge = Java.type("org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122");
var primitiveMobs = {};
var primitiveStarts = {};
var primitiveFlightStarts = {};
var primitiveFlightStats = {};
var primitiveFlightListener = null;
var primitiveNaturalStats = {};
var primitiveNaturalListener = null;

function primitiveWatch(starts, stats) {
    ["harpy", "void_eye"].forEach(function (name) { stats[name] = {horizontal: 0, rise: 0}; });
    var listener = new (Java.type("java.util.function.Consumer"))(function (event) {
        ["harpy", "void_eye"].forEach(function (name) {
            var entity = primitiveMobs[name];
            var start = starts[name];
            stats[name].horizontal = Math.max(stats[name].horizontal, Math.sqrt(Math.pow(entity.getX() - start.x, 2) + Math.pow(entity.getZ() - start.z, 2)));
            stats[name].rise = Math.max(stats[name].rise, entity.getY() - start.y);
        });
    });
    Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.addListener(Java.type("net.neoforged.neoforge.event.tick.ServerTickEvent$Post").class, listener);
    return listener;
}

function primitiveReload() {
    Java.type("net.daveyx0.multimob.config.MMConfig").getConfig().load();
    Java.type("net.daveyx0.multimob.config.MMConfig").postInit();
    return "library reload passed";
}

function primitiveTriggerWander(name) {
    var legacy = primitiveBridge.wrap(primitiveMobs[name]);
    var nativeGoal = Java.type("legacyconnector.v1_12_2.net.minecraft.entity.ai.GoalTask1122").class.getDeclaredMethod("mcc$goal");
    nativeGoal.setAccessible(true);
    Java.from(legacy.tasks.taskEntries.toArray()).forEach(function (entry) {
        if (entry.action instanceof Java.type("legacyconnector.v1_12_2.net.minecraft.entity.ai.EntityAIWander")) nativeGoal.invoke(entry.action).trigger();
    });
}

function primitiveSpawn() {
    server.executeBlocking(function () {
        var level = server.overworld();
        ["lost_miner", "treasure_slime", "harpy", "void_eye", "bewitched_tome", "trollager"].forEach(function (name, index) {
            var type = primitiveRegistry.ENTITY_TYPE.get(primitiveId.parse("primitivemobs:" + name));
            var entity = type.create(level);
            if (entity === null) throw new Error("Missing entity " + name);
            entity.moveTo(index === 0 ? 0.5 : -16 + index * 8, 149, index === 0 ? 5 : 8 + index * 4, 180, 0);
            entity.finalizeSpawn(level, level.getCurrentDifficultyAt(entity.blockPosition()), primitiveSpawnType.SPAWN_EGG, null);
            entity.setPersistenceRequired();
            if (index === 0) entity.setNoAi(true);
            level.addFreshEntity(entity);
            primitiveMobs[name] = entity;
            primitiveStarts[name] = entity.position();
        });
        primitiveNaturalListener = primitiveWatch(primitiveStarts, primitiveNaturalStats);
        // Trigger the original wander tasks so their random execution delays do not make the fixture flaky.
        ["harpy", "bewitched_tome"].forEach(primitiveTriggerWander);
    });
}

function primitiveProfession() {
    var serverProfession;
    server.executeBlocking(function () {
        var miner = primitiveBridge.wrap(primitiveMobs.lost_miner);
        serverProfession = String(miner.getProfessionForge().getRegistryName());
        if (miner.getHeldItemMainhand().isEmpty()) throw new Error("Lost Miner spawn equipment missing");
    });
    var client = mc.level.getEntity(primitiveMobs.lost_miner.getId());
    if (client === null) return "waiting for client miner";
    var miner = primitiveBridge.wrap(client);
    var clientProfession = String(miner.getProfessionForge().getRegistryName());
    return serverProfession + " / " + clientProfession + " / " + miner.getProfessionForge().getSkin();
}

function primitiveMovement() {
    var distances = [];
    var ready = true;
    server.executeBlocking(function () {
        ["treasure_slime", "bewitched_tome"].forEach(function (name) {
            var entity = primitiveMobs[name];
            var start = primitiveStarts[name];
            var distance = Math.sqrt(Math.pow(entity.getX() - start.x, 2) + Math.pow(entity.getZ() - start.z, 2));
            if (!entity.isAlive() || distance < 0.5) {
                ready = false;
                if (name === "bewitched_tome") primitiveTriggerWander(name);
            }
            distances.push(name + "=" + distance.toFixed(2));
        });
    });
    if (!ready) return "waiting for movement: " + distances.join(", ");
    log.info("PRIMITIVE401 movement " + distances.join(", "));
    return "slime and tome moved";
}

function primitiveFlightStart() {
    server.executeBlocking(function () {
        ["harpy", "void_eye"].forEach(function (name) {
            var entity = primitiveMobs[name];
            var legacy = primitiveBridge.wrap(entity);
            Java.from(legacy.tasks.taskEntries.toArray()).forEach(function (entry) { legacy.tasks.removeTask(entry.action); });
            Java.from(legacy.targetTasks.taskEntries.toArray()).forEach(function (entry) { legacy.targetTasks.removeTask(entry.action); });
            entity.setTarget(null);
            legacy.getNavigator().clearPath();
            primitiveFlightStarts[name] = entity.position();
            var moved = legacy.getNavigator().tryMoveToXYZ(entity.getX() + 6, entity.getY() + 6, entity.getZ() + 2, 1);
            var path = entity.getNavigation().getPath();
            log.info("PRIMITIVE401 flight path " + name + " navigation=" + entity.getNavigation().getClass().getSimpleName() + " accepted=" + moved + " path=" + path);
            if (!moved) throw new Error(name + " flight path rejected");
        });
        primitiveFlightListener = primitiveWatch(primitiveFlightStarts, primitiveFlightStats);
    });
    return "flight paths started";
}

function primitiveNaturalFlight() {
    var distances = [];
    var ready = true;
    server.executeBlocking(function () {
        ["harpy", "void_eye"].forEach(function (name) {
            var stats = primitiveNaturalStats[name];
            distances.push(name + " horizontal=" + stats.horizontal.toFixed(2) + " rise=" + stats.rise.toFixed(2));
            if (!primitiveMobs[name].isAlive() || stats.horizontal < 0.5 || stats.rise < 0.5) {
                ready = false;
                if (name === "harpy") primitiveTriggerWander(name);
            }
        });
        if (ready) {
            Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.unregister(primitiveNaturalListener);
            primitiveNaturalListener = null;
        }
    });
    if (!ready) return "waiting for original flight: " + distances.join(", ");
    log.info("PRIMITIVE401 natural flight " + distances.join(", "));
    return "original flying AI moved";
}

function primitiveFlight() {
    var distances = [];
    var ready = true;
    server.executeBlocking(function () {
        ["harpy", "void_eye"].forEach(function (name) {
            var entity = primitiveMobs[name];
            var stats = primitiveFlightStats[name];
            distances.push(name + " horizontal=" + stats.horizontal.toFixed(2) + " rise=" + stats.rise.toFixed(2));
            if (!entity.isAlive() || stats.horizontal < 0.5 || stats.rise < 0.5) ready = false;
        });
        if (ready) {
            Java.type("net.neoforged.neoforge.common.NeoForge").EVENT_BUS.unregister(primitiveFlightListener);
            primitiveFlightListener = null;
        }
    });
    if (!ready) return "waiting for flight path movement: " + distances.join(", ");
    log.info("PRIMITIVE401 flight " + distances.join(", "));
    return "harpy and void eye flew";
}

function primitiveStoneDamage() {
    server.executeBlocking(function () {
        var entity = primitiveMobs.trollager;
        var legacy = primitiveBridge.wrap(entity);
        var player = server.getPlayerList().getPlayers().get(0);
        var Stack = Java.type("net.minecraft.world.item.ItemStack");
        var items = Java.type("net.minecraft.world.item.Items");
        var hand = Java.type("net.minecraft.world.InteractionHand").MAIN_HAND;
        var oldHeld = player.getMainHandItem().copy();
        entity.setNoAi(true);
        try {
            function attack(stone, item, expectedDamage) {
                legacy.setStone(stone);
                entity.invulnerableTime = 0;
                player.setItemInHand(hand, new Stack(item));
                var before = entity.getHealth();
                player.attack(entity);
                var damage = before - entity.getHealth();
                log.info("PRIMITIVE401 attack stone=" + stone + " item=" + item + " damage=" + damage);
                if ((damage > 0) !== expectedDamage) throw new Error("Unexpected stone damage " + damage + " using " + item);
            }
            attack(true, items.STICK, false);
            attack(true, items.IRON_PICKAXE, true);
            attack(false, items.STICK, true);
        } finally {
            player.setItemInHand(hand, oldHeld);
            legacy.setStone(true);
        }
    });
    return "stone damage gated by pickaxe";
}

function primitiveDescribe() {
    var description = [];
    server.executeBlocking(function () {
        Object.keys(primitiveMobs).forEach(function (name) {
            var entity = primitiveMobs[name];
            var legacy = primitiveBridge.wrap(entity);
            var extra = name === "lost_miner" ? " profession=" + legacy.getProfession() + " forge=" + legacy.getProfessionForge().getRegistryName() : "";
            var start = primitiveStarts[name];
            var distance = Math.sqrt(Math.pow(entity.getX() - start.x, 2) + Math.pow(entity.getZ() - start.z, 2));
            description.push(name + " alive=" + entity.isAlive() + " xyz=" + entity.position() + " motion=" + entity.getDeltaMovement() + " horizontal=" + distance.toFixed(3) + " navigation=" + entity.getNavigation().getClass().getSimpleName() + " helper=" + legacy.getMoveHelper().action + extra);
        });
    });
    var client = mc.level.getEntity(primitiveMobs.lost_miner.getId());
    var miner = primitiveBridge.wrap(client);
    description.push("client miner profession=" + miner.getProfession() + " forge=" + miner.getProfessionForge().getRegistryName() + " skin=" + miner.getProfessionForge().getSkin());
    log.info("PRIMITIVE401 " + description.join("; "));
    return description.join("; ");
}
