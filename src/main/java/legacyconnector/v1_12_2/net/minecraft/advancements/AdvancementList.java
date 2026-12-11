package legacyconnector.v1_12_2.net.minecraft.advancements;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * A tree of advancements: on the client, a view of the game's client advancement tree ({@code connection.getAdvancementManager()}).
 * (Created by area R2b for the client advancement manager.)
 */
public class AdvancementList {
    private final net.minecraft.advancements.AdvancementTree tree;

    public AdvancementList() {
        this(new net.minecraft.advancements.AdvancementTree());
    }

    public AdvancementList(net.minecraft.advancements.AdvancementTree tree) {
        this.tree = tree;
    }

    public net.minecraft.advancements.AdvancementTree mcc$modern() {
        return tree;
    }

    /** The roots as 1.12 handed them out: the tree's own set, so a mod can empty it and add them back in its own order (the tab order). */
    public Iterable<Advancement> getRoots() {
        return new Roots(tree);
    }

    public Iterable<Advancement> getAdvancements() {
        List<Advancement> out = new ArrayList<>();
        for (var node : tree.nodes()) out.add(Advancement.mcc$of(node.holder()));
        return out;
    }

    public Advancement getAdvancement(ResourceLocation id) {
        var node = id == null ? null : tree.get(id.mcc$modern());
        return node == null ? null : Advancement.mcc$of(node.holder());
    }

    /** 1.12's bulk loader of builders: the game's advancements are data-driven, so a list built by hand takes nothing. */
    public void loadAdvancements(java.util.Map<ResourceLocation, ?> builders) {
    }

    public void clear() {
        tree.clear();
    }

    public void setListener(Listener listener) {
        tree.setListener(listener == null ? null : mcc$listener(listener));
    }

    /** A legacy listener as the game's tree listener (not a 1.12 method). */
    public static net.minecraft.advancements.AdvancementTree.Listener mcc$listener(Listener l) {
        return new net.minecraft.advancements.AdvancementTree.Listener() {
            @Override
            public void onAddAdvancementRoot(net.minecraft.advancements.AdvancementNode node) {
                l.rootAdvancementAdded(Advancement.mcc$of(node.holder()));
            }

            @Override
            public void onRemoveAdvancementRoot(net.minecraft.advancements.AdvancementNode node) {
                l.rootAdvancementRemoved(Advancement.mcc$of(node.holder()));
            }

            @Override
            public void onAddAdvancementTask(net.minecraft.advancements.AdvancementNode node) {
                l.nonRootAdvancementAdded(Advancement.mcc$of(node.holder()));
            }

            @Override
            public void onRemoveAdvancementTask(net.minecraft.advancements.AdvancementNode node) {
                l.nonRootAdvancementRemoved(Advancement.mcc$of(node.holder()));
            }

            @Override
            public void onAdvancementsCleared() {
                l.advancementsCleared();
            }
        };
    }

    private static final class Roots extends AbstractSet<Advancement> {
        private final net.minecraft.advancements.AdvancementTree tree;
        private final Set<net.minecraft.advancements.AdvancementNode> roots;

        @SuppressWarnings("unchecked")
        Roots(net.minecraft.advancements.AdvancementTree tree) {
            this.tree = tree;
            this.roots = (Set<net.minecraft.advancements.AdvancementNode>) tree.roots();
        }

        @Override
        public Iterator<Advancement> iterator() {
            Iterator<net.minecraft.advancements.AdvancementNode> it = roots.iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public Advancement next() {
                    return Advancement.mcc$of(it.next().holder());
                }

                @Override
                public void remove() {
                    it.remove();
                }
            };
        }

        @Override
        public int size() {
            return roots.size();
        }

        @Override
        public boolean add(Advancement advancement) {
            var node = advancement == null ? null : tree.get(advancement.mcc$modern().id());
            return node != null && roots.add(node);
        }

        @Override
        public void clear() {
            roots.clear();
        }
    }

    public interface Listener {
        void rootAdvancementAdded(Advancement advancement);

        void rootAdvancementRemoved(Advancement advancement);

        void nonRootAdvancementAdded(Advancement advancement);

        void nonRootAdvancementRemoved(Advancement advancement);

        void advancementsCleared();
    }
}
