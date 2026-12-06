package org.kylepitcock.legacyconnector.compat.minetweaker;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import legacyconnector.v1_7_10.minetweaker.IUndoableAction;
import legacyconnector.v1_7_10.minetweaker.api.chat.IChatMessage;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;
import legacyconnector.v1_7_10.minetweaker.api.minecraft.MineTweakerMC;
import legacyconnector.v1_7_10.minetweaker.api.player.IPlayer;
import legacyconnector.v1_7_10.minetweaker.api.server.ICommandFunction;
import legacyconnector.v1_7_10.minetweaker.api.server.ICommandTabCompletion;
import legacyconnector.v1_7_10.minetweaker.api.server.ICommandValidator;
import legacyconnector.v1_7_10.minetweaker.api.server.IServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.apache.logging.log4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label: MineTweaker 3 (mod id MineTweaker3) add-on API, backed by native CraftTweaker (switch {@code bridges.minetweaker1710.enabled}).
 * Actions go through CraftTweaker's action pipeline, add-on commands become children of {@code /ct}. ZenScript itself is not run: native
 * CraftTweaker reads its own scripts, so {@code registerClass} and bracket handlers are accepted and logged.
 */
public final class MineTweakerHost1710 {
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("LegacyConnector/MineTweaker");

    private MineTweakerHost1710() {}

    /** A command contributed by an add-on. */
    public record Command(String name, String[] description, ICommandFunction function, ICommandValidator validator,
                          ICommandTabCompletion completion) {}

    private static final Map<String, Command> COMMANDS = new ConcurrentSkipListMap<>();
    private static boolean listening;

    // ---- actions ---------------------------------------------------------------------------------------------------

    /** Adapts a MineTweaker 3 action to CraftTweaker's. */
    record NativeAction(IUndoableAction original) implements com.blamejared.crafttweaker.api.action.base.IAction {
        @Override public void apply() { original.apply(); }
        @Override public String describe() { return original.describe(); }
        @Override public String systemName() { return "LegacyConnector"; }
        @Override public boolean validate(Logger logger) { return true; }
    }

    public static void apply(IUndoableAction original) {
        if (original == null) return;
        try {
            com.blamejared.crafttweaker.api.CraftTweakerAPI.apply(new NativeAction(original));
            return;
        } catch (UnsupportedOperationException error) {
            // CraftTweaker refuses actions outside a script run; add-ons also applied them from Forge lifecycle callbacks
            if (!"Unable to apply an action outside of a script run".equals(error.getMessage())) throw error;
        } catch (LinkageError error) {
            // CraftTweaker is absent or changed its API: still do what the add-on asked
            LOG.warn("Native CraftTweaker is not usable ({}); applying the action directly", error.toString());
        }
        applyDirect(original);
    }

    static void applyDirect(IUndoableAction original) {
        String description = original.describe();
        if (description != null && !description.isEmpty()) LOG.info(description);
        original.apply();
    }

    // ---- commands --------------------------------------------------------------------------------------------------

