package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Explicit, reversible recovery for a held book whose legacy data was kept. */
public final class WrittenBookRepairCommand1122 {
    private static final String MARKER = "legacyconnector:repaired_written_book";
    private WrittenBookRepairCommand1122() {}

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("legacyconnector")
                .then(Commands.literal("book")
                        .then(Commands.literal("repair").executes(c -> run(c.getSource(), false)))
                        .then(Commands.literal("undo").executes(c -> run(c.getSource(), true))))));
    }

    private static int run(net.minecraft.commands.CommandSourceStack source, boolean undo) {
        var player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("A player must hold the written book."));
            return 0;
        }
        var stack = player.getMainHandItem();
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (!stack.is(Items.WRITTEN_BOOK) || custom == null) {
            source.sendFailure(Component.literal("Hold a written book with legacy book data."));
            return 0;
        }
        var data = custom.copyTag();
        var present = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (undo ? !data.contains(MARKER, 10) || present == null : data.contains(MARKER) || present != null) {
            source.sendFailure(Component.literal(undo ? "This book has no reversible repair." : "This book already has native content or a repair marker."));
            return 0;
        }
        // The reversible marker contains a snapshot. Refuse unusually large tags
        // instead of doubling an unbounded payload in item packets and saves.
        if (!undo && data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 16384) {
            source.sendFailure(Component.literal("Book data is too large for reversible repair; it was not changed."));
            return 0;
        }
        var originalData = data;
        if (undo) {
            var marker = data.getCompound(MARKER);
            var withoutMarker = data.copy();
            withoutMarker.remove(MARKER);
            if (marker.getInt("version") != 1 || !marker.contains("original", 10)
                    || !marker.getCompound("original").equals(withoutMarker)) {
                source.sendFailure(Component.literal("Book data changed since repair; undo was refused."));
                return 0;
            }
            originalData = marker.getCompound("original");
        }
        var candidate = stack.copy();
        candidate.remove(DataComponents.WRITTEN_BOOK_CONTENT);
        if (!WrittenBooks1122.toModern(originalData, candidate)) {
            source.sendFailure(Component.literal("The legacy book data could not be converted; it was not changed."));
            return 0;
        }
        var content = candidate.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (undo && !content.equals(present)) {
            source.sendFailure(Component.literal("Book content changed since repair; undo was refused."));
            return 0;
        }
        if (undo) {
            stack.remove(DataComponents.WRITTEN_BOOK_CONTENT);
            data.remove(MARKER);
        } else {
            stack.set(DataComponents.WRITTEN_BOOK_CONTENT, content);
            var marker = new net.minecraft.nbt.CompoundTag();
            marker.putInt("version", 1);
            marker.put("original", data.copy());
            data.put(MARKER, marker);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        player.getInventory().setChanged();
        source.sendSuccess(() -> Component.literal(undo ? "Book repair undone; legacy data was retained." : "Held book repaired. Use /legacyconnector book undo to reverse it."), false);
        return 1;
    }
}
