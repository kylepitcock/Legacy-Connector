package legacyconnector.v1_12_2.crafttweaker.mc1120.commands;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.command.ICommandSender;
import legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;
import legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentString;

/** A command contributed by a 1.12.2 CraftTweaker add-on. */
public abstract class CraftTweakerCommand {
    private static final ITextComponent[] NO_DESCRIPTION = {new TextComponentString("No Description provided")};
    protected final String subCommandName;
    private ITextComponent[] description;

    public CraftTweakerCommand(String name) {
        subCommandName = name;
        init();
    }

    protected abstract void init();

    public ITextComponent[] getDescription() {
        return description == null ? NO_DESCRIPTION : description;
    }

    public void setDescription(ITextComponent... description) {
        this.description = description;
    }

    public String getSubCommandName() {
        return subCommandName;
    }

    public List<String> getSubSubCommand(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        return List.of();
    }

    public abstract void executeCommand(MinecraftServer server, ICommandSender sender, String[] args);
}
