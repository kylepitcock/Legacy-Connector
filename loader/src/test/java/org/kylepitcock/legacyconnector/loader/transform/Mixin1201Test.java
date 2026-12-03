package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/** Mixin handling of the 1.20.1 translation: names in annotation strings, relaxed requirements, dropped mixins, harmless configs. */
class Mixin1201Test implements Opcodes {
    private static ClassNode mixin(String name, String target) {
        ClassNode n = new ClassNode();
        n.version = V17;
        n.access = ACC_PUBLIC;
        n.name = name;
        n.superName = "java/lang/Object";
        AnnotationNode a = new AnnotationNode("Lorg/spongepowered/asm/mixin/Mixin;");
        a.values = new ArrayList<>(List.of("value", new ArrayList<Object>(List.of(Type.getObjectType(target)))));
        n.invisibleAnnotations = new ArrayList<>(List.of(a));
        return n;
    }

    private static AnnotationNode inject(MethodNode m, String desc, String method, String at, int require) {
        AnnotationNode a = new AnnotationNode(desc);
        AnnotationNode atNode = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/At;");
        atNode.values = new ArrayList<>(List.of("value", "INVOKE", "target", at));
        a.values = new ArrayList<>(List.of("method", new ArrayList<Object>(List.of(method)), "at", new ArrayList<Object>(List.of(atNode)), "require", require));
        if (m.invisibleAnnotations == null) m.invisibleAnnotations = new ArrayList<>();
        m.invisibleAnnotations.add(a);
        return a;
    }

    @Test
    void srgAndRenamedNamesInAnnotationsAreMoved() {
        ClassNode n = mixin("m/FooMixin", "net/minecraft/world/level/chunk/status/ChunkStatus");
        MethodNode m = new MethodNode(ACC_PRIVATE, "handler", "()V", null, null);
        n.methods.add(m);
        // an SRG method name, a renamed class in the @At owner, and a member of the renames table
        AnnotationNode a = inject(m, "Lorg/spongepowered/asm/mixin/injection/Inject;", "m_6075_(Lnet/minecraft/core/BlockSource;)V",
                "Lnet/minecraft/world/level/chunk/ChunkStatus;foo()V", 1);
        Mixin1201.Stats st = new Mixin1201.Stats();
        Mixin1201.apply(n, Map.of("m_6075_", "tick"), new Mc1201Hierarchy(), Mc1201Tables.get(), st);
        List<?> methods = (List<?>) a.values.get(1);
        assertEquals("tick(Lnet/minecraft/core/dispenser/BlockSource;)V", methods.get(0));
        AnnotationNode at = (AnnotationNode) ((List<?>) a.values.get(3)).get(0);
        assertEquals("Lnet/minecraft/world/level/chunk/status/ChunkStatus;foo()V", at.values.get(3));
        assertEquals(0, a.values.get(5), "require is relaxed");
        assertEquals(1, st.requireRemoved);
    }

    @Test
    void failHardLocalCaptureBecomesFailSoft() {
        ClassNode n = mixin("m/SkelMixin", "net/minecraft/world/entity/monster/AbstractSkeleton");
        MethodNode m = new MethodNode(ACC_PRIVATE, "handler", "()V", null, null);
        n.methods.add(m);
        AnnotationNode a = inject(m, "Lorg/spongepowered/asm/mixin/injection/Inject;", "performRangedAttack", "Lfoo;bar()V", 1);
        String cap = "Lorg/spongepowered/asm/mixin/injection/callback/LocalCapture;";
        a.values.add("locals");
        a.values.add(new String[] {cap, "CAPTURE_FAILHARD"});
        Mixin1201.Stats st = new Mixin1201.Stats();
        Mixin1201.apply(n, Map.of(), new Mc1201Hierarchy(), Mc1201Tables.get(), st);
        assertEquals("CAPTURE_FAILSOFT", ((String[]) a.values.get(7))[1]);
        assertEquals(1, st.localsRelaxed);
    }

    @Test
    void unusedShadowOfAGoneMemberDoesNotCostTheMixin() {
        ClassNode n = mixin("m/RegionMixin", "net/minecraft/server/level/WorldGenRegion");
        org.objectweb.asm.tree.FieldNode leftOver = new org.objectweb.asm.tree.FieldNode(ACC_PRIVATE, "cache", "Ljava/util/List;", null, null);
        leftOver.invisibleAnnotations = new ArrayList<>(List.of(new AnnotationNode("Lorg/spongepowered/asm/mixin/Shadow;")));
        n.fields.add(leftOver);
        Mixin1201.Stats st = new Mixin1201.Stats();
        Mixin1201.apply(n, Map.of(), new Mc1201Hierarchy(), Mc1201Tables.get(), st);
        assertEquals(Set.of(), st.droppedClasses);
        assertEquals(1, st.unusedShadowsRemoved);
        assertEquals(0, n.fields.size());
    }

