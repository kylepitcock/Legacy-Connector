import com.mojang.serialization.Dynamic;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;

/** Convert a 1.12 Default Options keybindings.txt using the target game's vanilla options data fixes. */
public class MigrateDefaultKeys {
    private static final int MINECRAFT_1_12_2 = 1343;
    private static final Pattern LEGACY_BINDING = Pattern.compile("^(key_.+?):(-?[0-9]+)(?::([A-Z,]+))?$");

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Expected input and output keybindings paths");
        Path input = Path.of(args[0]);
        Path output = Path.of(args[1]);
        SharedConstants.tryDetectVersion();
        int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
        var fixer = DataFixers.getDataFixer();
        List<String> converted = new ArrayList<>();
        for (String line : Files.readAllLines(input, StandardCharsets.UTF_8)) {
            if (!line.startsWith("key_")) {
                converted.add(line);
                continue;
            }
            // Keep the original mod's action name (which may contain colons). The DFU only needs its key code.
            var matcher = LEGACY_BINDING.matcher(line);
            if (!matcher.matches()) throw new IllegalArgumentException("Unrecognized 1.12 binding: " + line);
            String code = matcher.group(2);
            CompoundTag options = new CompoundTag();
            options.putString("key_key.forward", code);
            var result = (CompoundTag) fixer.update(References.OPTIONS, new Dynamic<>(NbtOps.INSTANCE, options),
                    MINECRAFT_1_12_2, version).getValue();
            String modern = result.getString("key_key.forward");
            if (!modern.startsWith("key.") || modern.equals("key.keyboard.unknown") && !code.equals("0")) {
                throw new IllegalArgumentException("No matching native key for " + line);
            }
            String mods = matcher.group(3);
            // Modern Default Options represents an unmodified key with an empty modifier set.
            String suffix = mods == null || mods.equals("NONE") ? "" : ":" + mods;
            converted.add(matcher.group(1) + ":" + modern + suffix);
        }
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.write(output, converted, StandardCharsets.UTF_8);
    }
}
