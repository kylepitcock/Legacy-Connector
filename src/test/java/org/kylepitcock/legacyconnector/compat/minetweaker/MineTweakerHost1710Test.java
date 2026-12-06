package org.kylepitcock.legacyconnector.compat.minetweaker;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import legacyconnector.v1_7_10.minetweaker.IUndoableAction;
import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;
import legacyconnector.v1_7_10.minetweaker.api.item.IngredientAny;
import legacyconnector.v1_7_10.minetweaker.api.item.IngredientOr;
import legacyconnector.v1_7_10.minetweaker.api.item.WeightedItemStack;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.junit.jupiter.api.Test;

/** The parts of the MineTweaker 3 add-on bridge that need no running game. */
class MineTweakerHost1710Test {
    private static IUndoableAction action(AtomicInteger applied) {
        return new IUndoableAction() {
            @Override public void apply() { applied.incrementAndGet(); }
            @Override public boolean canUndo() { return false; }
            @Override public void undo() { }
            @Override public String describe() { return "Adding a test recipe"; }
            @Override public String describeUndo() { return "Removing a test recipe"; }
            @Override public Object getOverrideKey() { return null; }
        };
    }

    @Test
    void nativeActionDelegatesToTheLegacyAction() {
        AtomicInteger applied = new AtomicInteger();
        var nativeAction = new MineTweakerHost1710.NativeAction(action(applied));
        assertEquals("Adding a test recipe", nativeAction.describe());
        assertEquals("LegacyConnector", nativeAction.systemName());
        nativeAction.apply();
        assertEquals(1, applied.get());
    }

    @Test
    void directApplicationRunsTheAction() {
        AtomicInteger applied = new AtomicInteger();
        MineTweakerHost1710.applyDirect(action(applied));
        assertEquals(1, applied.get());
    }

    @Test
    void argumentsSplitLikeMineTweakerDid() {
        assertArrayEquals(new String[0], MineTweakerHost1710.splitArguments(""));
        assertArrayEquals(new String[0], MineTweakerHost1710.splitArguments(null));
        assertArrayEquals(new String[] {"hand", "ores"}, MineTweakerHost1710.splitArguments("  hand   ores "));
    }

    @Test
    void commandsBecomeChildrenOfTheNativeCtCommandWithoutReplacingNativeOnes() {
        MineTweakerHost1710.addCommand("legacy_dump", new String[] {"Dumps things"}, (args, player) -> { }, null, null);
        MineTweakerHost1710.addCommand("existing", new String[0], (args, player) -> { }, null, null);
        assertTrue(MineTweakerHost1710.isCommandAdded("legacy_dump"));
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var existing = Commands.literal("existing").build();
        dispatcher.getRoot().addChild(Commands.literal("ct").build());
        dispatcher.getRoot().getChild("ct").addChild(existing);

        MineTweakerHost1710.attach(dispatcher, "legacy_dump");
        MineTweakerHost1710.attach(dispatcher, "existing");
        MineTweakerHost1710.attach(dispatcher, "unknown");

        var ct = dispatcher.getRoot().getChild("ct");
        assertNotNull(ct.getChild("legacy_dump"));
        assertNotNull(ct.getChild("legacy_dump").getChild("args"));
        assertTrue(ct.getChild("existing") == existing);
        assertNull(ct.getChild("unknown"));
        // with no native /ct command the add-on command is not attached anywhere
        var bare = new CommandDispatcher<CommandSourceStack>();
        MineTweakerHost1710.attach(bare, "legacy_dump");
        assertNull(bare.getRoot().getChild("legacy_dump"));
    }

    @Test
    void ingredientCombinatorsMatchWhatTheyWrap() {
        assertTrue(IngredientAny.INSTANCE.matches((IItemStack) null));
        assertTrue(IngredientAny.INSTANCE.contains(IngredientAny.INSTANCE));
        IIngredient either = new IngredientOr(IngredientAny.INSTANCE, IngredientAny.INSTANCE);
        assertEquals(1, either.getAmount());
        assertTrue(either.getItems().isEmpty());
        assertFalse(either.hasTransformers());
        assertNull(either.getMark());
    }

    @Test
    void weightedStacksReportPercentAndDrops() {
        WeightedItemStack always = new WeightedItemStack(null, 1.0F);
        WeightedItemStack never = new WeightedItemStack(null, 0.0F);
        assertEquals(100.0F, always.getPercent());
        assertEquals(1, WeightedItemStack.pickRandomDrops(new Random(1), always, never).size());
        assertEquals(always, new WeightedItemStack(null, 1.0F));
        assertEquals(List.of(), WeightedItemStack.pickRandomDrops(new Random(1)));
    }
}
