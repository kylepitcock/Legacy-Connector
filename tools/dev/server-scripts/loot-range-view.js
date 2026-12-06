if (tick === 0) {
  var Range = Java.type('legacyconnector.v1_12_2.net.minecraft.world.storage.loot.RandomValueRange');
  var Constant = Java.type('net.minecraft.world.level.storage.loot.providers.number.ConstantValue');
  var Uniform = Java.type('net.minecraft.world.level.storage.loot.providers.number.UniformGenerator');
  var constant = Constant.exactly(3), uniform = Uniform.between(2, 7);
  var c = Range.mcc$view(constant).orElseThrow(), u = Range.mcc$view(uniform).orElseThrow();
  if (c.getMin() !== 3 || c.getMax() !== 3 || c.mcc$modern() !== constant) throw 'constant mismatch';
  if (u.getMin() !== 2 || u.getMax() !== 7 || u.mcc$modern() !== uniform) throw 'uniform mismatch';
  if (Range.mcc$view(new Uniform(Uniform.between(1, 2), Constant.exactly(4))).isPresent()) throw 'dynamic provider accepted';
  print('LOOT_RANGE_PROBE_OK');
}
