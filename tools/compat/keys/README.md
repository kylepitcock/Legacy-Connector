# Migrate Default Options key bindings

Use the 1.21.1 client classpath with Mojang-mapped class names, including DataFixerUpper and its runtime dependencies. From the repository root, run with JDK 21.

```sh
java --class-path "$client_classpath" tools/compat/keys/MigrateDefaultKeys.java \
    "$original_game/config/defaultoptions/keybindings.txt" \
    "$target_game/config/defaultoptions/keybindings.txt"
```

The converter uses Minecraft’s options data fixes to translate keyboard and mouse codes. It keeps the names of mod actions and their Forge key modifiers. An unknown code stops the conversion before writing the output. Bindings for actions which changed names in a replacement mod still require the replacement’s action name.
