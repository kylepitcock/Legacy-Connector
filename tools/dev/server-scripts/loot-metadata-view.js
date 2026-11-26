// In-server probe for carrying modern table metadata through a legacy replacement.
if (tick === 0) {
  var Table = Java.type('net.minecraft.world.level.storage.loot.LootTable');
  var Pool = Java.type('net.minecraft.world.level.storage.loot.LootPool');
  var Empty = Java.type('net.minecraft.world.level.storage.loot.entries.EmptyLootItem');
  var Constant = Java.type('net.minecraft.world.level.storage.loot.providers.number.ConstantValue');
  var SetCount = Java.type('net.minecraft.world.level.storage.loot.functions.SetItemCountFunction');
  var RL = Java.type('net.minecraft.resources.ResourceLocation');
  var Sets = Java.type('net.minecraft.world.level.storage.loot.parameters.LootContextParamSets');
  var Meta = Java.type('org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122');
  var source = Table.lootTable().setParamSet(Sets.CHEST).setRandomSequence(RL.parse('minecraft:test_sequence'))
      .apply(SetCount.setCount(Constant.exactly(3))).withPool(Pool.lootPool().name('original').add(Empty.emptyItem())).build();
  var replacement = Table.lootTable().withPool(Pool.lootPool().name('replacement').add(Empty.emptyItem())).build();
  var result = Meta.withReplacementPools(source, replacement);
  if (result.getParamSet() !== Sets.CHEST || result.getPool('replacement') === null || result.getPool('original') !== null) throw 'bad pools or context';
  function field(obj, name) { var f = obj.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(obj); }
  if (!field(result, 'randomSequence').equals(field(source, 'randomSequence'))) throw 'sequence lost';
  if (!field(result, 'functions').equals(field(source, 'functions'))) throw 'functions lost';
  if (source.getPool('original') === null || replacement.getPool('replacement') === null) throw 'input mutated';
  print('LOOT_METADATA_PROBE_OK');
}
