package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** The Minecraft 1.20.1 to 1.21.1 migration on synthetic classes, with the real tables and the real 1.21.1 class tree. */
class Mc1201MigrationTest implements Opcodes {
    private static final String MIGRATE = "org/kylepitcock/legacyconnector/v1_20_1/migrate/";
    private static final String MEI = "net/minecraft/world/effect/MobEffectInstance";
    private static final String ME = "net/minecraft/world/effect/MobEffect";
    private static final String STACK = "net/minecraft/world/item/ItemStack";
    private static final String CT = "net/minecraft/nbt/CompoundTag";
    private static final String BE = "net/minecraft/world/level/block/entity/BlockEntity";
    private static final String PROVIDER = "net/minecraft/core/HolderLookup$Provider";

    private static ClassNode cls(String name, String sup) {
        ClassNode n = new ClassNode();
        n.version = V17;
        n.access = ACC_PUBLIC;
        n.name = name;
        n.superName = sup;
        return n;
    }

    private static MethodNode method(ClassNode n, int access, String name, String desc) {
        MethodNode m = new MethodNode(access, name, desc, null, null);
        n.methods.add(m);
        return m;
    }

    private static MethodInsnNode find(MethodNode m, String owner, String name) {
        for (AbstractInsnNode in : m.instructions) {
            if (in instanceof MethodInsnNode c && c.owner.equals(owner) && c.name.equals(name)) return c;
        }
        return null;
    }

