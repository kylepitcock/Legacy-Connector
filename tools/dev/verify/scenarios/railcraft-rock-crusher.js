var crusherRuntime = Java.type("mezz.jei.common.Internal").getJeiRuntime();
var crusherManager = crusherRuntime.getRecipeManager();
var crusherCategory = null;
var crusherCategories = crusherManager.createRecipeCategoryLookup().get().toList();
for (var ci = 0; ci < crusherCategories.size(); ci++) {
    if (String(crusherCategories.get(ci).getTitle().getString()) === "Rock Crusher") crusherCategory = crusherCategories.get(ci);
}
if (crusherCategory === null) throw new Error("Rock Crusher category missing");
var crusherRecipes = crusherManager.createRecipeLookup(crusherCategory.getRecipeType()).get().toList();
var crusherRare = new java.util.ArrayList();
var crusherOrdinary = new java.util.ArrayList();
var crusherRegistry = Java.type("net.minecraft.core.registries.BuiltInRegistries");
var crusherBridge = Java.type("org.kylepitcock.legacyconnector.compat.nei.NeiBridge");
var crusherType = Java.type("org.kylepitcock.legacyconnector.compat.mods.railcraft.RailcraftNei");
var crusherManagerField = crusherType.class.getDeclaredField("MANAGER");
crusherManagerField.setAccessible(true);
var crusherLegacyManager = crusherManagerField.get(null).getField("rockCrusher").get(null);
var crusherOriginals = crusherLegacyManager.getRecipes();
var crusherFormatter = crusherType.class.getDeclaredMethod("formatChance", Java.type("java.lang.Float").TYPE);
crusherFormatter.setAccessible(true);

function crusherStackKey(stack) {
    return String(crusherRegistry.ITEM.getKey(stack.getItem())) + "x" + stack.getCount();
}

function crusherCheck() {
    crusherRare.clear();
    crusherOrdinary.clear();
    if (crusherRecipes.size() !== crusherOriginals.size()) throw new Error("Operations split: " + crusherRecipes.size() + " vs " + crusherOriginals.size());
    var totalOutputs = 0;
    for (var i = 0; i < crusherRecipes.size(); i++) {
        var recipe = crusherRecipes.get(i);
        var cached = recipe.handler().arecipes.get(recipe.index());
        var field = cached.getClass().getDeclaredField("drops");
        field.setAccessible(true);
        var drops = field.get(cached);
        if (recipe.outputs().size() !== drops.size()) throw new Error("Missing indexed products at " + i);
        if (!recipe.others().isEmpty()) throw new Error("Products classified as render-only at " + i);
        var keys = [];
        for (var j = 0; j < drops.size(); j++) {
            var drop = drops.get(j);
            var stackMethod = drop.getClass().getDeclaredMethod("stack");
            var chanceMethod = drop.getClass().getDeclaredMethod("chance");
            stackMethod.setAccessible(true);
            chanceMethod.setAccessible(true);
            var expected = stackMethod.invoke(drop).mcc$modern();
            var chance = chanceMethod.invoke(drop);
            var slot = recipe.outputs().get(j);
            var output = slot.stacks().get(0);
            if (crusherStackKey(output) !== crusherStackKey(expected)) throw new Error("Wrong product or amount at " + i + "/" + j);
            if (slot.y() + 28 > crusherCategory.getHeight()) throw new Error("Product clipped at " + i + "/" + j);
            var label = String(crusherFormatter.invoke(null, chance));
            if (slot.x() + 8 + Math.ceil(mc.font.width(label) / 2) > crusherCategory.getWidth()) throw new Error("Label clipped: " + label);
            keys.push(crusherStackKey(output) + "@" + chance);
            var looked = crusherBridge.lookup(recipe.handler(), output, false);
            if (crusherBridge.withoutRegistered(looked, crusherRecipes, output, false).size() !== 0) throw new Error("Duplicated product lookup at " + i + "/" + j);
            if (String(crusherRegistry.ITEM.getKey(recipe.inputs().get(0).stacks().get(0).getItem())) === "minecraft:gravel" && String(crusherRegistry.ITEM.getKey(output.getItem())) === "minecraft:diamond") {
                if (label !== "0.005%") throw new Error("Wrong rare label: " + label);
                crusherRare.add(recipe);
            }
        }
        if (crusherOrdinary.size() < 3 && drops.size() > 1) crusherOrdinary.add(recipe);
        totalOutputs += drops.size();
        log.info("CRUSHER323 " + crusherStackKey(recipe.inputs().get(0).stacks().get(0)) + " -> " + keys.join(", "));
    }
    if (crusherRare.size() !== 1) throw new Error("Expected one gravel/diamond operation");
    log.info("CRUSHER323 verified operations=" + crusherRecipes.size() + " outputs=" + totalOutputs + " height=" + crusherCategory.getHeight());
    return "grouped recipes verified";
}

function crusherShowRare() {
    crusherRuntime.getRecipesGui().showRecipes(crusherCategory, crusherRare, java.util.List.of());
    return "rare recipe shown";
}

function crusherShowOrdinary() {
    crusherRuntime.getRecipesGui().showRecipes(crusherCategory, crusherOrdinary, java.util.List.of());
    return "ordinary recipes shown";
}
