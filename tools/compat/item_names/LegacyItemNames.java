package legacyconnector.tools;

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;

/**
 * Optional probe for an original Forge 1.12.2 client. Compile against the distributable Forge universal jar.
 * Look up Minecraft's runtime SRG names so building this probe does not need a deobfuscated Minecraft jar.
 */
@Mod(modid = "legacyitemnames", name = "Legacy Item Names", version = "1", clientSideOnly = true)
public final class LegacyItemNames {
    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) throws ReflectiveOperationException, IOException {
        String destination = System.getProperty("legacyconnector.itemNameDump");
        if (destination == null) return;
        Path output = Paths.get(destination).toAbsolutePath();
        Path temp = Files.createTempFile(output.getParent(), output.getFileName().toString(), ".tmp");
        try {
            Class<?> client = Class.forName("net.minecraft.client.Minecraft");
            Object game = client.getMethod("func_71410_x").invoke(null);
            Object manager = client.getMethod("func_135016_M").invoke(game);
            Object language = manager.getClass().getMethod("func_135041_c").invoke(manager);
            String locale = (String) language.getClass().getMethod("func_135034_a").invoke(language);
            if (!"en_us".equals(locale)) throw new IOException("Select en_us before exporting item names, got " + locale);

            Class<?> registries = Class.forName("net.minecraftforge.fml.common.registry.ForgeRegistries");
            Iterable<?> registry = (Iterable<?>) registries.getField("ITEMS").get(null);
            StackReader reader = new StackReader();
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write("legacy_id\tmetadata\ttranslation_key\tdisplay_name\tlocale\tsource\tprovider\tstack_kind\n");
                for (Object item : registry) {
                    String id = String.valueOf(reader.getRegistryName.invoke(item));
                    try {
                        reader.writeItem(writer, item, id);
                    } catch (ReflectiveOperationException e) {
                        System.err.println("LegacyItemNames: skipped " + id + " (" + e + ", cause: " + e.getCause() + ")");
                    }
                }
            }
            Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static final class StackReader {
        private final Class<?> item = Class.forName("net.minecraft.item.Item");
        private final Class<?> stack = Class.forName("net.minecraft.item.ItemStack");
        private final Class<?> tab = Class.forName("net.minecraft.creativetab.CreativeTabs");
        private final Class<?> list = Class.forName("net.minecraft.util.NonNullList");
        private final Method getRegistryName = item.getMethod("getRegistryName");
        private final Method hasSubtypes = item.getMethod("func_77614_k");
        private final Method isDamageable = item.getMethod("func_77645_m");
        private final Method getSubItems = item.getMethod("func_150895_a", tab, list);
        private final Method getCreativeTab = item.getMethod("func_77640_w");
        private final Method newList = list.getMethod("func_191196_a");
        private final Method getItem = stack.getMethod("func_77973_b");
        private final Method getDamage = stack.getMethod("func_77952_i");
        private final Method getDisplayName = stack.getMethod("func_82833_r");
        private final Method getTranslationKey = stack.getMethod("func_77977_a");
        private final Method hasTagCompound = stack.getMethod("func_77942_o");
        private final Method translate = Class.forName("net.minecraft.util.text.translation.I18n").getMethod("func_74838_a", String.class);
        private final Constructor<?> newStack = stack.getConstructor(item);
        private final Object searchTab = tab.getField("field_78027_g").get(null);

        StackReader() throws ReflectiveOperationException {}

        private void writeItem(BufferedWriter writer, Object item, String id) throws ReflectiveOperationException, IOException {
            boolean variants = (boolean) hasSubtypes.invoke(item);
            boolean damageable = (boolean) isDamageable.invoke(item);
            List<?> stacks;
            if (variants) {
                stacks = (List<?>) newList.invoke(null);
                getSubItems.invoke(item, searchTab, stacks);
                if (stacks.isEmpty()) getSubItems.invoke(item, getCreativeTab.invoke(item), stacks);
            } else {
                stacks = java.util.Collections.singletonList(newStack.newInstance(item));
            }
            for (Object value : stacks) {
                if (getItem.invoke(value) != item) continue;
                String key = getTranslationKey.invoke(value) + ".name";
                String name = (String) getDisplayName.invoke(value);
                if (!name.equals(translate.invoke(null, key))) key = "";
                if (name.equals(key) || name.matches(".*(?:item|tile)\\.\\S+\\.name.*")) name = "";
                if (containsDelimiter(key) || containsDelimiter(name)) {
                    key = "";
                    name = "";
                }
                String kind = "plain";
                if (variants) kind = "variant";
                if (damageable) kind = "damageable";
                if ((boolean) hasTagCompound.invoke(value)) kind = "nbt";
                writer.write(String.join("\t", id, String.valueOf(getDamage.invoke(value)), key, name,
                        "en_us", "forge_1.12.2/client/creative_stack", id.substring(0, id.indexOf(':')), kind));
                writer.newLine();
            }
        }

        private static boolean containsDelimiter(String value) {
            return value.indexOf('\t') >= 0 || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
        }
    }
}
