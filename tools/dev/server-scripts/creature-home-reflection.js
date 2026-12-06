// Run on an isolated server with -PserverDevScript=<directory containing a copy of this file>.
// The script runner consumes its input. Exercise the original reflected float field against a native mob.
var T = Java.type;
var pig = T('net.minecraft.world.entity.EntityType').PIG.create(server.overworld());
var creature = T('org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122').wrap(pig);
var helper = T('legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.ReflectionHelper');
var creatureClass = T('legacyconnector.v1_12_2.net.minecraft.entity.EntityCreature').class;
var field = helper.findField(creatureClass, Java.to(['maximumHomeDistance', 'field_70772_bD'], 'java.lang.String[]'));
var reflect = T('org.kylepitcock.legacyconnector.compat.jdk.ReflectionCompat');
reflect.setFloat(field, creature, 3.75);
var got = reflect.getFloat(field, creature);
if (got !== 3.75 || pig.getRestrictRadius() !== 3.75) throw new Error('radius did not synchronize: ' + got + ' / ' + pig.getRestrictRadius());
pig.restrictTo(T('net.minecraft.core.BlockPos').ZERO, 6);
if (reflect.getFloat(field, creature) !== 6) throw new Error('native radius was not reflected');
reflect.setFloat(field, creature, -1);
if (pig.hasRestriction()) throw new Error('restriction was not cleared');
log.info('CREATURE_REFLECTION_PROBE_OK');
