package legacyconnector.v1_12_2.net.minecraft.command;

/**
 * The server's command manager. Legacy mods cast {@code server.getCommandManager()} to this class to call {@code registerCommand}
 * (the vanilla type is {@code ServerCommandManager extends CommandHandler}); the server's handler is an instance of it.
 */
public class ServerCommandManager extends CommandHandler {
    public ServerCommandManager() {
        super();
        // 1.12 made vanilla commands visible to mods through getCommands(). The modern
        // dispatcher already owns these names, so keep local views without re-registering them.
        mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandScoreboard());
        mcc$addCommand(new CommandGameRule());
        mcc$addCommand(new CommandGive());
        mcc$addCommand(new CommandHelp());
        mcc$addCommand(new CommandLocate());
        mcc$addCommand(new CommandReplaceItem());
        mcc$addCommand(new AdvancementCommand());
        mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandBroadcast());
        mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandEmote());
        mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandListPlayers());
        mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandMessage());
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer()) {
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandBanIp());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandBanPlayer());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandDeOp());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandListBans());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandOp());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandPardonIp());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandPardonPlayer());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandSaveAll());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandSaveOff());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandSaveOn());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandServerKick());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandStop());
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandWhitelist());
        } else {
            mcc$addCommand(new legacyconnector.v1_12_2.net.minecraft.command.server.CommandPublishLocalServer());
        }
    }
}
