// Legacy Connector client probe. Run through tools/dev/js.sh -f with an en_us client after the resource reload.
// Prints TSV for the default stack of each registered item. Per-stack component variants need separate evidence.
(function () {
    var items = Java.type("net.minecraft.core.registries.BuiltInRegistries").ITEM;
    var Translation = Java.type("net.minecraft.network.chat.contents.TranslatableContents");
    var Language = Java.type("net.minecraft.locale.Language");
    var locale = String(mc.getLanguageManager().getSelected());
    if (locale !== "en_us") throw new Error("Select en_us before exporting item names. Active locale: " + locale);
    var lang = Language.getInstance();
    var keys = items.keySet().iterator();
    var rows = [];
    while (keys.hasNext()) {
        var id = keys.next();
        var key = "";
        var label = "";
        try {
            var component = items.get(id).getDefaultInstance().getHoverName();
            var contents = component.getContents();
            // A dynamic format (potions, enchanted books etc.) is not a name for every stack with this ID.
            if (contents instanceof Translation && contents.getArgs().length === 0 && component.getSiblings().isEmpty()) {
                key = String(contents.getKey());
                if (lang.has(key)) label = String(lang.getOrDefault(key));
            }
        } catch (e) {
            // Preserve registry membership even when an item's default stack or name cannot be evaluated.
        }
        if (/[\t\r\n]/.test(key) || /[\t\r\n]/.test(label)) {
            key = "";
            label = "";
        }
        rows.push([String(id), key, label, locale, "client/item_registry/default_stack", String(id.getNamespace())].join("\t"));
    }
    rows.sort();
    return "native_id\ttranslation_key\tdisplay_name\tlocale\tsource\tprovider\n" + rows.join("\n");
})();
