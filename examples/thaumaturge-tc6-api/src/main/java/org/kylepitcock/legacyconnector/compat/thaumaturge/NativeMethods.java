package org.kylepitcock.legacyconnector.compat.thaumaturge;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.golems.GolemHelper;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.capabilities.IPlayerKnowledge.EnumKnowledgeType;
import thaumcraft.api.capabilities.IPlayerWarp.EnumWarpType;
import thaumcraft.api.internal.IInternalMethodHandler;
import thaumcraft.api.research.ResearchCategory;
import thaumcraft.api.golems.seals.ISeal;
import thaumcraft.api.golems.seals.ISealEntity;
import thaumcraft.api.golems.seals.SealPos;
import thaumcraft.api.golems.tasks.Task;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class NativeMethods implements IInternalMethodHandler {
    private final Map<String, ISeal> legacySeals = new HashMap<>();

    private static synchronized Aspect aspect(IAspect value) {
        Aspect existing = Aspect.getAspect(value.tag());
        if (existing != null) return existing;
        Aspect[] parents = value.components().stream().map(Holder::value).map(NativeMethods::aspect).toArray(Aspect[]::new);
        Aspect result = new Aspect(value.tag(), value.color(), parents.length == 0 ? null : parents,
                new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(value.texture().toString()), value.blend());
        value.chatColor().ifPresent(result::setChatcolor);
        return result;
    }

    @Override
    public AspectList getObjectAspects(ItemStack stack) {
        AspectList result = new AspectList();
        for (var entry : AspectIndexAccess.of(Stacks1122.toModern(stack)).entries()) {
            result.add(aspect(entry.aspect().value()), entry.amount());
        }
        return result;
    }
    @Override
    public AspectList generateTags(ItemStack stack) {
        return getObjectAspects(stack);
    }
    @Override
    public float getVis(World world, BlockPos pos) {
        return AuraHelper.getVis(world.mcc$level(), pos.mcc$modern());
    }
    @Override
    public float getFlux(World world, BlockPos pos) {
        return AuraHelper.getFlux(world.mcc$level(), pos.mcc$modern());
    }
    @Override
    public float getTotalAura(World world, BlockPos pos) {
        return AuraHelper.getTotalAura(world.mcc$level(), pos.mcc$modern());
    }
    @Override
    public int getAuraBase(World world, BlockPos pos) {
        return AuraHelper.getAuraBase(world.mcc$level(), pos.mcc$modern());
    }
    @Override
    public void addVis(World world, BlockPos pos, float amount) {
        AuraHelper.addVis(world.mcc$level(), pos.mcc$modern(), amount);
    }
    @Override
    public void addFlux(World world, BlockPos pos, float amount, boolean effects) {
        AuraHelper.polluteAura(world.mcc$level(), pos.mcc$modern(), amount, effects);
    }
    @Override
    public float drainVis(World world, BlockPos pos, float amount, boolean simulate) {
        return AuraHelper.drainVis(world.mcc$level(), pos.mcc$modern(), amount, simulate);
    }
    @Override
    public float drainFlux(World world, BlockPos pos, float amount, boolean simulate) {
        return AuraHelper.drainFlux(world.mcc$level(), pos.mcc$modern(), amount, simulate);
    }
    @Override
    public boolean shouldPreserveAura(World world, EntityPlayer player, BlockPos pos) {
        return AuraHelper.shouldPreserveAura(world.mcc$level(), player.mcc$player(), pos.mcc$modern());
    }
    @Override
    public void addWarpToPlayer(EntityPlayer player, int amount, EnumWarpType type) {
        if (player.mcc$player() instanceof ServerPlayer server) WarpHelper.addWarp(server, amount, WarpType.valueOf(type.name()));
    }
    @Override
    public int getActualWarp(EntityPlayer player) {
        return WarpHelper.getActualWarp(player.mcc$player());
    }

    // TC6 used uppercase unseparated names for its own research. Accept a uniquely matching
    // registered modern entry, preserving explicit namespaces and refusing ambiguous keys.
    private static ResourceLocation research(ServerPlayer player, String key) {
        var registry = player.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY);
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.contains(":")) {
            var id = ResourceLocation.tryParse(lower);
            return id != null && registry.containsKey(id) ? id : null;
        }
        var exact = ResourceLocation.tryBuild("thaumaturge", lower);
        if (exact != null && registry.containsKey(exact)) return exact;
        String folded = lower.replace("_","");
        ResourceLocation match = null;
        for (var id : registry.keySet()) {
            if (!id.getPath().replace("_","").equals(folded)) continue;
            if (match != null) return null;
            match = id;
        }
        return match;
    }

    @Override
    public boolean completeResearch(EntityPlayer player, String key) {
        if (!(player.mcc$player() instanceof ServerPlayer server)) return false;
        var id = research(server, key);
        return id != null && ResearchManager.complete(server, id);
    }
    @Override
    public boolean progressResearch(EntityPlayer player, String key) {
        if (!(player.mcc$player() instanceof ServerPlayer server)) return false;
        var id = research(server, key);
        return id != null && (ResearchManager.unlock(server, id) || ResearchManager.advanceStage(server, id));
    }
    @Override
    public boolean doesPlayerHaveRequisites(EntityPlayer player, String key) {
        if (!(player.mcc$player() instanceof ServerPlayer server)) return false;
        var id = research(server, key);
        return id != null && ResearchManager.parentsSatisfied(ResearchManager.of(server),
                server.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY).get(id));
    }
    @Override
    public boolean addKnowledge(EntityPlayer player, EnumKnowledgeType type, ResearchCategory category, int amount) {
        if (!(player.mcc$player() instanceof ServerPlayer server)) return false;
        var registry = server.registryAccess().registryOrThrow(IResearchCategory.REGISTRY_KEY);
        var id = ResourceLocation.tryBuild("thaumaturge", category.key.toLowerCase(Locale.ROOT));
        return id != null && registry.getHolder(id).map(holder -> ResearchManager.gainKnowledge(server, KnowledgeType.valueOf(type.name()), holder, amount)).orElse(false);
    }

    private static ResourceLocation sealId(String name) {
        String id = name.startsWith("thaumcraft:") ? "thaumaturge:" + name.substring(11) : name;
        return ResourceLocation.parse(id);
    }
    @Override
    public ItemStack getSealStack(String name) {
        return Stacks1122.view(GolemHelper.getSealStack(sealId(name)));
    }
    @Override
    public void registerSeal(ISeal seal) {
        legacySeals.put(seal.getKey(), seal);
    }
    @Override
    public ISeal getSeal(String name) {
        return legacySeals.get(name);
    }
    @Override
    public ISealEntity getSealEntity(int dimension, SealPos position) {
        throw new UnsupportedOperationException("TC6 seal entity callbacks require a native seal behavior adapter");
    }
    @Override
    public void addGolemTask(int dimension, Task task) {
        throw new UnsupportedOperationException("TC6 tasks require a native golem task adapter");
    }
}
