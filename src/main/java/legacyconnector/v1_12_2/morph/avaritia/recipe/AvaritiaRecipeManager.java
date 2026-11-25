package legacyconnector.v1_12_2.morph.avaritia.recipe;

import java.util.AbstractMap;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import committee.nova.mods.avaritia.api.common.crafting.ITierCraftingRecipe;
import legacyconnector.v1_12_2.morph.avaritia.recipe.extreme.IExtremeRecipe;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class AvaritiaRecipeManager {
    public static final Map<ResourceLocation, IExtremeRecipe> EXTREME_RECIPES = new AbstractMap<>() {
        private Collection<RecipeHolder<?>> previous;
        private Map<ResourceLocation, IExtremeRecipe> current = Map.of();

        private synchronized Map<ResourceLocation, IExtremeRecipe> recipes() {
            Level level = currentLevel();
            if (level == null) {
                previous = null;
                current = Map.of();
                return current;
            }
            // RecipeManager replaces its immutable by-name table on reload.
            var entries = level.getRecipeManager().getRecipes();
            if (entries != previous) {
                var rebuilt = new LinkedHashMap<ResourceLocation, IExtremeRecipe>();
                for (var holder : entries) {
                    if (holder.value() instanceof ITierCraftingRecipe tier && tier.getTier() == 4) {
                        var id = new ResourceLocation(holder.id().toString());
                        rebuilt.put(id, new NativeExtremeRecipe(id, tier));
                    }
                }
                current = java.util.Collections.unmodifiableMap(rebuilt);
                previous = entries;
            }
            return current;
        }

        @Override public IExtremeRecipe get(Object key) { return recipes().get(key); }
        @Override public Set<Entry<ResourceLocation, IExtremeRecipe>> entrySet() { return recipes().entrySet(); }
    };

    static Level currentLevel() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) return server.overworld();
        return FMLEnvironment.dist == Dist.CLIENT ? Client.level() : null;
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static class Client {
        static Level level() { return net.minecraft.client.Minecraft.getInstance().level; }
    }
}