    @Test
    void injectorUsingAGoneShadowGoesAloneAndTheOthersStay() {
        ClassNode n = mixin("m/RegionMixin", "net/minecraft/server/level/WorldGenRegion");
        org.objectweb.asm.tree.FieldNode gone = new org.objectweb.asm.tree.FieldNode(ACC_PRIVATE, "cache", "Ljava/util/List;", null, null);
        gone.invisibleAnnotations = new ArrayList<>(List.of(new AnnotationNode("Lorg/spongepowered/asm/mixin/Shadow;")));
        n.fields.add(gone);
        MethodNode user = new MethodNode(ACC_PRIVATE, "usesCache", "()V", null, null);
        inject(user, "Lorg/spongepowered/asm/mixin/injection/Inject;", "getChunk", "Lfoo;bar()V", 1);
        user.instructions.add(new org.objectweb.asm.tree.VarInsnNode(ALOAD, 0));
        user.instructions.add(new org.objectweb.asm.tree.FieldInsnNode(GETFIELD, n.name, "cache", "Ljava/util/List;"));
        MethodNode other = new MethodNode(ACC_PRIVATE, "other", "()V", null, null);
        n.methods.add(user);
        n.methods.add(other);
        Mixin1201.Stats st = new Mixin1201.Stats();
        Mixin1201.apply(n, Map.of(), new Mc1201Hierarchy(), Mc1201Tables.get(), st);
        assertEquals(Set.of(), st.droppedClasses);
        assertEquals(List.of("other"), n.methods.stream().map(m -> m.name).toList());
        assertEquals(1, st.repair.dropped);
    }

    @Test
    void mixinWithMissingMinecraftTargetIsDropped() {
        ClassNode gone = mixin("m/GoneMixin", "net/minecraft/world/item/alchemy/PotionUtils");
        ClassNode there = mixin("m/ThereMixin", "net/minecraft/world/item/ItemStack");
        Mixin1201.Stats st = new Mixin1201.Stats();
        Mc1201Hierarchy h = new Mc1201Hierarchy();
        Mixin1201.apply(gone, Map.of(), h, Mc1201Tables.get(), st);
        Mixin1201.apply(there, Map.of(), h, Mc1201Tables.get(), st);
        assertEquals(Set.of("m/GoneMixin"), st.droppedClasses);
        assertEquals(2, st.mixinClasses);
    }

    @Test
    void configIsNotRequiredAndDropsTheMissingMixins() {
        String json = "{\"required\":true,\"package\":\"m\",\"plugin\":\"example.MixinPlugin\",\"refmap\":\"x.refmap.json\",\"compatibilityLevel\":\"JAVA_17\",\"mixins\":[\"GoneMixin\",\"ThereMixin\"],\"client\":[\"sub.ClientMixin\"],\"injectors\":{\"defaultRequire\":1}}";
        List<String> notes = new ArrayList<>();
        String out = Mixin1201.config(json, Set.of("m/GoneMixin"), notes);
        JsonObject o = JsonParser.parseString(out).getAsJsonObject();
        assertFalse(o.get("required").getAsBoolean());
        assertFalse(o.has("refmap"));
        assertEquals("example.MixinPlugin", o.get("plugin").getAsString(), "conditional optional-integration gates must survive config normalization");
        assertEquals("JAVA_17", o.get("compatibilityLevel").getAsString());
        assertEquals(0, o.getAsJsonObject("injectors").get("defaultRequire").getAsInt());
        assertEquals(1, o.getAsJsonArray("mixins").size());
        assertEquals("ThereMixin", o.getAsJsonArray("mixins").get(0).getAsString());
        assertEquals(1, o.getAsJsonArray("client").size());
        assertEquals(1, notes.size());
    }

