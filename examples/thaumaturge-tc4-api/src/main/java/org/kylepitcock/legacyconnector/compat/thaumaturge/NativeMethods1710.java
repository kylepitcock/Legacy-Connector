package org.kylepitcock.legacyconnector.compat.thaumaturge;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import java.util.HashSet;
import java.util.Set;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.kylepitcock.legacyconnector.compat.thaumcraft.Tc4ResearchKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.internal.IInternalMethodHandler;

/**
 * Thaumcraft 4's {@code IInternalMethodHandler} on Thaumaturge. Mapped faithfully: object aspects (the native item aspect index), warp,
 * research completion. Not mapped, and logged once when an addon calls them: wand vis (Thaumaturge has no TC4 wands), the vis effect,
 * the crafting-grid helper and the per-player discovered-aspect list (Thaumaturge's knowledge model differs).
 */
final class NativeMethods1710 implements IInternalMethodHandler {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Thaumcraft4");
    private static final Set<String> REPORTED = new HashSet<>();

    private static void unmapped(String what) {
        synchronized (REPORTED) {
            if (REPORTED.add(what)) LOG.info("Thaumcraft 4 API call {} has no Thaumaturge equivalent and does nothing", what);
        }
    }

    static synchronized Aspect aspect(IAspect value) {
        Aspect existing = Aspect.getAspect(value.tag());
        if (existing != null) return existing;
        Aspect[] parents = value.components().stream().map(Holder::value).map(NativeMethods1710::aspect).toArray(Aspect[]::new);
        return new Aspect(value.tag(), value.color(), parents.length == 0 ? null : parents,
                new legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation(value.texture().toString()), value.blend());
    }

    private static ServerPlayer player(EntityPlayer player) {
        return player != null && player.mcc$player() instanceof ServerPlayer server ? server : null;
    }

    private static ServerPlayer player(String name) {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null || name == null ? null : server.getPlayerList().getPlayerByName(name);
    }

    @Override
    public AspectList getObjectAspects(ItemStack stack) {
        AspectList result = new AspectList();
        if (stack == null) return result;
        for (var entry : AspectIndexAccess.of(ItemStack.mcc$toModern(stack)).entries()) {
            result.add(aspect(entry.aspect().value()), entry.amount());
        }
        return result;
    }

    @Override
    public AspectList getBonusObjectTags(ItemStack stack, AspectList base) {
        return base;
    }

    @Override
    public AspectList generateTags(Item item, int meta) {
        return getObjectAspects(new ItemStack(item, 1, meta));
    }

    @Override
    public void addWarpToPlayer(EntityPlayer player, int amount, boolean temporary) {
        ServerPlayer server = player(player);
        if (server != null) WarpHelper.addWarp(server, amount, temporary ? WarpType.TEMPORARY : WarpType.NORMAL);
    }

    @Override
    public void addStickyWarpToPlayer(EntityPlayer player, int amount) {
        ServerPlayer server = player(player);
        if (server != null) WarpHelper.addWarp(server, amount, WarpType.PERMANENT);
    }

    @Override
    public boolean isResearchComplete(String username, String key) {
        ServerPlayer server = player(username);
        if (server == null) return false;
        var registry = server.registryAccess().registryOrThrow(IResearchEntry.REGISTRY_KEY);
        Set<String> ids = new HashSet<>();
        for (ResourceLocation id : registry.keySet()) ids.add(id.toString());
        String resolved = Tc4ResearchKeys.resolve(ids, key);
        if (resolved == null) return false;
        try {
            // Thaumaturge 1.1 documents complete/unlock/advanceStage; a completion query is looked up by name so a build without it degrades
            var query = ResearchManager.class.getMethod("isComplete", ServerPlayer.class, ResourceLocation.class);
            return (Boolean) query.invoke(null, server, ResourceLocation.parse(resolved));
        } catch (ReflectiveOperationException e) {
            unmapped("isResearchComplete (no completion query in this Thaumaturge)");
            return false;
        }
    }

    @Override
    public boolean hasDiscoveredAspect(String username, Aspect aspect) {
        unmapped("hasDiscoveredAspect");
        return false;
    }

    @Override
    public AspectList getDiscoveredAspects(String username) {
        unmapped("getDiscoveredAspects");
        return new AspectList();
    }

    @Override
    public void generateVisEffect(int dim, int x, int y, int z, int x2, int y2, int z2, int color) {
        unmapped("generateVisEffect");
    }

    @Override
    public ItemStack getStackInRowAndColumn(Object instance, int row, int column) {
        unmapped("getStackInRowAndColumn");
        return null;
    }

    @Override
    public boolean consumeVisFromWand(ItemStack wand, EntityPlayer player, AspectList cost, boolean doit, boolean crafting) {
        unmapped("consumeVisFromWand");
        return false;
    }

    @Override
    public boolean consumeVisFromWandCrafting(ItemStack wand, EntityPlayer player, AspectList cost, boolean doit) {
        unmapped("consumeVisFromWandCrafting");
        return false;
    }

    @Override
    public boolean consumeVisFromInventory(EntityPlayer player, AspectList cost) {
        unmapped("consumeVisFromInventory");
        return false;
    }
}