    public static void addCommand(String name, String[] description, ICommandFunction function, ICommandValidator validator,
                                  ICommandTabCompletion completion) {
        if (name == null || name.isEmpty() || name.indexOf(' ') >= 0 || function == null) return;
        COMMANDS.put(name, new Command(name, description == null ? new String[0] : description, function, validator, completion));
        ensureListener();
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.execute(() -> {
                attach(server.getCommands().getDispatcher(), name);
                for (var player : server.getPlayerList().getPlayers()) server.getCommands().sendCommands(player);
            });
        }
    }

    public static boolean isCommandAdded(String name) {
        return COMMANDS.containsKey(name);
    }

    public static Map<String, Command> commands() {
        return COMMANDS;
    }

    private static synchronized void ensureListener() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RegisterCommandsEvent.class,
                event -> COMMANDS.keySet().forEach(name -> attach(event.getDispatcher(), name)));
    }

    /** Native CraftTweaker owns {@code /ct}; add-on commands become its children and never replace a native child of the same name. */
    static void attach(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        Command command = COMMANDS.get(name);
        var parent = dispatcher.getRoot().getChild("ct");
        if (command == null || parent == null || parent.getChild(name) != null) return;
        parent.addChild(Commands.literal(name)
                .requires(source -> allowed(source, command))
                .executes(ctx -> run(ctx, command, new String[0]))
                .then(Commands.argument("args", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> {
                            String remaining = builder.getRemaining();
                            var sub = builder.createOffset(builder.getStart() + remaining.lastIndexOf(' ') + 1);
                            if (command.completion() != null) {
                                try {
                                    String[] options = command.completion().getTabCompletionOptions(splitArguments(remaining), player(ctx.getSource()));
                                    if (options != null) for (String option : options) sub.suggest(option);
                                } catch (RuntimeException | LinkageError e) {
                                    // no suggestions
                                }
                            }
                            return sub.buildFuture();
                        })
                        .executes(ctx -> run(ctx, command, splitArguments(StringArgumentType.getString(ctx, "args")))))
                .build());
    }

    /** MineTweaker split the typed line on spaces; empty input has no arguments. */
    public static String[] splitArguments(String line) {
        String trimmed = line == null ? "" : line.trim();
        return trimmed.isEmpty() ? new String[0] : trimmed.split(" +");
    }

    private static boolean allowed(CommandSourceStack source, Command command) {
        if (command.validator() == null) return source.hasPermission(2);
        try {
            return command.validator().canExecute(player(source));
        } catch (RuntimeException | LinkageError e) {
            return source.hasPermission(2);
        }
    }

    private static int run(CommandContext<CommandSourceStack> ctx, Command command, String[] args) {
        try {
            command.function().execute(args, player(ctx.getSource()));
            return 1;
        } catch (RuntimeException | LinkageError e) {
            LOG.error("MineTweaker command /ct {} failed", command.name(), e);
            ctx.getSource().sendFailure(Component.literal("An error occurred while executing /ct " + command.name() + ": " + e));
            return 0;
        }
    }

    // ---- server and player views -----------------------------------------------------------------------------------

    private static final IServer SERVER = new IServer() {
        @Override
        public void addCommand(String name, String description, String[] usage, ICommandFunction function, ICommandValidator validator,
                               ICommandTabCompletion completion) {
            MineTweakerHost1710.addCommand(name, usage != null && usage.length > 0 ? usage : new String[] {description}, function, validator, completion);
        }

        @Override
        public void addMineTweakerCommand(String name, String[] description, ICommandFunction function) {
            MineTweakerHost1710.addCommand(name, description, function, null, null);
        }

        @Override public boolean isOp(IPlayer player) { return player instanceof SourcePlayer p && p.source.hasPermission(2); }
        @Override public boolean isCommandAdded(String name) { return MineTweakerHost1710.isCommandAdded(name); }
    };

    public static IServer server() {
        return SERVER;
    }

    public static IPlayer player(CommandSourceStack source) {
        return new SourcePlayer(source);
    }

    /** A text component as MineTweaker 3's chat message. */
    record Message(Component component) implements IChatMessage {
        @Override public IChatMessage add(IChatMessage other) {
            return new Message(component.copy().append(other.getInternal() instanceof Component c ? c : Component.literal(String.valueOf(other))));
        }
        @Override public Object getInternal() { return component; }
    }

    /** The command source (console, command block or player) as MineTweaker's {@code IPlayer}. */
    static final class SourcePlayer implements IPlayer {
        final CommandSourceStack source;

        SourcePlayer(CommandSourceStack source) {
            this.source = source;
        }

        private ServerPlayer player() { return source.getEntity() instanceof ServerPlayer p ? p : null; }

        @Override public String getId() { return player() != null ? player().getStringUUID() : source.getTextName(); }
        @Override public String getName() { return source.getTextName(); }
        @Override public void sendChat(IChatMessage message) {
            Object internal = message.getInternal();
            source.sendSuccess(() -> internal instanceof Component c ? c : Component.literal(String.valueOf(internal)), false);
        }
        @Override public void sendChat(String message) { source.sendSuccess(() -> Component.literal(message), false); }
        @Override public int getHotbarSize() { return 9; }
        @Override public IItemStack getHotbarStack(int i) { return slot(i); }
        @Override public int getInventorySize() { return 36; }
        @Override public IItemStack getInventoryStack(int i) { return slot(i); }
        @Override public IItemStack getCurrentItem() { return player() == null ? null : MineTweakerMC.fromModern(player().getMainHandItem()); }
        @Override public boolean isCreative() { return player() != null && player().isCreative(); }
        @Override public boolean isAdventure() { return player() != null && player().gameMode.getGameModeForPlayer() == GameType.ADVENTURE; }
        @Override public void give(IItemStack stack) {
            ServerPlayer p = player();
            if (p == null || stack == null) return;
            var modern = MineTweakerMC.toModern(stack);
            if (!modern.isEmpty() && !p.getInventory().add(modern)) p.drop(modern, false);
        }
        @Override public void openBrowser(String url) { sendChat(url); }
        @Override public void copyToClipboard(String text) { sendChat(text); }

        private IItemStack slot(int i) {
            ServerPlayer p = player();
            return p == null || i < 0 || i >= p.getInventory().items.size() ? null : MineTweakerMC.fromModern(p.getInventory().items.get(i));
        }
    }

}