    @Test
    void invokerAndAccessorSelectorsAreRemappedInsideMethodAnnotations() {
        ClassNode n = mixin("m/InvokerMixin", "net/minecraft/world/entity/Entity");
        MethodNode invoker = new MethodNode(ACC_PUBLIC, "invokeTick", "()V", null, null);
        AnnotationNode invokerAnnotation = new AnnotationNode("Lorg/spongepowered/asm/mixin/gen/Invoker;");
        invokerAnnotation.values = new ArrayList<>(List.of("value", "m_6075_"));
        invoker.invisibleAnnotations = new ArrayList<>(List.of(invokerAnnotation));
        MethodNode accessor = new MethodNode(ACC_PUBLIC, "getLegacyField", "()I", null, null);
        AnnotationNode accessorAnnotation = new AnnotationNode("Lorg/spongepowered/asm/mixin/gen/Accessor;");
        accessorAnnotation.values = new ArrayList<>(List.of("value", "f_12345_"));
        accessor.invisibleAnnotations = new ArrayList<>(List.of(accessorAnnotation));
        n.methods.add(invoker);
        n.methods.add(accessor);

        Mixin1201.apply(n, Map.of("m_6075_", "tick", "f_12345_", "tickCount"),
                new Mc1201Hierarchy(), Mc1201Tables.get(), new Mixin1201.Stats());

        assertEquals("tick", invokerAnnotation.values.get(1));
        assertEquals("tickCount", accessorAnnotation.values.get(1));
    }

    @Test
    void mixinExtrasWrapOperationTargetIsRemappedAndRequirementRelaxed() {
        ClassNode n = mixin("m/WrapMixin", "net/minecraft/world/entity/Entity");
        MethodNode handler = new MethodNode(ACC_PRIVATE, "wrapTick", "()V", null, null);
        AnnotationNode at = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/At;");
        at.values = new ArrayList<>(List.of("value", "INVOKE", "target", "Lnet/minecraft/world/entity/Entity;m_6075_()V"));
        AnnotationNode wrap = new AnnotationNode("Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;");
        wrap.values = new ArrayList<>(List.of("method", new ArrayList<Object>(List.of("m_6075_")), "at", new ArrayList<Object>(List.of(at)), "require", 1));
        handler.invisibleAnnotations = new ArrayList<>(List.of(wrap));
        n.methods.add(handler);

        Mixin1201.Stats stats = new Mixin1201.Stats();
        Mixin1201.apply(n, Map.of("m_6075_", "tick"), new Mc1201Hierarchy(), Mc1201Tables.get(), stats);

        assertEquals("tick", ((List<?>) wrap.values.get(1)).get(0));
        assertEquals(0, wrap.values.get(5));
        assertEquals("Lnet/minecraft/world/entity/Entity;tick()V", at.values.get(3));
        assertEquals(1, stats.requireRemoved);
    }

    @Test
    void chatRenderInjectionKeepsItsOriginalBodyBehindAnAdapter() {
        String args = "Lnet/minecraft/client/gui/GuiGraphics;III";
        String callback = "Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;";
        String original = "(" + args + callback + ")V";
        String injectType = "Lorg/spongepowered/asm/mixin/injection/Inject;";
        ClassNode chat = mixin("test/Chat", "net/minecraft/client/gui/components/ChatComponent");
        ClassNode other = mixin("test/Other", "net/minecraft/client/gui/Gui");
        for (ClassNode node : List.of(chat, other)) {
            MethodNode handler = new MethodNode(ACC_PRIVATE, "onRender", original, null, null);
            node.methods.add(handler);
            AnnotationNode annotation = inject(handler, injectType, "render", "", 0);
            ((AnnotationNode) ((List<?>) annotation.values.get(3)).getFirst()).values = List.of("value", "HEAD");
            Mixin1201.apply(node, Map.of(), new Mc1201Hierarchy(), Mc1201Tables.get(), new Mixin1201.Stats());
        }
        // only ChatComponent gets an adapter (the other target is left to the generic injection repair)
        assertTrue(other.methods.stream().noneMatch(m -> m.name.startsWith("legacyconnector$chat$")));
        assertEquals(2, chat.methods.size());
        MethodNode old = chat.methods.getFirst(), adapter = chat.methods.getLast();
        assertEquals(original, old.desc);
        assertTrue(old.invisibleAnnotations.isEmpty());
        assertEquals("(" + args + "Z" + callback + ")V", adapter.desc);
        assertEquals(List.of("render(" + args + "Z)V"), adapter.invisibleAnnotations.getFirst().values.get(1));
        var call = (org.objectweb.asm.tree.MethodInsnNode) adapter.instructions.getLast().getPrevious();
        assertEquals(old.name, call.name);
        assertEquals(old.desc, call.desc);
    }

    @Test
    void nonMixinJsonIsLeftAlone() {
        String json = "{\"package\":\"x\",\"name\":\"y\"}";
        assertEquals(json, Mixin1201.config(json, Set.of(), null));
        assertTrue(Mixin1201.isMixin(mixin("m/A", "java/lang/Object")));
    }
}
