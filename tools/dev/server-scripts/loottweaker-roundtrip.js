// Requires CraftTweaker 4 and LootTweaker with the isolated fixture's script and datapack.
if (tick === 0) {
  var RL = Java.type('net.minecraft.resources.ResourceLocation');
  var TableKey = Java.type('net.minecraft.core.registries.Registries').LOOT_TABLE;
  var Key = Java.type('net.minecraft.resources.ResourceKey');
  var Params = Java.type('net.minecraft.world.level.storage.loot.LootParams');
  var Param = Java.type('net.minecraft.world.level.storage.loot.parameters.LootContextParams');
  var ParamSets = Java.type('net.minecraft.world.level.storage.loot.parameters.LootContextParamSets');
  var Vec3 = Java.type('net.minecraft.world.phys.Vec3');
  var table = server.reloadableRegistries().getLootTable(Key.create(TableKey, RL.parse('minecraft:chests/simple_dungeon')));
  if (table.getPool('main') === null || table.getPool('custom') === null) throw 'expected pools missing';
  var params = new Params.Builder(server.overworld()).withParameter(Param.ORIGIN, new Vec3(0, 64, 0)).create(ParamSets.CHEST);
  for (var i = 0; i < 8; i++) {
    var stacks = table.getRandomItems(params);
    if (stacks.size() !== 2) throw 'expected two stacks, got ' + stacks;
    var ids = [];
    for (var j = 0; j < stacks.size(); j++) {
      var stack = stacks.get(j);
      if (stack.getCount() !== 3) throw 'table function not retained: ' + stack;
      ids.push(String(Java.type('net.minecraft.core.registries.BuiltInRegistries').ITEM.getKey(stack.getItem())));
    }
    ids.sort();
    if (String(ids) !== 'minecraft:bread,minecraft:carrot') throw 'unexpected loot: ' + ids;
  }
  // A complete legacy replacement remains possible when there is no hidden pool function to lose.
  var LegacyTable = Java.type('legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTable');
  var LegacyPool = Java.type('legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootPool');
  var Range = Java.type('legacyconnector.v1_12_2.net.minecraft.world.storage.loot.RandomValueRange');
  var noEntries = Java.to([], 'legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootEntry[]');
  var noConditions = Java.to([], 'legacyconnector.v1_12_2.net.minecraft.world.storage.loot.conditions.LootCondition[]');
  var fresh = new LegacyPool(noEntries, noConditions, new Range(1), new Range(0), 'main');
  var replacement = new LegacyTable(Java.to([fresh], 'legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootPool[]'));
  if (!replacement.mcc$canRebuildFrom(LegacyTable.mcc$view(table))) throw 'ordinary pool replacement rejected';
  print('LOOTTWEAKER_ROUNDTRIP_OK');
}
