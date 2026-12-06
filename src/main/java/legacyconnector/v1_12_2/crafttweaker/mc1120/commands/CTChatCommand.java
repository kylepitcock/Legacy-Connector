package legacyconnector.v1_12_2.crafttweaker.mc1120.commands;

import com.mojang.brigadier.CommandDispatcher;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;
import legacyconnector.v1_12_2.net.minecraft.command.CommandBase;
import legacyconnector.v1_12_2.net.minecraft.command.ICommandSender;
import legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentString;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.CommandBridge1122;

/** The old command registry contributes children to native CraftTweaker's /ct tree on every dispatcher rebuild. */
public class CTChatCommand extends CommandBase {
    public static final String CRAFTTWEAKER_LOG_PATH = FMLPaths.GAMEDIR.get().resolve("logs/crafttweaker.log").toString();
    private static final Map<String, CraftTweakerCommand> commands = new ConcurrentSkipListMap<>();

    static {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RegisterCommandsEvent.class,
                event -> commands.keySet().forEach(name -> attach(event.getDispatcher(), name)));
    }

    // When attached as a Brigadier child, the dispatcher has already consumed the subcommand name.
    private final String selectedName;

    public CTChatCommand() {
        this(null);
    }

    private CTChatCommand(String selectedName) {
        this.selectedName = selectedName;
    }

    public static void register(FMLServerStartingEvent event) {
        event.registerServerCommand(new CTChatCommand());
    }

    public static void registerCommand(CraftTweakerCommand command) {
        String name = command.getSubCommandName();
        commands.put(name, command);
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.execute(() -> {
                attach(server.getCommands().getDispatcher(), name);
                for (var player : server.getPlayerList().getPlayers()) server.getCommands().sendCommands(player);
            });
        }
    }

    private static void attach(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        CommandBridge1122.registerSubcommand(dispatcher, "ct", name, new CTChatCommand(name));
    }

    public static Map<String, CraftTweakerCommand> getCraftTweakerCommands() {
        return commands;
    }

    @Override public String getName() {
        return "crafttweaker";
    }

    @Override public List<String> getAliases() {
        return List.of("ct", "mt", "minetweaker");
    }

    @Override public String getUsage(ICommandSender sender) {
        return "/crafttweaker " + String.join(" | ", commands.keySet());
    }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        if (selectedName == null && args.length == 0) {
            sender.sendMessage(new TextComponentString(getUsage(sender)));
            return;
        }
        var command = commands.get(selectedName == null ? args[0] : selectedName);
        if (command == null) {
            sender.sendMessage(new TextComponentString("No such command! " + getUsage(sender)));
            return;
        }
        command.executeCommand(server, sender, selectedName == null ? Arrays.copyOfRange(args, 1, args.length) : args);
    }

    @Override public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        if (selectedName == null && args.length <= 1) {
            return args.length == 0 ? List.copyOf(commands.keySet()) : getListOfStringsMatchingLastWord(args, commands.keySet());
        }
        var command = commands.get(selectedName == null ? args[0] : selectedName);
        return command == null ? List.of() : command.getSubSubCommand(server, sender,
                selectedName == null ? Arrays.copyOfRange(args, 1, args.length) : args, pos);
    }
}