    private static MethodNode findDeclared(ClassNode node, String name, String descriptor) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && descriptor.equals(method.desc)) return method;
        }
        return null;
    }

    private static Mc1201Hierarchy hierarchy(ClassNode... nodes) {
        Mc1201Hierarchy h = new Mc1201Hierarchy();
        for (ClassNode n : nodes) h.add(n);
        return h;
    }

    private static Mc1201Migration.Counts apply(ClassNode... nodes) {
        Mc1201Hierarchy h = new Mc1201Hierarchy();
        for (ClassNode n : nodes) h.add(n);
        Mc1201Migration.Counts total = new Mc1201Migration.Counts();
        for (ClassNode n : nodes) total.add(Mc1201Migration.apply(n, h));
        return total;
    }

    /**
     * A mod entity base class and a subclass both overriding {@code defineSynchedData()}: the parent's generated bridge is not a declaration of the mod, so
     * the child's bridge does not call it too (the child's own super call already reaches the parent; both gave "Duplicate id value for 9!").
     */
    @Test
    void aGeneratedBridgeOfAModParentIsNotCalledAgainByTheChildsBridge() {
        String parentName = "test/BaseAnimal";
        ClassNode parent = cls(parentName, "net/minecraft/world/entity/Entity");
        method(parent, ACC_PROTECTED, "defineSynchedData", "()V").instructions.add(new InsnNode(RETURN));
        ClassNode child = cls("test/Bison", parentName);
        method(child, ACC_PROTECTED, "defineSynchedData", "()V").instructions.add(new InsnNode(RETURN));

        apply(parent, child);

        String shaped = "(Lnet/minecraft/network/syncher/SynchedEntityData$Builder;)V";
        assertNotNull(findDeclared(parent, "defineSynchedData", shaped));
        MethodNode bridge = findDeclared(child, "defineSynchedData", shaped);
        assertNotNull(bridge);
        assertNull(specialCall(bridge, parentName), "the child's bridge must not call the parent's bridge");
    }

    private static MethodInsnNode specialCall(MethodNode m, String owner) {
        for (AbstractInsnNode in : m.instructions) {
            if (in instanceof MethodInsnNode c && c.getOpcode() == INVOKESPECIAL && c.owner.equals(owner)) return c;
        }
        return null;
    }

    @Test
    void constructorReferenceOfAModSubclassKeepsItsOwnConstructor() {
        String location = "net/minecraft/resources/ResourceLocation";
        String string = "(Ljava/lang/String;)V";
        ClassNode id = cls("test/StatsId", location);
        ClassNode user = cls("test/User", "java/lang/Object");
        MethodNode make = method(user, ACC_STATIC, "make", "()Ljava/util/function/Function;");
        Handle bootstrap = new Handle(H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);
        Type sam = Type.getMethodType("(Ljava/lang/Object;)Ljava/lang/Object;");
        Handle own = new Handle(H_NEWINVOKESPECIAL, id.name, "<init>", string, false);
        InvokeDynamicInsnNode reference = new InvokeDynamicInsnNode("apply", make.desc, bootstrap, sam, own,
                Type.getMethodType("(Ljava/lang/String;)L" + id.name + ";"));
        make.instructions.add(reference);
        make.instructions.add(new InsnNode(ARETURN));

        apply(id, user);
        assertEquals(own, reference.bsmArgs[1]);
    }

    @Test
    void superCallOfAResourceLocationSubclassUsesTheNamespaceAndPathConstructor() {
        String location = "net/minecraft/resources/ResourceLocation";
        String string = "(Ljava/lang/String;)V";
        ClassNode id = cls("test/Id", location);
        MethodNode init = method(id, ACC_PUBLIC, "<init>", string);
        init.instructions.add(new VarInsnNode(ALOAD, 0));
        init.instructions.add(new VarInsnNode(ALOAD, 1));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL, location, "<init>", string, false));
        init.instructions.add(new InsnNode(RETURN));
        init.maxLocals = 2;

        apply(id);

        assertEquals("(Ljava/lang/String;Ljava/lang/String;)V", find(init, location, "<init>").desc);
        assertEquals(INVOKESTATIC, find(init, MIGRATE + "Round15CommonCompat", "namespaceOf").getOpcode());
        assertEquals(INVOKESTATIC, find(init, MIGRATE + "Round15CommonCompat", "pathOf").getOpcode());
    }

    @Test
    void superCallOfABridgedMethodIsMarkedSoItDoesNotLoopThroughTheBridge() {
        String block = "net/minecraft/world/level/block/Block";
        String state = "Lnet/minecraft/world/level/block/state/BlockState;";
        String old = "(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;" + state + ")L" + STACK + ";";
        ClassNode node = cls("test/CloneBlock", block);
        MethodNode clone = method(node, ACC_PUBLIC, "getCloneItemStack", old);
        clone.instructions.add(new VarInsnNode(ALOAD, 0));
        clone.instructions.add(new VarInsnNode(ALOAD, 1));
        clone.instructions.add(new VarInsnNode(ALOAD, 2));
        clone.instructions.add(new VarInsnNode(ALOAD, 3));
        clone.instructions.add(new MethodInsnNode(INVOKESPECIAL, block, "getCloneItemStack", old, false));
        clone.instructions.add(new InsnNode(ARETURN));

        apply(node);

        String marks = MIGRATE + "SuperCalls";
        assertEquals(INVOKESTATIC, find(clone, marks, "enter").getOpcode());
        assertEquals(INVOKESTATIC, find(clone, marks, "exit").getOpcode());
        MethodNode bridge = findDeclared(node, "getCloneItemStack",
                "(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;" + state + ")L" + STACK + ";");
        assertEquals(INVOKESTATIC, find(bridge, marks, "forward").getOpcode());
        assertEquals(INVOKESPECIAL, find(bridge, block, "getCloneItemStack").getOpcode());
    }

    @Test
    void adaptsLegacyHolderSetFactoryLambdaWithoutReplacingItsCallback() {
        String owner = "test/Registry";
        String target = "Lnet/neoforged/neoforge/registries/holdersets/HolderSetType;";
        String compat = MIGRATE + "HolderSetTypeCompat";
        String signature = "(Lnet/minecraft/resources/ResourceKey;Lcom/mojang/serialization/Codec;Z)Lcom/mojang/serialization/Codec;";
        Type sam = Type.getMethodType(signature);
        Handle implementation = new Handle(H_INVOKESTATIC, owner, "codec", signature, false);
        Handle bootstrap = new Handle(H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);
        ClassNode node = cls(owner, "java/lang/Object");
        MethodNode make = method(node, ACC_STATIC, "make", "()" + target);
        InvokeDynamicInsnNode factory = new InvokeDynamicInsnNode("makeCodec", make.desc, bootstrap, sam, implementation, sam);
        make.instructions.add(factory);
        make.instructions.add(new InsnNode(ARETURN));

        apply(node);
        assertEquals("()L" + compat + "$Factory;", factory.desc);
        assertEquals(implementation, factory.bsmArgs[1]);
        assertEquals("(L" + compat + "$Factory;)" + target, find(make, compat, "adapt").desc);
    }

    @Test
    void migratesFinalPoseEyeHeightThroughTheDimensionsOverride() {
        String base = "net/minecraft/world/entity/ambient/AmbientCreature";
        String dimensions = "net/minecraft/world/entity/EntityDimensions";
        String pose = "(Lnet/minecraft/world/entity/Pose;)";
        String size = pose + "L" + dimensions + ";";
        ClassNode parent = cls("test/LegacyCreature", base);
        ClassNode child = cls("test/ChildCreature", parent.name);
        for (ClassNode node : List.of(parent, child)) {
            MethodNode old = method(node, ACC_PUBLIC, "getEyeHeight", pose + "F");
            old.instructions.add(new VarInsnNode(ALOAD, 0));
            old.instructions.add(new VarInsnNode(ALOAD, 1));
            old.instructions.add(new MethodInsnNode(INVOKESPECIAL, node.superName, old.name, old.desc, false));
            old.instructions.add(new InsnNode(FRETURN));
        }
        MethodNode oldSize = method(child, ACC_PUBLIC, "getDimensions", size);
        oldSize.instructions.add(new VarInsnNode(ALOAD, 0));
        oldSize.instructions.add(new VarInsnNode(ALOAD, 1));
        oldSize.instructions.add(new MethodInsnNode(INVOKESPECIAL, parent.name, oldSize.name, size, false));
        oldSize.instructions.add(new InsnNode(ARETURN));

        apply(child, parent);
        for (ClassNode node : List.of(parent, child)) {
            assertNull(findDeclared(node, "getEyeHeight", pose + "F"));
            MethodNode modern = findDeclared(node, "getDefaultDimensions", size);
            assertNotNull(modern);
            assertNotNull(find(modern, node.name, "mcc$legacyPoseEyeHeight"));
            assertNotNull(find(modern, dimensions, "withEyeHeight"));
        }
        assertEquals("getDefaultDimensions", oldSize.name);
        assertNotNull(find(findDeclared(parent, "mcc$legacyPoseEyeHeight", pose + "F"), dimensions, "eyeHeight"));
        assertNotNull(find(findDeclared(child, "mcc$legacyPoseEyeHeight", pose + "F"), parent.name, "mcc$legacyPoseEyeHeight"));
    }

    @Test
    void restoresEntityDataReadsInLegacyHelpersWithoutRewritingHiddenFields() {
        String entity = "net/minecraft/world/entity/Entity";
        String data = "Lnet/minecraft/network/syncher/SynchedEntityData;";
        ClassNode legacy = cls("test/LegacyEntity", "net/minecraft/world/entity/animal/Pig");
        ClassNode hiding = cls("test/HidingEntity", legacy.name);
        hiding.fields.add(new org.objectweb.asm.tree.FieldNode(ACC_PRIVATE, "entityData", data, null, null));
        for (ClassNode node : List.of(legacy, hiding)) {
            MethodNode read = method(node, ACC_PUBLIC, "readData", "()" + data);
            read.instructions.add(new VarInsnNode(ALOAD, 0));
            read.instructions.add(new FieldInsnNode(GETFIELD, node.name, "entityData", data));
            read.instructions.add(new InsnNode(ARETURN));
        }
        MethodNode getter = method(legacy, ACC_PUBLIC, "readViaGetter", "()" + data);
        getter.instructions.add(new VarInsnNode(ALOAD, 0));
        getter.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, entity, "getEntityData", "()" + data, false));
        getter.instructions.add(new InsnNode(ARETURN));

        apply(legacy, hiding);
        assertNotNull(find(legacy.methods.getFirst(), MIGRATE + "MigrateContext", "entityData"));
        assertNull(find(hiding.methods.getFirst(), MIGRATE + "MigrateContext", "entityData"));
        assertNotNull(find(getter, MIGRATE + "MigrateContext", "getEntityData"));
    }

    @Test
    void constructorBecomesFactoryCall() {
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "make", "(L" + ME + ";)L" + MEI + ";");
        m.instructions.add(new TypeInsnNode(NEW, MEI));
        m.instructions.add(new InsnNode(DUP));
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new org.objectweb.asm.tree.IntInsnNode(BIPUSH, 20));
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, MEI, "<init>", "(L" + ME + ";II)V", false));
        m.instructions.add(new InsnNode(ARETURN));
        Mc1201Migration.Counts counts = apply(c);
        assertEquals(1, counts.constructors);
        MethodInsnNode call = find(m, MIGRATE + "HolderCompat", "newEffect");
        assertNotNull(call);
        assertEquals(INVOKESTATIC, call.getOpcode());
        assertEquals("(L" + ME + ";II)L" + MEI + ";", call.desc);
        for (AbstractInsnNode in : m.instructions) assertFalse(in instanceof TypeInsnNode, "NEW and DUP are gone");
    }

    @Test
    void mobBucketConstructorBecomesLegacyFactoryCall() {
        String mobBucket = "net/minecraft/world/item/MobBucketItem";
        String supplier = "java/util/function/Supplier";
        String properties = "net/minecraft/world/item/Item$Properties";
        String oldDesc = "(L" + supplier + ";L" + supplier + ";L" + supplier + ";L" + properties + ";)V";
        String factoryDesc = "(L" + supplier + ";L" + supplier + ";L" + supplier + ";L" + properties + ";)L" + mobBucket + ";";

        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "make", factoryDesc);
        m.instructions.add(new TypeInsnNode(NEW, mobBucket));
        m.instructions.add(new InsnNode(DUP));
        for (int i = 0; i < 4; i++) m.instructions.add(new VarInsnNode(ALOAD, i));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, mobBucket, "<init>", oldDesc, false));
        m.instructions.add(new InsnNode(ARETURN));
        m.maxLocals = 4;
        m.maxStack = 6;

        assertEquals(1, apply(c).constructors);
        MethodInsnNode factory = find(m, MIGRATE + "LegacyMobBucketItem", "create");
        assertNotNull(factory);
        assertEquals(INVOKESTATIC, factory.getOpcode());
        assertEquals(factoryDesc, factory.desc);
        for (AbstractInsnNode in : m.instructions) {
            assertFalse(in instanceof TypeInsnNode, "the original NEW must be replaced by the factory");
            assertFalse(in.getOpcode() == DUP, "the constructor's DUP must be removed with NEW");
        }
    }

    @Test
    void mobBucketSubclassUsesLegacyStandInForItsSupplierSuperConstructor() {
        String mobBucket = "net/minecraft/world/item/MobBucketItem";
        String standIn = MIGRATE + "LegacyMobBucketItem";
        String supplier = "java/util/function/Supplier";
        String properties = "net/minecraft/world/item/Item$Properties";
        String desc = "(L" + supplier + ";L" + supplier + ";L" + supplier + ";L" + properties + ";)V";

        ClassNode c = cls("test/FishBucket", mobBucket);
        MethodNode init = method(c, ACC_PUBLIC, "<init>", desc);
        init.instructions.add(new VarInsnNode(ALOAD, 0));
        for (int i = 1; i <= 4; i++) init.instructions.add(new VarInsnNode(ALOAD, i));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL, mobBucket, "<init>", desc, false));
        init.instructions.add(new InsnNode(RETURN));
        init.maxLocals = 5;
        init.maxStack = 5;

        assertEquals(0, apply(c).constructors, "the supplier super call stays a constructor call on the stand-in");
        assertEquals(standIn, c.superName);
        MethodInsnNode superCall = find(init, standIn, "<init>");
        assertNotNull(superCall);
        assertEquals(INVOKESPECIAL, superCall.getOpcode());
        assertEquals(desc, superCall.desc);
    }

    @Test
    void legacyAabbBlockPosConstructorBecomesCompatFactoryCall() {
        String pos = "net/minecraft/core/BlockPos";
        String aabb = "net/minecraft/world/phys/AABB";
        String constructor = "(L" + pos + ";L" + pos + ";)V";
        ClassNode c = cls("test/AabbCalls", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "bounds",
                "(L" + pos + ";L" + pos + ";)L" + aabb + ";");
        m.instructions.add(new TypeInsnNode(NEW, aabb));
        m.instructions.add(new InsnNode(DUP));
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, aabb, "<init>", constructor, false));
        m.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(c).constructors);

        MethodInsnNode factory = find(m, MIGRATE + "MiscCompat", "newAabb");
        assertNotNull(factory);
        assertEquals(INVOKESTATIC, factory.getOpcode());
        assertEquals("(L" + pos + ";L" + pos + ";)L" + aabb + ";", factory.desc);
        assertNull(find(m, aabb, "<init>"), "the removed target constructor must not remain");
        for (AbstractInsnNode in : m.instructions) {
            if (in instanceof TypeInsnNode type && type.getOpcode() == NEW) {
                assertFalse(type.desc.equals(aabb), "the AABB allocation is replaced by the factory call");
            }
        }
        verify(c);
    }

    @Test
    void holderFieldIsUnwrapped() {
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "poison", "()L" + ME + ";");
        m.instructions.add(new FieldInsnNode(GETSTATIC, "net/minecraft/world/effect/MobEffects", "POISON", "L" + ME + ";"));
        m.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(c).fields);
        FieldInsnNode f = (FieldInsnNode) m.instructions.getFirst();
        assertEquals("Lnet/minecraft/core/Holder;", f.desc);
        assertEquals("value", ((MethodInsnNode) f.getNext()).name);
        assertEquals(CHECKCAST, f.getNext().getNext().getOpcode());
    }

    @Test
    void removedConventionTagFieldBecomesNameLookup() {
        ClassNode c = cls("test/Mod", "java/lang/Object");
        String tag = "Lnet/minecraft/tags/TagKey;";
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "pane", "()" + tag);
        m.instructions.add(new FieldInsnNode(GETSTATIC, "net/neoforged/neoforge/common/Tags$Items", "GLASS_PANES_RED", tag));
        m.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(c).fields);
        assertEquals("GLASS_PANES_RED", ((org.objectweb.asm.tree.LdcInsnNode) m.instructions.getFirst()).cst);
        MethodInsnNode call = (MethodInsnNode) m.instructions.getFirst().getNext();
        assertEquals(MIGRATE + "TagStandIns1201", call.owner);
        assertEquals("itemTag", call.name);
        assertEquals("(Ljava/lang/String;)" + tag, call.desc);
    }

    @Test
    void animalFoodFieldIsReadFromTheTagAndWrittenThroughTheHelper() {
        String ing = "Lnet/minecraft/world/item/crafting/Ingredient;";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "add", "()V");
        m.instructions.add(new FieldInsnNode(GETSTATIC, "net/minecraft/world/entity/animal/Chicken", "FOOD_ITEMS", ing));
        m.instructions.add(new FieldInsnNode(PUTSTATIC, "net/minecraft/world/entity/animal/Chicken", "FOOD_ITEMS", ing));
        m.instructions.add(new InsnNode(RETURN));
        assertEquals(2, apply(c).fields);
        MethodInsnNode read = (MethodInsnNode) m.instructions.getFirst();
        assertEquals(MIGRATE + "AnimalFood1201", read.owner);
        assertEquals("chicken", read.name);
        MethodInsnNode write = (MethodInsnNode) read.getNext();
        assertEquals("setChicken", write.name);
        assertEquals("(" + ing + ")V", write.desc);
    }

    @Test
    void onArmorTickOverrideGetsAGuardedInventoryTickBridge() {
        String armorTick = "(L" + STACK + ";Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;)V";
        ClassNode c = cls("test/Boots", "net/minecraft/world/item/ArmorItem");
        MethodNode old = method(c, ACC_PUBLIC, "onArmorTick", armorTick);
        old.instructions.add(new InsnNode(RETURN));
        assertEquals(1, apply(c).bridges);
        MethodNode bridge = findDeclared(c, "inventoryTick", "(L" + STACK + ";Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V");
        assertNotNull(bridge);
        assertNotNull(find(bridge, MIGRATE + "Round9Compat", "wornBy"));
        assertNotNull(find(bridge, "test/Boots", "onArmorTick"));
        boolean guarded = false;
        for (AbstractInsnNode in : bridge.instructions) guarded |= in.getOpcode() == IFNULL;
        assertTrue(guarded);
    }

    @Test
    void dropCustomDeathLootSuperCallGetsTheServerLevel() {
        String oldDesc = "(Lnet/minecraft/world/damagesource/DamageSource;IZ)V";
        ClassNode c = cls("test/Rat", "net/minecraft/world/entity/monster/Monster");
        MethodNode m = method(c, ACC_PROTECTED, "dropCustomDeathLoot", oldDesc);
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new VarInsnNode(ILOAD, 2));
        m.instructions.add(new VarInsnNode(ILOAD, 3));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, "net/minecraft/world/entity/monster/Monster", "dropCustomDeathLoot", oldDesc, false));
        m.instructions.add(new InsnNode(RETURN));
        apply(c);
        MethodInsnNode call = find(m, "net/minecraft/world/entity/monster/Monster", "dropCustomDeathLoot");
        assertEquals("(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V", call.desc);
        assertNotNull(find(m, MIGRATE + "Round9Compat", "serverLevelOf"));
    }

    @Test
    void bufferSourceSuperConstructorTakesByteBuffers() {
        ClassNode c = cls("test/Ghost", "net/minecraft/client/renderer/MultiBufferSource$BufferSource");
        MethodNode m = method(c, ACC_PUBLIC, "<init>", "()V");
        String legacy = "L" + MIGRATE + "CompatBufferBuilder;";
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new org.objectweb.asm.tree.InsnNode(ACONST_NULL));
        m.instructions.add(new InsnNode(ACONST_NULL));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, "net/minecraft/client/renderer/MultiBufferSource$BufferSource", "<init>", "(" + legacy + "Ljava/util/Map;)V", false));
        m.instructions.add(new InsnNode(RETURN));
        apply(c);
        MethodInsnNode ctor = find(m, "net/minecraft/client/renderer/MultiBufferSource$BufferSource", "<init>");
        assertEquals("(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;Ljava/util/SequencedMap;)V", ctor.desc);
    }

    @Test
    void droppedInstanceFieldBecomesHelperCalls() {
        String opts = "net/minecraft/client/Options";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "toggle", "(L" + opts + ";)V");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new FieldInsnNode(GETFIELD, opts, "renderDebug", "Z"));
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new InsnNode(IXOR));
        m.instructions.add(new FieldInsnNode(PUTFIELD, opts, "renderDebug", "Z"));
        m.instructions.add(new InsnNode(RETURN));
        assertEquals(2, apply(c).fields);
        MethodInsnNode get = find(m, MIGRATE + "ClientCompat", "getRenderDebug");
        MethodInsnNode set = find(m, MIGRATE + "ClientCompat", "setRenderDebug");
        assertNotNull(get);
        assertNotNull(set);
        assertEquals("(L" + opts + ";)Z", get.desc);
        assertEquals("(L" + opts + ";Z)V", set.desc);
    }

    @Test
    void cauldronMapFieldIsUnwrappedAndRecipeRemainderIsConverted() {
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "water", "()Ljava/util/Map;");
        m.instructions.add(new FieldInsnNode(GETSTATIC, "net/minecraft/core/cauldron/CauldronInteraction", "WATER", "Ljava/util/Map;"));
        m.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(c).fields);
        FieldInsnNode f = (FieldInsnNode) m.instructions.getFirst();
        assertEquals("Lnet/minecraft/core/cauldron/CauldronInteraction$InteractionMap;", f.desc);
        assertNotNull(find(m, MIGRATE + "MiscCompat", "cauldronMap"));

        ClassNode r = cls("test/Rec", "java/lang/Object");
        MethodNode n = method(r, ACC_PUBLIC | ACC_STATIC, "rest", "(Lnet/minecraft/world/item/crafting/CraftingRecipe;Lnet/minecraft/world/Container;)Lnet/minecraft/core/NonNullList;");
        n.instructions.add(new VarInsnNode(ALOAD, 0));
        n.instructions.add(new VarInsnNode(ALOAD, 1));
        n.instructions.add(new MethodInsnNode(INVOKEINTERFACE, "net/minecraft/world/item/crafting/CraftingRecipe", "getRemainingItems",
                "(Lnet/minecraft/world/Container;)Lnet/minecraft/core/NonNullList;", true));
        n.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(r).calls);
        assertNotNull(find(n, MIGRATE + "RecipeCompat", "getRemainingItems"));
    }

    @Test
    void itemStackNbtCallsGoToTheHelper() {
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "tag", "(L" + STACK + ";)L" + CT + ";");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, STACK, "getOrCreateTag", "()L" + CT + ";", false));
        m.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(c).calls);
        MethodInsnNode call = find(m, MIGRATE + "ItemStackNbt", "getOrCreateTag");
        assertNotNull(call);
        assertEquals("(L" + STACK + ";)L" + CT + ";", call.desc);
    }

    @Test
    void callOnAModSubclassOfMinecraftIsFoundThroughTheHierarchy() {
        // a call through a subclass of the declaring class (Player.hasEffect is LivingEntity's)
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "has", "(Lnet/minecraft/world/entity/player/Player;L" + ME + ";)Z");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "net/minecraft/world/entity/player/Player", "hasEffect", "(L" + ME + ";)Z", false));
        m.instructions.add(new InsnNode(IRETURN));
        assertEquals(1, apply(c).calls);
        MethodInsnNode call = find(m, MIGRATE + "HolderCompat", "hasEffect");
        assertNotNull(call);
        assertEquals("(Lnet/minecraft/world/entity/LivingEntity;L" + ME + ";)Z", call.desc);
    }

    @Test
    void legacyAbstractWidgetNarrationOverridesUseTheNewWidgetHook() {
        String selectionList = "net/minecraft/client/gui/components/AbstractSelectionList";
        ClassNode list = cls("test/LegacyList", selectionList);
        String descriptor = "(Lnet/minecraft/client/gui/narration/NarrationElementOutput;)V";
        MethodNode legacy = method(list, ACC_PUBLIC, "updateNarration", descriptor);
        legacy.instructions.add(new InsnNode(RETURN));
        legacy.maxStack = 0;
        legacy.maxLocals = 2;

        Mc1201Migration.Counts counts = apply(list);
        assertEquals(1, counts.widgetNarrationOverrides);
        assertNull(findDeclared(list, "updateNarration", descriptor));
        MethodNode modern = findDeclared(list, "updateWidgetNarration", descriptor);
        assertNotNull(modern);
        assertEquals(ACC_PUBLIC, modern.access & (ACC_PUBLIC | ACC_PROTECTED | ACC_PRIVATE));
        assertEquals(0, Mc1201Migration.apply(list, hierarchy(list)).widgetNarrationOverrides,
                "the widget narration migration must be idempotent");
    }

    @Test
    void unrelatedNonWidgetNarrationMethodsAreNotRenamed() {
        ClassNode other = cls("test/OtherNarratable", "java/lang/Object");
        String descriptor = "(Lnet/minecraft/client/gui/narration/NarrationElementOutput;)V";
        MethodNode legacy = method(other, ACC_PUBLIC, "updateNarration", descriptor);
        legacy.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(other);
        assertEquals(0, counts.widgetNarrationOverrides);
        assertNotNull(findDeclared(other, "updateNarration", descriptor));
        assertNull(findDeclared(other, "updateWidgetNarration", descriptor));
    }

    @Test
    void legacySelectionListSetLeftPosCallsUseTheWidgetXSetter() {
        String selectionList = "net/minecraft/client/gui/components/AbstractSelectionList";
        ClassNode list = cls("test/MySelectionList", selectionList);
        ClassNode caller = cls("test/Caller", "java/lang/Object");
        MethodNode move = method(caller, ACC_PUBLIC | ACC_STATIC, "move", "(Ltest/MySelectionList;I)V");
        move.instructions.add(new VarInsnNode(ALOAD, 0));
        move.instructions.add(new VarInsnNode(ILOAD, 1));
        move.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "test/MySelectionList",
                "setLeftPos", "(I)V", false));
        move.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(list, caller);
        assertEquals(1, counts.selectionListPositionCalls);
        assertNotNull(find(move, "test/MySelectionList", "setX"));
        assertNull(find(move, "test/MySelectionList", "setLeftPos"));
    }

    @Test
    void legacySelectionListPositionMigrationAlsoRecognizesObjectSelectionListSubclasses() {
        String selectionList = "net/minecraft/client/gui/components/AbstractSelectionList";
        String objectSelectionList = "net/minecraft/client/gui/components/ObjectSelectionList";
        ClassNode list = cls("test/NeoForgeList", objectSelectionList);
        ClassNode objectListBase = cls(objectSelectionList, selectionList);
        ClassNode caller = cls("test/Caller", "java/lang/Object");
        MethodNode move = method(caller, ACC_PUBLIC | ACC_STATIC, "move", "(Ltest/NeoForgeList;I)V");
        move.instructions.add(new VarInsnNode(ALOAD, 0));
        move.instructions.add(new VarInsnNode(ILOAD, 1));
        move.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "test/NeoForgeList",
                "setLeftPos", "(I)V", false));
        move.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(objectListBase, list, caller);
        assertEquals(1, counts.selectionListPositionCalls);
        assertNotNull(find(move, "test/NeoForgeList", "setX"));
        assertNull(find(move, "test/NeoForgeList", "setLeftPos"));
    }

    @Test
    void unrelatedSetLeftPosMethodIsNotRenamed() {
        ClassNode other = cls("test/Other", "java/lang/Object");
        ClassNode caller = cls("test/Caller", "java/lang/Object");
        MethodNode move = method(caller, ACC_PUBLIC | ACC_STATIC, "move", "(Ltest/Other;I)V");
        move.instructions.add(new VarInsnNode(ALOAD, 0));
        move.instructions.add(new VarInsnNode(ILOAD, 1));
        move.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "test/Other",
                "setLeftPos", "(I)V", false));
        move.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(other, caller);
        assertEquals(0, counts.selectionListPositionCalls);
        assertNotNull(find(move, "test/Other", "setLeftPos"));
        assertNull(find(move, "test/Other", "setX"));
    }

    @Test
    void legacyPostChainAddPassKeepsNearestNeighborFiltering() {
        String postChain = "net/minecraft/client/renderer/PostChain";
        String renderTarget = "com/mojang/blaze3d/pipeline/RenderTarget";
        String postPass = "net/minecraft/client/renderer/PostPass";
        String oldDesc = "(Ljava/lang/String;L" + renderTarget + ";L" + renderTarget + ";)L" + postPass + ";";
        String newDesc = "(Ljava/lang/String;L" + renderTarget + ";L" + renderTarget + ";Z)L" + postPass + ";";

        ClassNode c = cls("test/CrispPostPass", "java/lang/Object");
        MethodNode add = method(c, ACC_PUBLIC | ACC_STATIC, "add",
                "(L" + postChain + ";Ljava/lang/String;L" + renderTarget + ";L" + renderTarget + ";)L" + postPass + ";");
        add.maxLocals = 4;
        add.maxStack = 4;
        add.instructions.add(new VarInsnNode(ALOAD, 0));
        add.instructions.add(new VarInsnNode(ALOAD, 1));
        add.instructions.add(new VarInsnNode(ALOAD, 2));
        add.instructions.add(new VarInsnNode(ALOAD, 3));
        add.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, postChain, "addPass", oldDesc, false));
        add.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(c).calls);
        MethodInsnNode call = find(add, postChain, "addPass");
        assertNotNull(call);
        assertEquals(newDesc, call.desc);
        assertEquals(ICONST_0, call.getPrevious().getOpcode(),
                "the 1.20.1 PostPass default is nearest-neighbor filtering");
        verify(c);
    }

    @Test
    void legacyPostChainConstructorUsesResourceProviderDescriptor() {
        String postChain = "net/minecraft/client/renderer/PostChain";
        String textureManager = "net/minecraft/client/renderer/texture/TextureManager";
        String resourceManager = "net/minecraft/server/packs/resources/ResourceManager";
        String resourceProvider = "net/minecraft/server/packs/resources/ResourceProvider";
        String renderTarget = "com/mojang/blaze3d/pipeline/RenderTarget";
        String resourceLocation = "net/minecraft/resources/ResourceLocation";
        String oldDesc = "(L" + textureManager + ";L" + resourceManager + ";L" + renderTarget + ";L" + resourceLocation + ";)V";
        String newDesc = "(L" + textureManager + ";L" + resourceProvider + ";L" + renderTarget + ";L" + resourceLocation + ";)V";

        ClassNode c = cls("test/LegacyPostChainFactory", "java/lang/Object");
        MethodNode create = method(c, ACC_PUBLIC | ACC_STATIC, "create",
                "(L" + textureManager + ";L" + resourceManager + ";L" + renderTarget + ";L" + resourceLocation + ";)L" + postChain + ";");
        create.maxLocals = 4;
        create.maxStack = 6;
        create.instructions.add(new TypeInsnNode(NEW, postChain));
        create.instructions.add(new InsnNode(DUP));
        create.instructions.add(new VarInsnNode(ALOAD, 0));
        create.instructions.add(new VarInsnNode(ALOAD, 1));
        create.instructions.add(new VarInsnNode(ALOAD, 2));
        create.instructions.add(new VarInsnNode(ALOAD, 3));
        create.instructions.add(new MethodInsnNode(INVOKESPECIAL, postChain, "<init>", oldDesc, false));
        create.instructions.add(new InsnNode(ARETURN));

        apply(c);
        MethodInsnNode constructor = find(create, postChain, "<init>");
        assertNotNull(constructor);
        assertEquals(newDesc, constructor.desc);
        verify(c);
    }

    @Test
    void directMinecraftCallsUseRenamedMemberTable() {
        String gameRenderer = "net/minecraft/client/renderer/GameRenderer";
        String shaderInstance = "net/minecraft/client/renderer/ShaderInstance";
        String desc = "()L" + shaderInstance + ";";
        ClassNode c = cls("test/PalladiumIcon", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "shader", desc);
        m.instructions.add(new MethodInsnNode(INVOKESTATIC, gameRenderer, "getPositionColorTexShader", desc, false));
        m.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(c).calls);
        assertNotNull(find(m, gameRenderer, "getPositionTexColorShader"),
                "the 1.20.1 shader getter must be renamed to its 1.21.1 equivalent");
        verify(c);
    }

    @Test
    void legacyScoreboardQueriesUseThe1_21_1ScoreHolderApi() {
        String scoreboard = "net/minecraft/world/scores/Scoreboard";
        String objective = "net/minecraft/world/scores/Objective";
        ClassNode c = cls("test/ScoreboardCalls", "java/lang/Object");

        MethodNode has = method(c, ACC_PUBLIC | ACC_STATIC, "hasScore",
                "(L" + scoreboard + ";Ljava/lang/String;L" + objective + ";)Z");
        has.instructions.add(new VarInsnNode(ALOAD, 0));
        has.instructions.add(new VarInsnNode(ALOAD, 1));
        has.instructions.add(new VarInsnNode(ALOAD, 2));
        has.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, scoreboard, "hasPlayerScore",
                "(Ljava/lang/String;L" + objective + ";)Z", false));
        has.instructions.add(new InsnNode(IRETURN));

        MethodNode scores = method(c, ACC_PUBLIC | ACC_STATIC, "scores",
                "(L" + scoreboard + ";Ljava/lang/String;)Ljava/util/Map;");
        scores.instructions.add(new VarInsnNode(ALOAD, 0));
        scores.instructions.add(new VarInsnNode(ALOAD, 1));
        scores.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, scoreboard, "getPlayerScores",
                "(Ljava/lang/String;)Ljava/util/Map;", false));
        scores.instructions.add(new InsnNode(ARETURN));

        assertEquals(2, apply(c).calls);

        MethodInsnNode hasHelper = find(has, MIGRATE + "MiddleCompat", "hasPlayerScore");
        assertNotNull(hasHelper);
        assertEquals(INVOKESTATIC, hasHelper.getOpcode());
        assertEquals("(L" + scoreboard + ";Ljava/lang/String;L" + objective + ";)Z", hasHelper.desc);

        MethodInsnNode scoresHelper = find(scores, MIGRATE + "MiddleCompat", "playerScores");
        assertNotNull(scoresHelper);
        assertEquals(INVOKESTATIC, scoresHelper.getOpcode());
        assertEquals("(L" + scoreboard + ";Ljava/lang/String;)Ljava/util/Map;", scoresHelper.desc);
        verify(c);
    }

    @Test
    void aMethodOfTheModKeepsItsSignature() {
        // the mod's own getTag() on its own class must not be sent to the ItemStack helper
        ClassNode holder = cls("test/MyStack", "java/lang/Object");
        method(holder, ACC_PUBLIC, "getTag", "()L" + CT + ";").instructions.add(new InsnNode(ACONST_NULL));
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "tag", "(Ltest/MyStack;)L" + CT + ";");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "test/MyStack", "getTag", "()L" + CT + ";", false));
        m.instructions.add(new InsnNode(ARETURN));
        assertEquals(0, apply(holder, c).calls);
        assertNull(find(m, MIGRATE + "ItemStackNbt", "getTag"));
    }

    @Test
    void modMethodShadowingAnItemStackMethodOnASubclassIsKept() {
        // a mod subclass of Item that declares getMaxDamage() keeps it; Item's own is redirected
        ClassNode item = cls("test/MyItem", "net/minecraft/world/item/Item");
        MethodNode own = method(item, ACC_PUBLIC, "getMaxDamage", "()I");
        own.instructions.add(new InsnNode(ICONST_1));
        own.instructions.add(new InsnNode(IRETURN));
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "max", "(Ltest/MyItem;Lnet/minecraft/world/item/Item;)I");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "test/MyItem", "getMaxDamage", "()I", false));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "net/minecraft/world/item/Item", "getMaxDamage", "()I", false));
        m.instructions.add(new InsnNode(IADD));
        m.instructions.add(new InsnNode(IRETURN));
        assertEquals(1, apply(item, c).calls);
        assertNotNull(find(m, "test/MyItem", "getMaxDamage"));
        assertNotNull(find(m, MIGRATE + "MiscCompat", "getMaxDamage"));
    }

    @Test
    void blockEntityGetUpdateTagSuperCallDoesNotRedispatchThroughTheTranslatedOverride() {
        ClassNode c = cls("test/DiamondBlockEntity", BE);
        MethodNode legacyOverride = method(c, ACC_PUBLIC, "getUpdateTag", "()L" + CT + ";");
        legacyOverride.instructions.add(new VarInsnNode(ALOAD, 0));
        legacyOverride.instructions.add(new MethodInsnNode(INVOKESPECIAL, BE, "getUpdateTag", "()L" + CT + ";", false));
        legacyOverride.instructions.add(new InsnNode(ARETURN));

        MethodNode ordinaryCall = method(c, ACC_PUBLIC | ACC_STATIC, "ordinaryUpdateTag", "(L" + BE + ";)L" + CT + ";");
        ordinaryCall.instructions.add(new VarInsnNode(ALOAD, 0));
        ordinaryCall.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, BE, "getUpdateTag", "()L" + CT + ";", false));
        ordinaryCall.instructions.add(new InsnNode(ARETURN));

        Mc1201Migration.Counts counts = apply(c);
        assertEquals(2, counts.calls);

        MethodInsnNode superCall = find(legacyOverride, MIGRATE + "MiddleCompat", "getUpdateTagSuper");
        assertNotNull(superCall);
        assertEquals(INVOKESTATIC, superCall.getOpcode());
        assertEquals("(L" + BE + ";)L" + CT + ";", superCall.desc);
        assertNull(find(legacyOverride, MIGRATE + "MiddleCompat", "getUpdateTag"));

        MethodInsnNode virtualCall = find(ordinaryCall, MIGRATE + "MiddleCompat", "getUpdateTag");
        assertNotNull(virtualCall);
        assertEquals(INVOKESTATIC, virtualCall.getOpcode());
        assertNull(find(ordinaryCall, MIGRATE + "MiddleCompat", "getUpdateTagSuper"));
        verify(c);
    }

    @Test
    void blockEntityOverrideGetsABridgeAndSuperCallsGetTheProvider() {
        ClassNode c = cls("test/MyBE", BE);
        MethodNode load = method(c, ACC_PUBLIC, "load", "(L" + CT + ";)V");
        load.instructions.add(new VarInsnNode(ALOAD, 0));
        load.instructions.add(new VarInsnNode(ALOAD, 1));
        load.instructions.add(new MethodInsnNode(INVOKESPECIAL, BE, "load", "(L" + CT + ";)V", false));
        load.instructions.add(new InsnNode(RETURN));
        MethodNode save = method(c, ACC_PROTECTED, "saveAdditional", "(L" + CT + ";)V");
        save.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(c);
        assertEquals(2, counts.bridges);
        assertEquals(1, counts.providerCalls);

        // the super call now passes the provider and calls the 1.21.1 method
        MethodInsnNode sup = find(load, BE, "loadAdditional");
        assertNotNull(sup);
        assertEquals("(L" + CT + ";L" + PROVIDER + ";)V", sup.desc);
        assertNotNull(find(load, MIGRATE + "MigrateContext", "provider"));

        // the bridge: remembers the provider, calls the mod's load
        MethodNode bridge = null;
        for (MethodNode m : c.methods) if (m.name.equals("loadAdditional")) bridge = m;
        assertNotNull(bridge);
        assertEquals("(L" + CT + ";L" + PROVIDER + ";)V", bridge.desc);
        assertNotNull(find(bridge, MIGRATE + "MigrateContext", "remember"));
        MethodInsnNode back = find(bridge, "test/MyBE", "load");
        assertNotNull(back);
        assertEquals(INVOKEVIRTUAL, back.getOpcode());
        assertEquals("(L" + CT + ";)V", back.desc);
        verify(c);
    }

    @Test
    void directVirtualMobFinalizeSpawnCallsUseTheScopedSpawnHelper() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String helperDesc = "(L" + mob + ";L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData
                + ";L" + CT + ";)L" + spawnData + ";";

        ClassNode caller = cls("test/DirectMobSpawnCaller", "java/lang/Object");
        MethodNode invoke = method(caller, ACC_PUBLIC | ACC_STATIC, "invoke",
                "(L" + mob + ";L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT + ";)L"
                        + spawnData + ";");
        for (int i = 0; i <= 5; i++) invoke.instructions.add(new VarInsnNode(ALOAD, i));
        invoke.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, mob, "finalizeSpawn", oldDesc, false));
        invoke.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(caller).calls);
        MethodInsnNode helper = find(invoke, MIGRATE + "SpawnCompat", "finalizeSpawn");
        assertNotNull(helper);
        assertEquals(INVOKESTATIC, helper.getOpcode());
        assertEquals(helperDesc, helper.desc);
        assertNull(find(invoke, mob, "finalizeSpawn"));
        verify(caller);
    }

    @Test
    void virtualMobFinalizeSpawnMethodReferencesUseTheScopedSpawnHelper() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String helperDesc = "(L" + mob + ";L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData
                + ";L" + CT + ";)L" + spawnData + ";";

        ClassNode caller = cls("test/MobSpawnMethodReference", "java/lang/Object");
        MethodNode method = method(caller, ACC_PUBLIC | ACC_STATIC, "make", "()Ljava/lang/Object;");
        Handle bootstrap = new Handle(
                H_INVOKESTATIC,
                "java/lang/invoke/LambdaMetafactory",
                "metafactory",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                        + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                        + "Ljava/lang/invoke/CallSite;",
                false);
        Handle legacyReference = new Handle(H_INVOKEVIRTUAL, mob, "finalizeSpawn", oldDesc, false);
        InvokeDynamicInsnNode indy = new InvokeDynamicInsnNode(
                "apply",
                "()Ljava/lang/Object;",
                bootstrap,
                Type.getMethodType("()Ljava/lang/Object;"),
                legacyReference,
                Type.getMethodType("()Ljava/lang/Object;"));
        method.instructions.add(indy);
        method.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(caller).calls);
        assertTrue(indy.bsmArgs[1] instanceof Handle);
        Handle migrated = (Handle) indy.bsmArgs[1];
        assertEquals(H_INVOKESTATIC, migrated.getTag());
        assertEquals(MIGRATE + "SpawnCompat", migrated.getOwner());
        assertEquals("finalizeSpawn", migrated.getName());
        assertEquals(helperDesc, migrated.getDesc());
        verify(caller);
    }

    @Test
    void superMobFinalizeSpawnKeepsInvokespecialAndDropsOnlyTheRemovedTag() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String newDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";)L" + spawnData + ";";

        ClassNode child = cls("test/SuperMobSpawnCaller", mob);
        MethodNode invoke = method(child, ACC_PUBLIC, "invoke",
                "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT + ";)L" + spawnData + ";");
        invoke.instructions.add(new VarInsnNode(ALOAD, 0));
        for (int i = 1; i <= 5; i++) invoke.instructions.add(new VarInsnNode(ALOAD, i));
        invoke.instructions.add(new MethodInsnNode(INVOKESPECIAL, mob, "finalizeSpawn", oldDesc, false));
        invoke.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(child).calls);
        MethodInsnNode call = find(invoke, mob, "finalizeSpawn");
        assertNotNull(call);
        assertEquals(INVOKESPECIAL, call.getOpcode(), "super dispatch must remain non-virtual");
        assertEquals(newDesc, call.desc);
        assertEquals(POP, call.getPrevious().getOpcode(), "only the legacy CompoundTag argument is removed");
        assertNull(find(invoke, MIGRATE + "SpawnCompat", "finalizeSpawn"));
        verify(child);
    }

    @Test
    void explicitEntityTypeCreateAndSpawnOverloadsUseTagPreservingAdapters() {
        String entityType = "net/minecraft/world/entity/EntityType";
        String serverLevel = "net/minecraft/server/level/ServerLevel";
        String consumer = "java/util/function/Consumer";
        String pos = "net/minecraft/core/BlockPos";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String oldDesc = "(L" + serverLevel + ";L" + CT + ";L" + consumer + ";L" + pos + ";L" + spawnType
                + ";ZZ)Lnet/minecraft/world/entity/Entity;";
        String helperDesc = "(L" + entityType + ";L" + serverLevel + ";L" + CT + ";L" + consumer + ";L" + pos
                + ";L" + spawnType + ";ZZ)Lnet/minecraft/world/entity/Entity;";

        ClassNode caller = cls("test/ExplicitEntityTypeCalls", "java/lang/Object");
        MethodNode create = method(caller, ACC_PUBLIC | ACC_STATIC, "create",
                "(L" + entityType + ";L" + serverLevel + ";L" + CT + ";L" + consumer + ";L" + pos + ";L" + spawnType + ";ZZ)Lnet/minecraft/world/entity/Entity;");
        MethodNode spawn = method(caller, ACC_PUBLIC | ACC_STATIC, "spawn",
                "(L" + entityType + ";L" + serverLevel + ";L" + CT + ";L" + consumer + ";L" + pos + ";L" + spawnType + ";ZZ)Lnet/minecraft/world/entity/Entity;");
        for (MethodNode method : List.of(create, spawn)) {
            for (int i = 0; i <= 7; i++) {
                Type argument = Type.getArgumentTypes(method.desc)[i];
                method.instructions.add(new VarInsnNode(argument.getOpcode(ILOAD), new int[] {0,1,2,3,4,5,6,7}[i]));
            }
            method.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, entityType,
                    method.name, oldDesc, false));
            method.instructions.add(new InsnNode(ARETURN));
        }

        assertEquals(2, apply(caller).calls);
        MethodInsnNode createAdapter = find(create, MIGRATE + "EntityTypeCompat", "create");
        MethodInsnNode spawnAdapter = find(spawn, MIGRATE + "EntityTypeCompat", "spawn");
        assertNotNull(createAdapter);
        assertNotNull(spawnAdapter);
        assertEquals(INVOKESTATIC, createAdapter.getOpcode());
        assertEquals(INVOKESTATIC, spawnAdapter.getOpcode());
        assertEquals(helperDesc, createAdapter.desc);
        assertEquals(helperDesc, spawnAdapter.desc);
        assertNull(find(create, entityType, "create"));
        assertNull(find(spawn, entityType, "spawn"));
        verify(caller);
    }

    @Test
    void legacyMobFinalizeSpawnBridgeReadsTheTagFromThisInstance() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String newDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";)L" + spawnData + ";";
        ClassNode c = cls("test/MyMob", mob);
        MethodNode legacy = method(c, ACC_PUBLIC, "finalizeSpawn", oldDesc);
        legacy.instructions.add(new VarInsnNode(ALOAD, 4));
        legacy.instructions.add(new InsnNode(ARETURN));

        assertEquals(1, apply(c).bridges);

        MethodNode bridge = findDeclared(c, "finalizeSpawn", newDesc);
        assertNotNull(bridge, "a legacy five-argument override needs a target four-argument bridge");
        MethodInsnNode tag = find(bridge, MIGRATE + "SpawnContext", "currentTagFor");
        assertNotNull(tag, "the bridge must query the active tag for this Mob");
        assertEquals(INVOKESTATIC, tag.getOpcode());
        assertEquals("(Ljava/lang/Object;)L" + CT + ";", tag.desc);
        assertEquals(ALOAD, tag.getPrevious().getOpcode());
        assertEquals(0, ((VarInsnNode) tag.getPrevious()).var);

        MethodInsnNode dispatch = find(bridge, c.name, "finalizeSpawn");
        assertNotNull(dispatch);
        assertEquals(INVOKEVIRTUAL, dispatch.getOpcode(), "dispatch must reach the most-derived legacy override");
        assertEquals(oldDesc, dispatch.desc);
        verify(c);
    }

    @Test
    void mobTargetFinalizeSpawnDeclarationFailsEvenWithoutLegacyOverride() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String newDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";)L" + spawnData + ";";

        ClassNode c = cls("test/MyMobWithOnlyTargetShapedOverload", mob);
        MethodNode overload = method(c, ACC_PUBLIC, "finalizeSpawn", newDesc);
        overload.instructions.add(new InsnNode(ACONST_NULL));
        overload.instructions.add(new InsnNode(ARETURN));

        IllegalStateException error = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class, () -> apply(c));
        assertTrue(error.getMessage().contains("four-argument finalizeSpawn declaration"));
        assertTrue(error.getMessage().contains(c.name));
    }

    @Test
    void mobLegacyFinalizeSpawnBridgeFailsWhenBothSignaturesAreDeclaredInOneClass() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String newDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";)L" + spawnData + ";";
        ClassNode c = cls("test/MyMobWithOverload", mob);
        MethodNode legacy = method(c, ACC_PUBLIC, "finalizeSpawn", oldDesc);
        legacy.instructions.add(new InsnNode(ACONST_NULL));
        legacy.instructions.add(new InsnNode(ARETURN));
        MethodNode overload = method(c, ACC_PUBLIC, "finalizeSpawn", newDesc);
        overload.instructions.add(new InsnNode(ACONST_NULL));
        overload.instructions.add(new InsnNode(ARETURN));

        IllegalStateException error = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class, () -> apply(c));
        assertTrue(error.getMessage().contains("four-argument finalizeSpawn declaration"));
        assertTrue(error.getMessage().contains(c.name));
    }

    @Test
    void mobLegacyFinalizeSpawnBridgeFailsWhenPrivateTargetDescriptorOccupiesBridgeSlot() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String newDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";)L" + spawnData + ";";
        ClassNode c = cls("test/MyMobWithPrivateOverload", mob);
        MethodNode legacy = method(c, ACC_PUBLIC, "finalizeSpawn", oldDesc);
        legacy.instructions.add(new InsnNode(ACONST_NULL));
        legacy.instructions.add(new InsnNode(ARETURN));
        MethodNode privateOverload = method(c, ACC_PRIVATE, "finalizeSpawn", newDesc);
        privateOverload.instructions.add(new InsnNode(ACONST_NULL));
        privateOverload.instructions.add(new InsnNode(ARETURN));

        IllegalStateException error = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class, () -> apply(c));
        assertTrue(error.getMessage().contains("four-argument finalizeSpawn declaration"));
        assertTrue(error.getMessage().contains(c.name));
    }

    @Test
    void mobLegacyFinalizeSpawnBridgeFailsWhenTargetShapedOverloadIsInChildClass() {
        String mob = "net/minecraft/world/entity/Mob";
        String level = "net/minecraft/world/level/ServerLevelAccessor";
        String difficulty = "net/minecraft/world/DifficultyInstance";
        String spawnType = "net/minecraft/world/entity/MobSpawnType";
        String spawnData = "net/minecraft/world/entity/SpawnGroupData";
        String oldDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";L" + CT
                + ";)L" + spawnData + ";";
        String newDesc = "(L" + level + ";L" + difficulty + ";L" + spawnType + ";L" + spawnData + ";)L" + spawnData + ";";
        ClassNode parent = cls("test/BaseLegacyMob", mob);
        MethodNode legacy = method(parent, ACC_PUBLIC, "finalizeSpawn", oldDesc);
        legacy.instructions.add(new InsnNode(ACONST_NULL));
        legacy.instructions.add(new InsnNode(ARETURN));
        ClassNode child = cls("test/ChildMobWithOverload", parent.name);
        MethodNode overload = method(child, ACC_PUBLIC, "finalizeSpawn", newDesc);
        overload.instructions.add(new InsnNode(ACONST_NULL));
        overload.instructions.add(new InsnNode(ARETURN));

        IllegalStateException error = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class, () -> apply(parent, child));
        assertTrue(error.getMessage().contains("four-argument finalizeSpawn declaration"));
        assertTrue(error.getMessage().contains(child.name));
    }

    @Test
    void bridgeIsNotAddedWhenTheModAlreadyUsesTheNewSignature() {
        ClassNode c = cls("test/NewBE", BE);
        method(c, ACC_PUBLIC, "load", "(L" + CT + ";)V").instructions.add(new InsnNode(RETURN));
        method(c, ACC_PUBLIC, "loadAdditional", "(L" + CT + ";L" + PROVIDER + ";)V").instructions.add(new InsnNode(RETURN));
        assertEquals(0, apply(c).bridges);
    }

    @Test
    void bridgeNeedsABlockEntityBelow() {
        ClassNode c = cls("test/Plain", "java/lang/Object");
        method(c, ACC_PUBLIC, "load", "(L" + CT + ";)V").instructions.add(new InsnNode(RETURN));
        assertEquals(0, apply(c).bridges);
    }

    @Test
    void blockUseBridgesToUseItemOnWithAResultAdapter() {
        String result = "net/minecraft/world/InteractionResult";
        String desc = "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
                + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)L" + result + ";";
        ClassNode c = cls("test/MyBlock", "net/minecraft/world/level/block/Block");
        MethodNode use = method(c, ACC_PUBLIC, "use", desc);
        use.instructions.add(new InsnNode(ACONST_NULL));
        use.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(c).bridges);
        MethodNode bridge = null;
        for (MethodNode m : c.methods) if (m.name.equals("useItemOn")) bridge = m;
        assertNotNull(bridge);
        assertEquals("(Lnet/minecraft/world/item/ItemStack;" + desc.substring(1, desc.indexOf(')')) + ")Lnet/minecraft/world/ItemInteractionResult;", bridge.desc);
        assertNotNull(find(bridge, MIGRATE + "BridgeHelpers", "toItemResult"));
        verify(c);
    }

    @Test
    void doorConstructorArgumentsAreSwapped() {
        String props = "net/minecraft/world/level/block/state/BlockBehaviour$Properties";
        String type = "net/minecraft/world/level/block/state/properties/BlockSetType";
        String door = "net/minecraft/world/level/block/DoorBlock";
        ClassNode c = cls("test/MyDoor", door);
        MethodNode init = method(c, ACC_PUBLIC, "<init>", "(L" + props + ";L" + type + ";)V");
        init.instructions.add(new VarInsnNode(ALOAD, 0));
        init.instructions.add(new VarInsnNode(ALOAD, 1));
        init.instructions.add(new VarInsnNode(ALOAD, 2));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL, door, "<init>", "(L" + props + ";L" + type + ";)V", false));
        init.instructions.add(new InsnNode(RETURN));
        assertEquals(1, apply(c).constructors);
        MethodInsnNode sup = find(init, door, "<init>");
        assertEquals("(L" + type + ";L" + props + ";)V", sup.desc);
        assertEquals(SWAP, sup.getPrevious().getOpcode());
    }

    @Test
    void armorItemConstructorGetsAHolderAndDurability() {
        String mat = "org/kylepitcock/legacyconnector/v1_20_1/migrate/LegacyArmorMaterial";
        String type = "net/minecraft/world/item/ArmorItem$Type";
        String props = "net/minecraft/world/item/Item$Properties";
        String armor = "net/minecraft/world/item/ArmorItem";
        ClassNode c = cls("test/MyArmor", armor);
        MethodNode init = method(c, ACC_PUBLIC, "<init>", "(L" + mat + ";L" + type + ";L" + props + ";)V");
        init.instructions.add(new VarInsnNode(ALOAD, 0));
        init.instructions.add(new VarInsnNode(ALOAD, 1));
        init.instructions.add(new VarInsnNode(ALOAD, 2));
        init.instructions.add(new VarInsnNode(ALOAD, 3));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL, armor, "<init>", "(L" + mat + ";L" + type + ";L" + props + ";)V", false));
        init.instructions.add(new InsnNode(RETURN));
        init.maxLocals = 4;
        init.maxStack = 4;
        assertEquals(1, apply(c).constructors);
        MethodInsnNode sup = find(init, armor, "<init>");
        assertEquals("(Lnet/minecraft/core/Holder;L" + type + ";L" + props + ";)V", sup.desc);
        MethodInsnNode holder = find(init, MIGRATE + "ArmorCompat", "holder");
        assertNotNull(holder);
        assertEquals("(L" + mat + ";)Lnet/minecraft/core/Holder;", holder.desc);
        MethodInsnNode properties = find(init, MIGRATE + "ArmorCompat", "properties");
        assertNotNull(properties);
        assertEquals("(L" + mat + ";L" + type + ";L" + props + ";)L" + props + ";", properties.desc);
        assertTrue(init.maxLocals >= 7, "three argument spill slots");
    }

    @Test
    void customRecipeDropsItsId() {
        String custom = "net/minecraft/world/item/crafting/CustomRecipe";
        String rl = "net/minecraft/resources/ResourceLocation";
        String cat = "net/minecraft/world/item/crafting/CraftingBookCategory";
        ClassNode c = cls("test/MyRecipe", custom);
        MethodNode init = method(c, ACC_PUBLIC, "<init>", "(L" + rl + ";L" + cat + ";)V");
        init.instructions.add(new VarInsnNode(ALOAD, 0));
        init.instructions.add(new VarInsnNode(ALOAD, 1));
        init.instructions.add(new VarInsnNode(ALOAD, 2));
        init.instructions.add(new MethodInsnNode(INVOKESPECIAL, custom, "<init>", "(L" + rl + ";L" + cat + ";)V", false));
        init.instructions.add(new InsnNode(RETURN));
        apply(c);
        MethodInsnNode sup = find(init, custom, "<init>");
        assertEquals("(L" + cat + ";)V", sup.desc);
        assertEquals(POP, sup.getPrevious().getOpcode());
        assertEquals(SWAP, sup.getPrevious().getPrevious().getOpcode());
    }

    @Test
    void tierImplementationGetsTheBlockTagMethod() {
        ClassNode c = cls("test/MyTier", "java/lang/Object");
        c.interfaces.add("net/minecraft/world/item/Tier");
        MethodNode level = method(c, ACC_PUBLIC, "getLevel", "()I");
        level.instructions.add(new InsnNode(ICONST_2));
        level.instructions.add(new InsnNode(IRETURN));
        assertEquals(1, apply(c).bridges);
        boolean found = false;
        for (var m : c.methods) found |= m.name.equals("getIncorrectBlocksForDrops") && m.desc.equals("()Lnet/minecraft/tags/TagKey;");
        assertTrue(found);
    }

    @Test
    void voidSuperCallThatNowReturnsAValueIsPopped() {
        String block = "net/minecraft/world/level/block/Block";
        String level = "net/minecraft/world/level/Level";
        String pos = "net/minecraft/core/BlockPos";
        String state = "net/minecraft/world/level/block/state/BlockState";
        String player = "net/minecraft/world/entity/player/Player";
        String oldDesc = "(L" + level + ";L" + pos + ";L" + state + ";L" + player + ";)V";
        ClassNode c = cls("test/MyBlock", block);
        MethodNode m = method(c, ACC_PUBLIC, "x", oldDesc);
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        for (int i = 1; i <= 4; i++) m.instructions.add(new VarInsnNode(ALOAD, i));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, block, "playerWillDestroy", oldDesc, false));
        m.instructions.add(new InsnNode(RETURN));
        apply(c);
        MethodInsnNode call = find(m, block, "playerWillDestroy");
        assertEquals("(L" + level + ";L" + pos + ";L" + state + ";L" + player + ";)L" + state + ";", call.desc);
        assertEquals(POP, call.getNext().getOpcode());
    }

    @Test
    void widgetWithBothRenderOverridesKeepsThePreludeAndItsOwnDrawingWithoutRecursion() {
        String button = "net/minecraft/client/gui/components/Button";
        String desc = "(Lnet/minecraft/client/gui/GuiGraphics;IIF)V";
        ClassNode node = cls("test/InventoryTab", button);
        MethodNode render = method(node, ACC_PUBLIC, "render", desc);
        render.instructions.add(new VarInsnNode(ALOAD, 0));
        render.instructions.add(new VarInsnNode(ALOAD, 1));
        render.instructions.add(new VarInsnNode(ILOAD, 2));
        render.instructions.add(new VarInsnNode(ILOAD, 3));
        render.instructions.add(new VarInsnNode(FLOAD, 4));
        render.instructions.add(new MethodInsnNode(INVOKESPECIAL, button, "render", desc, false));
        render.instructions.add(new InsnNode(RETURN));
        render.maxStack = render.maxLocals = 5;
        MethodNode draw = method(node, ACC_PUBLIC, "renderWidget", desc);
        draw.instructions.add(new InsnNode(RETURN));
        draw.maxLocals = 5;

        apply(node);

        assertNull(findDeclared(node, "render", desc));
        assertSame(render, findDeclared(node, "renderWidget", desc));
        assertSame(draw, findDeclared(node, "mcc$legacy$renderWidget", desc));
        assertEquals(INVOKEVIRTUAL, find(render, node.name, draw.name).getOpcode());
        assertNull(find(render, button, "render"));
    }

    @Test
    void overrideOfFinalRenderThroughImageButtonMovesToRenderWidget() {
        String graphics = "net/minecraft/client/gui/GuiGraphics";
        String desc = "(L" + graphics + ";IIF)V";
        ClassNode c = cls("test/ShopButton", "org/kylepitcock/legacyconnector/v1_20_1/migrate/LegacyImageButton");
        MethodNode render = method(c, ACC_PUBLIC, "render", desc);
        for (int i = 0; i < 5; i++) render.instructions.add(new VarInsnNode(i == 2 || i == 3 ? ILOAD : i == 4 ? FLOAD : ALOAD, i));
        render.instructions.add(new MethodInsnNode(INVOKESPECIAL, "org/kylepitcock/legacyconnector/v1_20_1/migrate/LegacyImageButton", "render", desc, false));
        render.instructions.add(new InsnNode(RETURN));
        render.maxStack = 5;
        render.maxLocals = 5;
        apply(c);
        boolean renamed = false;
        for (MethodNode m : c.methods) if (m.name.equals("renderWidget") && m.desc.equals(desc)) renamed = true;
        assertTrue(renamed, "an override through the ImageButton stand-in must still move to renderWidget");
        assertNotNull(find(render, "org/kylepitcock/legacyconnector/v1_20_1/migrate/LegacyImageButton", "renderWidget"), "the super call follows");
    }

    @Test
    void overrideOfFinalAbstractWidgetRenderMovesToRenderWidget() {
        String widget = "net/minecraft/client/gui/components/AbstractWidget";
        String graphics = "net/minecraft/client/gui/GuiGraphics";
        String desc = "(L" + graphics + ";IIF)V";
        ClassNode c = cls("test/RotatingIconButton", widget);

        MethodNode render = method(c, ACC_PUBLIC, "render", desc);
        render.instructions.add(new InsnNode(RETURN));
        render.maxStack = 0;
        render.maxLocals = 5;

        // A same-class virtual call must follow the renamed override too.
        MethodNode invoke = method(c, ACC_PUBLIC, "renderFromCallback", desc);
        invoke.instructions.add(new VarInsnNode(ALOAD, 0));
        invoke.instructions.add(new VarInsnNode(ALOAD, 1));
        invoke.instructions.add(new VarInsnNode(ILOAD, 2));
        invoke.instructions.add(new VarInsnNode(ILOAD, 3));
        invoke.instructions.add(new VarInsnNode(FLOAD, 4));
        invoke.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, c.name, "render", desc, false));
        invoke.instructions.add(new InsnNode(RETURN));
        invoke.maxStack = 5;
        invoke.maxLocals = 5;

        assertEquals(1, apply(c).bridges);

        MethodNode renamed = null;
        for (MethodNode m : c.methods) {
            if (m.name.equals("renderWidget") && m.desc.equals(desc)) renamed = m;
        }
        assertNotNull(renamed, "the old override must use AbstractWidget's 1.21.1 renderWidget hook");
        assertNotNull(find(invoke, c.name, "renderWidget"), "calls to the renamed override must follow it");
        assertNull(find(invoke, c.name, "render"), "the obsolete final render method must not be called");
        verify(c);
    }

    @Test
    void hurtingProjectilePowerFieldsBecomeHelperCalls() {
        String proj = "net/minecraft/world/entity/projectile/AbstractHurtingProjectile";
        ClassNode c = cls("test/Fireball", proj);
        MethodNode m = method(c, ACC_PUBLIC, "aim", "(D)V");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new FieldInsnNode(GETFIELD, "test/Fireball", "xPower", "D"));
        m.instructions.add(new VarInsnNode(DLOAD, 1));
        m.instructions.add(new InsnNode(DADD));
        m.instructions.add(new FieldInsnNode(PUTFIELD, "test/Fireball", "xPower", "D"));
        m.instructions.add(new InsnNode(RETURN));
        assertEquals(2, apply(c).fields);
        MethodInsnNode get = find(m, MIGRATE + "Round10Compat", "getXPower");
        MethodInsnNode set = find(m, MIGRATE + "Round10Compat", "setXPower");
        assertNotNull(get);
        assertNotNull(set);
        assertEquals("(L" + proj + ";)D", get.desc);
        assertEquals("(L" + proj + ";D)V", set.desc);
    }

    @Test
    void particleRenderTypeImplementationGetsTheTesselatorBeginBridge() {
        String type = "net/minecraft/client/particle/ParticleRenderType";
        String builder = MIGRATE + "CompatBufferBuilder";
        String tm = "net/minecraft/client/renderer/texture/TextureManager";
        ClassNode c = cls("test/GlowType", "java/lang/Object");
        c.interfaces.add(type);
        method(c, ACC_PUBLIC, "begin", "(L" + builder + ";L" + tm + ";)V").instructions.add(new InsnNode(RETURN));
        method(c, ACC_PUBLIC, "end", "(Lcom/mojang/blaze3d/vertex/Tesselator;)V").instructions.add(new InsnNode(RETURN));
        assertEquals(1, apply(c).bridges);
        MethodNode bridge = findDeclared(c, "begin", "(Lcom/mojang/blaze3d/vertex/Tesselator;L" + tm + ";)Lcom/mojang/blaze3d/vertex/BufferBuilder;");
        assertNotNull(bridge);
        assertNotNull(find(bridge, builder, "of"));
        assertNotNull(find(bridge, "test/GlowType", "begin"));
        assertNotNull(find(bridge, MIGRATE + "Round10ClientCompat", "particleHandOver"));
        verify(c);
    }

    @Test
    void inheritedPlayerStepHeightSetterUsesTheLivingEntityAttributeAdapter() {
        String player = "net/minecraft/world/entity/player/Player";
        String entityCompat = MIGRATE + "EntityCompat";
        ClassNode c = cls("net/habb/alienevo/aliens/petrosapien/CrystalSurfController", "java/lang/Object");
        MethodNode move = method(c, ACC_PUBLIC | ACC_STATIC, "temporarilyRaiseStepHeight",
                "(L" + player + ";F)V");
        move.instructions.add(new VarInsnNode(ALOAD, 0));
        move.instructions.add(new VarInsnNode(FLOAD, 1));
        move.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, player, "setMaxUpStep", "(F)V", false));
        move.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(c);
        assertEquals(1, counts.calls);
        MethodInsnNode setter = find(move, entityCompat, "setMaxUpStep");
        assertNotNull(setter,
                "the inherited Entity.setMaxUpStep call must route to the STEP_HEIGHT attribute helper");
        assertEquals(INVOKESTATIC, setter.getOpcode());
        assertEquals("(Lnet/minecraft/world/entity/Entity;F)V", setter.desc);
        verify(c);
    }

    @Test
    void particleRenderTypeCallsAndMaxZoomGoToHelpers() {
        String type = "net/minecraft/client/particle/ParticleRenderType";
        String builder = MIGRATE + "CompatBufferBuilder";
        String tm = "net/minecraft/client/renderer/texture/TextureManager";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "go", "(L" + type + ";L" + builder + ";L" + tm + ";Lnet/minecraft/client/Camera;)D");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new VarInsnNode(ALOAD, 2));
        m.instructions.add(new MethodInsnNode(INVOKEINTERFACE, type, "begin", "(L" + builder + ";L" + tm + ";)V", true));
        m.instructions.add(new VarInsnNode(ALOAD, 3));
        m.instructions.add(new org.objectweb.asm.tree.LdcInsnNode(4.0D));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "net/minecraft/client/Camera", "getMaxZoom", "(D)D", false));
        m.instructions.add(new InsnNode(DRETURN));
        assertEquals(2, apply(c).calls);
        assertNotNull(find(m, MIGRATE + "Round10ClientCompat", "particleBegin"));
        assertNotNull(find(m, MIGRATE + "Round10ClientCompat", "cameraMaxZoom"));
    }

    @Test
    void cauldronInteractionImplementationAndLambdaReturnTheItemResult() {
        String cauldron = "net/minecraft/core/cauldron/CauldronInteraction";
        String args = "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
                + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)";
        ClassNode impl = cls("test/Fill", "java/lang/Object");
        impl.interfaces.add(cauldron);
        method(impl, ACC_PUBLIC, "interact", args + "Lnet/minecraft/world/InteractionResult;").instructions.add(new InsnNode(RETURN));
        assertEquals(1, apply(impl).bridges);
        MethodNode bridge = findDeclared(impl, "interact", args + "Lnet/minecraft/world/ItemInteractionResult;");
        assertNotNull(bridge);
        assertNotNull(find(bridge, MIGRATE + "Round9Compat", "itemResult"));

        // a lambda: the metafactory's types and the handle move to a generated adapter
        ClassNode c = cls("test/Mod", "java/lang/Object");
        method(c, ACC_PRIVATE | ACC_STATIC, "lambda$fill$0", args + "Lnet/minecraft/world/InteractionResult;").instructions.add(new InsnNode(RETURN));
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "make", "()L" + cauldron + ";");
        org.objectweb.asm.Handle bsm = new org.objectweb.asm.Handle(H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;"
                        + "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);
        org.objectweb.asm.Type sam = org.objectweb.asm.Type.getMethodType(args + "Lnet/minecraft/world/InteractionResult;");
        m.instructions.add(new org.objectweb.asm.tree.InvokeDynamicInsnNode("interact", "()L" + cauldron + ";", bsm, sam,
                new org.objectweb.asm.Handle(H_INVOKESTATIC, "test/Mod", "lambda$fill$0", sam.getDescriptor(), false), sam));
        m.instructions.add(new InsnNode(ARETURN));
        apply(c);
        org.objectweb.asm.tree.InvokeDynamicInsnNode indy = null;
        for (AbstractInsnNode in : m.instructions) if (in instanceof org.objectweb.asm.tree.InvokeDynamicInsnNode d) indy = d;
        assertNotNull(indy);
        assertTrue(((org.objectweb.asm.Type) indy.bsmArgs[0]).getDescriptor().endsWith(")Lnet/minecraft/world/ItemInteractionResult;"));
        org.objectweb.asm.Handle adapted = (org.objectweb.asm.Handle) indy.bsmArgs[1];
        assertTrue(adapted.getDesc().endsWith(")Lnet/minecraft/world/ItemInteractionResult;"));
        MethodNode tramp = findDeclared(c, adapted.getName(), adapted.getDesc());
        assertNotNull(tramp);
        assertNotNull(find(tramp, MIGRATE + "Round9Compat", "itemResult"));
    }

    @Test
    void paddingConstantsAndElementConstructorGoToHelpers() {
        String dvf = "com/mojang/blaze3d/vertex/DefaultVertexFormat";
        String vfe = "com/mojang/blaze3d/vertex/VertexFormatElement";
        String usage = vfe + "$Usage";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "make", "()L" + vfe + ";");
        m.instructions.add(new FieldInsnNode(GETSTATIC, dvf, "ELEMENT_PADDING", "L" + vfe + ";"));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new TypeInsnNode(NEW, vfe));
        m.instructions.add(new InsnNode(DUP));
        m.instructions.add(new InsnNode(ICONST_0));
        m.instructions.add(new FieldInsnNode(GETSTATIC, vfe + "$Type", "BYTE", "L" + vfe + "$Type;"));
        m.instructions.add(new FieldInsnNode(GETSTATIC, usage, "PADDING", "L" + usage + ";"));
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, vfe, "<init>", "(IL" + vfe + "$Type;L" + usage + ";I)V", false));
        m.instructions.add(new InsnNode(ARETURN));
        Mc1201Migration.Counts counts = apply(c);
        assertEquals(1, counts.constructors);
        assertEquals(2, counts.fields);
        assertNotNull(find(m, MIGRATE + "Round10ClientCompat", "elementPadding"));
        assertNotNull(find(m, MIGRATE + "Round10ClientCompat", "usagePadding"));
        assertNotNull(find(m, MIGRATE + "Round10ClientCompat", "newElement"));
    }

    @Test
    void networkRegistryAbsentChannelDataFieldAndPackCreateAreRewritten() {
        String registry = "legacyconnector/v1_20_1/net/minecraftforge/network/NetworkRegistry";
        String channelData = "legacyconnector/v1_20_1/net/minecraftforge/network/ServerStatusPing$ChannelData";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "absent", "()Ljava/lang/String;");
        m.instructions.add(new FieldInsnNode(GETSTATIC, registry, "ABSENT", "L" + channelData + ";"));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, channelData, "version", "()Ljava/lang/String;", false));
        m.instructions.add(new InsnNode(ARETURN));
        assertEquals(1, apply(c).fields);
        FieldInsnNode f = null;
        for (AbstractInsnNode in : m.instructions) if (in instanceof FieldInsnNode fi) f = fi;
        assertNotNull(f);
        assertEquals("ABSENT_DATA", f.name);
        assertEquals("L" + channelData + ";", f.desc);

        // a read of the String field of older builds stays
        ClassNode old = cls("test/Old", "java/lang/Object");
        MethodNode om = method(old, ACC_PUBLIC | ACC_STATIC, "absent", "()Ljava/lang/String;");
        om.instructions.add(new FieldInsnNode(GETSTATIC, registry, "ABSENT", "Ljava/lang/String;"));
        om.instructions.add(new InsnNode(ARETURN));
        assertEquals(0, apply(old).fields);
    }

    @Test
    void packCreateRecipeGhostMapRenderAndModelBakerCallsGoToHelpers() {
        String pack = "net/minecraft/server/packs/repository/Pack";
        String supplier = MIGRATE + "LegacyResourcesSupplier";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "make", "(Ljava/lang/String;Lnet/minecraft/network/chat/Component;L" + supplier + ";L" + pack + "$Metadata;)L" + pack + ";");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new VarInsnNode(ALOAD, 2));
        m.instructions.add(new VarInsnNode(ALOAD, 3));
        m.instructions.add(new FieldInsnNode(GETSTATIC, "net/minecraft/server/packs/PackType", "SERVER_DATA", "Lnet/minecraft/server/packs/PackType;"));
        m.instructions.add(new FieldInsnNode(GETSTATIC, pack + "$Position", "TOP", "L" + pack + "$Position;"));
        m.instructions.add(new InsnNode(ICONST_0));
        m.instructions.add(new FieldInsnNode(GETSTATIC, pack + "Source", "DEFAULT", "L" + pack + "Source;"));
        m.instructions.add(new MethodInsnNode(INVOKESTATIC, pack, "create", "(Ljava/lang/String;Lnet/minecraft/network/chat/Component;ZL" + supplier + ";L" + pack
                + "$Metadata;Lnet/minecraft/server/packs/PackType;L" + pack + "$Position;ZL" + pack + "Source;)L" + pack + ";", false));
        m.instructions.add(new InsnNode(ARETURN));
        apply(c);
        assertNotNull(find(m, MIGRATE + "RoundCompat", "createPack"));

        ClassNode d = cls("test/Maps", "java/lang/Object");
        String renderer = "net/minecraft/client/gui/MapRenderer";
        MethodNode r = method(d, ACC_PUBLIC | ACC_STATIC, "draw", "(L" + renderer + ";Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IL"
                + "net/minecraft/world/level/saveddata/maps/MapItemSavedData;ZI)V");
        r.instructions.add(new VarInsnNode(ALOAD, 0));
        r.instructions.add(new VarInsnNode(ALOAD, 1));
        r.instructions.add(new VarInsnNode(ALOAD, 2));
        r.instructions.add(new VarInsnNode(ILOAD, 3));
        r.instructions.add(new VarInsnNode(ALOAD, 4));
        r.instructions.add(new VarInsnNode(ILOAD, 5));
        r.instructions.add(new VarInsnNode(ILOAD, 6));
        r.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, renderer, "render", "(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IL"
                + "net/minecraft/world/level/saveddata/maps/MapItemSavedData;ZI)V", false));
        r.instructions.add(new InsnNode(RETURN));
        apply(d);
        assertNotNull(find(r, MIGRATE + "Round10ClientCompat", "mapRender"));
    }

    @Test
    void mapSkullAndStemCallsGoToHelpers() {
        String data = "net/minecraft/world/level/saveddata/maps/MapItemSavedData";
        String skull = "net/minecraft/world/level/block/entity/SkullBlockEntity";
        String block = "net/minecraft/world/level/block/Block";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "go", "(L" + CT + ";L" + skull + ";L" + block + ";Lnet/minecraft/world/level/Level;L" + data + ";)V");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new MethodInsnNode(INVOKESTATIC, data, "load", "(L" + CT + ";)L" + data + ";", false));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, skull, "getOwnerProfile", "()Lcom/mojang/authlib/GameProfile;", false));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new VarInsnNode(ALOAD, 2));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, block, "getStem", "()Lnet/minecraft/world/level/block/StemBlock;", false));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new VarInsnNode(ALOAD, 3));
        m.instructions.add(new org.objectweb.asm.tree.LdcInsnNode("map_3"));
        m.instructions.add(new VarInsnNode(ALOAD, 4));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "net/minecraft/world/level/Level", "setMapData", "(Ljava/lang/String;L" + data + ";)V", false));
        m.instructions.add(new InsnNode(RETURN));
        assertEquals(4, apply(c).calls);
        assertNotNull(find(m, MIGRATE + "Round10Compat", "mapLoad"));
        assertNotNull(find(m, MIGRATE + "Round10Compat", "skullOwner"));
        assertNotNull(find(m, MIGRATE + "Round10Compat", "stemOf"));
        assertNotNull(find(m, MIGRATE + "Round10Compat", "setMapData"));
    }

    @Test
    void melonBlockAndEnchantmentSubclassesAreRenamedToStandIns() {
        // class renames are applied by the remapper before the migration: the table must name stand-ins that exist
        Mc1201Tables t = Mc1201Tables.get();
        assertEquals(MIGRATE + "LegacyMelonBlock", t.classes.get("net/minecraft/world/level/block/MelonBlock"));
        assertEquals(MIGRATE + "LegacyDigDurabilityEnchantment", t.classes.get("net/minecraft/world/item/enchantment/DigDurabilityEnchantment"));
        assertEquals(MIGRATE + "LegacyArrowPiercingEnchantment", t.classes.get("net/minecraft/world/item/enchantment/ArrowPiercingEnchantment"));
    }

    @Test
    void combatEnchantmentSlotTextureAndBannerCallsGoToHelpers() {
        String block = "net/minecraft/world/level/BlockAndTintGetter";
        ClassNode c = cls("test/Mod", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC | ACC_STATIC, "go", "(L" + block + ";)F");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new MethodInsnNode(INVOKEINTERFACE, block, "getModelDataManager", "()Lnet/neoforged/neoforge/client/model/data/ModelDataManager;", true));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new FieldInsnNode(GETSTATIC, "net/minecraft/world/inventory/InventoryMenu", "TEXTURE_EMPTY_SLOTS", "[Lnet/minecraft/resources/ResourceLocation;"));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new InsnNode(FCONST_1));
        m.instructions.add(new InsnNode(FCONST_1));
        m.instructions.add(new InsnNode(FCONST_1));
        m.instructions.add(new MethodInsnNode(INVOKESTATIC, "net/minecraft/world/damagesource/CombatRules", "getDamageAfterAbsorb", "(FFF)F", false));
        m.instructions.add(new InsnNode(FRETURN));
        Mc1201Migration.Counts counts = apply(c);
        assertEquals(2, counts.calls);
        assertEquals(1, counts.fields);
        assertNotNull(find(m, MIGRATE + "Round10Compat", "modelDataManager"));
        assertNotNull(find(m, MIGRATE + "Round10Compat", "emptySlotTextures"));
        assertNotNull(find(m, MIGRATE + "Round10Compat", "damageAfterAbsorb"));
    }

    @Test
    void toastIdFieldIsRenamedThroughThe1201ClassName() {
        // the members table is keyed by the 1.20.1 name of the owner (SystemToastIds), the class rename happens elsewhere
        assertEquals("PERIODIC_NOTIFICATION", Mc1201Tables.get().renamedMember(
                "net/minecraft/client/gui/components/toasts/SystemToast$SystemToastIds", "TUTORIAL_HINT", ":Lnet/minecraft/client/gui/components/toasts/SystemToast$SystemToastId;"));
    }

    /** Gap round 11: static calls, instance calls and reads of changed fields reach their helpers. */
    @Test
    void round11RowsReachTheirHelpers() {
        String lootDir = "net/minecraft/world/level/storage/loot/";
        ClassNode c = cls("test/Round11", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC, "run", "(L" + lootDir + "entries/LootItem;Lnet/minecraft/client/gui/components/EditBox;)V");
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new InsnNode(ICONST_2));
        m.instructions.add(new InsnNode(ICONST_3));
        m.instructions.add(new InsnNode(ICONST_4));
        m.instructions.add(new InsnNode(ICONST_5));
        m.instructions.add(new MethodInsnNode(INVOKESTATIC, "net/minecraft/server/level/ChunkMap", "isChunkInRange", "(IIIII)Z", false));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new org.objectweb.asm.tree.FieldInsnNode(GETFIELD, lootDir + "entries/LootItem", "item", "Lnet/minecraft/world/item/Item;"));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new org.objectweb.asm.tree.FieldInsnNode(GETFIELD, lootDir + "entries/LootItem", "conditions", "[L" + lootDir + "predicates/LootItemCondition;"));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new InsnNode(ICONST_0));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, "net/minecraft/client/gui/components/EditBox", "moveCursorTo", "(I)V", false));
        m.instructions.add(new InsnNode(RETURN));
        Mc1201Migration.Counts counts = apply(c);
        assertEquals(2, counts.fields);
        assertEquals(2, counts.calls);
        assertNotNull(find(m, MIGRATE + "Round11Compat", "isChunkInRange"));
        assertNotNull(find(m, MIGRATE + "Round11Compat", "lootItemItem"));
        assertNotNull(find(m, MIGRATE + "Round11Compat", "entryConditions"));
        assertNotNull(find(m, MIGRATE + "Round11ClientCompat", "moveCursorTo"));
    }

    @Test
    void round11LootingClassesAreRenamed() {
        assertEquals("net/minecraft/world/level/storage/loot/functions/EnchantedCountIncreaseFunction",
                Mc1201Tables.get().classes.get("net/minecraft/world/level/storage/loot/functions/LootingEnchantFunction"));
    }

    /** Gap round 11: a subclass of MobEffectInstance calling the 5-argument super constructor keeps its call and gets a holder for the effect. */
    @Test
    void mobEffectInstanceSuperConstructorTakesAHolder() {
        String eff = "net/minecraft/world/effect/MobEffectInstance";
        ClassNode c = cls("test/MyEffect", eff);
        MethodNode m = method(c, ACC_PUBLIC, "<init>", "(Lnet/minecraft/world/effect/MobEffect;)V");
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new InsnNode(ICONST_0));
        m.instructions.add(new InsnNode(ICONST_0));
        m.instructions.add(new InsnNode(ICONST_1));
        m.instructions.add(new MethodInsnNode(INVOKESPECIAL, eff, "<init>", "(Lnet/minecraft/world/effect/MobEffect;IIZZ)V", false));
        m.instructions.add(new InsnNode(RETURN));
        apply(c);
        MethodInsnNode call = null;
        for (var in : m.instructions) if (in instanceof MethodInsnNode mi && mi.name.equals("<init>")) call = mi;
        assertNotNull(call);
        assertEquals(INVOKESPECIAL, call.getOpcode());
        assertEquals("(Lnet/minecraft/core/Holder;IIZZ)V", call.desc);
        assertNotNull(find(m, MIGRATE + "HolderCompat", "holder"));
    }

    /** Gap round 12: calls of methods that lost or gained a parameter, and the TagType implementations of a mod, reach the 1.21.1 shapes. */
    @Test
    void round12RowsReachTheirHelpers() {
        String entity = "net/minecraft/world/entity/Entity";
        String living = "net/minecraft/world/entity/LivingEntity";
        String tagType = "net/minecraft/nbt/TagType";
        String editBox = "net/minecraft/client/gui/components/EditBox";
        ClassNode c = cls("test/Round12", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC, "run", "(L" + entity + ";L" + living + ";L" + editBox + ";L" + tagType + ";Ljava/io/DataInput;)V");
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new VarInsnNode(ALOAD, 2));
        m.instructions.add(new VarInsnNode(ALOAD, 3));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, entity, "doEnchantDamageEffects", "(L" + living + ";L" + entity + ";)V", false));
        m.instructions.add(new VarInsnNode(ALOAD, 3));
        m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, editBox, "moveCursorToEnd", "()V", false));
        m.instructions.add(new VarInsnNode(ALOAD, 4));
        m.instructions.add(new VarInsnNode(ALOAD, 5));
        m.instructions.add(new MethodInsnNode(INVOKEINTERFACE, tagType, "skip", "(Ljava/io/DataInput;)V", true));
        m.instructions.add(new InsnNode(RETURN));
        apply(c);
        assertNotNull(find(m, MIGRATE + "Round12Compat", "doEnchantDamageEffects"));
        assertNotNull(find(m, MIGRATE + "Round12ClientCompat", "moveCursorToEnd"));
        assertNotNull(find(m, MIGRATE + "Round12Compat", "tagSkipAll"));

        // an implementation of TagType keeps its old methods and gets the 1.21.1 ones, which call them
        ClassNode impl = cls("test/MyTagType", "java/lang/Object");
        impl.interfaces.add(tagType);
        MethodNode skip = method(impl, ACC_PUBLIC, "skip", "(Ljava/io/DataInput;)V");
        skip.instructions.add(new InsnNode(RETURN));
        assertEquals(1, apply(impl).bridges);
        MethodNode bridge = findDeclared(impl, "skip", "(Ljava/io/DataInput;Lnet/minecraft/nbt/NbtAccounter;)V");
        assertNotNull(bridge);
        assertNotNull(find(bridge, "test/MyTagType", "skip"));
    }

    /** Client verification of rounds 11/12: a Mob subclass bridges getDefaultLootTable (Mob.getLootTable is final), RenderBuffers.fixedBuffers reads reach the view. */
    @Test
    void mobLootTableBridgeAndFixedBuffersView() {
        ClassNode mob = cls("test/MyMob", "net/minecraft/world/entity/Mob");
        MethodNode lt = method(mob, ACC_PUBLIC, "getLootTable", "()Lnet/minecraft/resources/ResourceLocation;");
        lt.instructions.add(new InsnNode(ACONST_NULL));
        lt.instructions.add(new InsnNode(ARETURN));
        apply(mob);
        assertNotNull(findDeclared(mob, "getDefaultLootTable", "()Lnet/minecraft/resources/ResourceKey;"));
        assertNull(findDeclared(mob, "getLootTable", "()Lnet/minecraft/resources/ResourceKey;"));

        String rb = "net/minecraft/client/renderer/RenderBuffers";
        ClassNode c = cls("test/UsesBuffers", "java/lang/Object");
        MethodNode m = method(c, ACC_PUBLIC, "run", "(L" + rb + ";)V");
        m.instructions.add(new VarInsnNode(ALOAD, 1));
        m.instructions.add(new FieldInsnNode(GETFIELD, rb, "fixedBuffers", "Ljava/util/SortedMap;"));
        m.instructions.add(new InsnNode(POP));
        m.instructions.add(new InsnNode(RETURN));
        apply(c);
        assertNotNull(find(m, MIGRATE + "FixedBuffersView", "of"));
    }

    @Test
    void migratedClassesStillVerify() {
        ClassNode c = cls("test/MyBE", BE);
        MethodNode load = method(c, ACC_PUBLIC, "load", "(L" + CT + ";)V");
        load.instructions.add(new InsnNode(RETURN));
        load.maxStack = 2;
        load.maxLocals = 2;
        apply(c);
        verify(c);
    }

    @Test
    void palladiumEnergyBeamSyntheticEntityRegistrationUsesReplacementHelper() {
        String clientLevel = "net/minecraft/client/multiplayer/ClientLevel";
        String entity = "net/minecraft/world/entity/Entity";
        ClassNode effect = cls("net/threetag/palladium/entity/effect/EnergyBeamEffect", "java/lang/Object");
        MethodNode start = method(effect, ACC_PUBLIC | ACC_STATIC, "registerLocalEffect",
                "(L" + clientLevel + ";L" + entity + ";)V");
        start.instructions.add(new VarInsnNode(ALOAD, 0));
        start.instructions.add(new InsnNode(ICONST_0));
        start.instructions.add(new VarInsnNode(ALOAD, 1));
        start.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, clientLevel, "putNonPlayerEntity",
                "(IL" + entity + ";)V", false));
        start.instructions.add(new InsnNode(RETURN));

        Mc1201Migration.Counts counts = apply(effect);
        assertEquals(1, counts.calls);
        MethodInsnNode rewritten = find(start, MIGRATE + "MiddleClientCompat", "putNonPlayerEntity");
        assertNotNull(rewritten, "the Palladium call must enter the ID-replacement helper");
        assertEquals(INVOKESTATIC, rewritten.getOpcode());
        assertEquals("(L" + clientLevel + ";IL" + entity + ";)V", rewritten.desc);
        verify(effect);
    }

    private static void verify(ClassNode c) {
        // structural check only (frames are not required for these straight-line methods at class version 17 when no branch exists)
        ClassWriter w = new ClassWriter(0);
        c.accept(w);
        assertTrue(w.toByteArray().length > 0);
        new ClassReader(w.toByteArray()).accept(new ClassNode(), 0);
    }

    /** Issue 302: ClientboundSetEntityMotionPacket.getXa/Ya/Za returned the int field in 1.20.1 and a double in 1.21.1; the rows apply inside mixin classes too. */
    @Test
    void motionPacketGettersAreRewrittenInsideAMixinClass() {
        String packet = "net/minecraft/network/protocol/game/ClientboundSetEntityMotionPacket";
        ClassNode c = cls("test/mixin/ListenerMixin", "java/lang/Object");
        c.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", false);
        MethodNode m = method(c, ACC_PUBLIC, "handle", "(L" + packet + ";)V");
        for (String g : new String[] {"getXa", "getYa", "getZa"}) {
            m.instructions.add(new VarInsnNode(ALOAD, 1));
            m.instructions.add(new MethodInsnNode(INVOKEVIRTUAL, packet, g, "()I", false));
            m.instructions.add(new InsnNode(POP));
        }
        m.instructions.add(new InsnNode(RETURN));
        assertEquals(3, apply(c).total());
        for (String[] pair : new String[][] {{"getXa", "motionXa"}, {"getYa", "motionYa"}, {"getZa", "motionZa"}}) {
            assertNull(find(m, packet, pair[0]), pair[0] + " is gone");
            MethodInsnNode h = find(m, MIGRATE + "GapCompat", pair[1]);
            assertNotNull(h, pair[1]);
            assertEquals(INVOKESTATIC, h.getOpcode());
            assertEquals("(L" + packet + ";)I", h.desc);
        }
    }
}
