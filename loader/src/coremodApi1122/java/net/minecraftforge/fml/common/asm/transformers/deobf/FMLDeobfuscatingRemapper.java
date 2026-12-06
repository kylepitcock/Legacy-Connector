package net.minecraftforge.fml.common.asm.transformers.deobf;

import org.objectweb.asm.commons.Remapper;

/**
 * FML's notch -> SRG remapper. Legacy mod classes already use SRG names and Minecraft's classes are not present while
 * coremod transformers run, so every mapping is the identity.
 */
public class FMLDeobfuscatingRemapper extends Remapper {
    // The staging loader provides deobfuscated class names, so Forge's class-name map starts empty.
    // Some original transformers read the exact BiMap reflectively for both directions.
    private final com.google.common.collect.BiMap<String, String> classNameBiMap = com.google.common.collect.HashBiMap.create();
    // Read reflectively by CodeChickenLib's ObfMapping; empty because every name here is already SRG.
    private java.util.Map<String, java.util.Map<String, String>> rawFieldMaps = new java.util.HashMap<>();
    private java.util.Map<String, java.util.Map<String, String>> rawMethodMaps = new java.util.HashMap<>();

    public static final FMLDeobfuscatingRemapper INSTANCE = new FMLDeobfuscatingRemapper();

    @Override
    public String map(String typeName) {
        return mapClass(typeName, classNameBiMap);
    }

    public String unmap(String typeName) {
        return mapClass(typeName, classNameBiMap.inverse());
    }

    private static String mapClass(String typeName, java.util.Map<String, String> mappings) {
        String mapped = mappings.get(typeName);
        if (mapped != null) return mapped;
        int inner = typeName.lastIndexOf('$');
        return inner < 0 ? typeName : mapClass(typeName.substring(0, inner), mappings) + typeName.substring(inner);
    }

    @Override
    public String mapMethodName(String owner, String name, String desc) {
        return name;
    }

    @Override
    public String mapFieldName(String owner, String name, String desc) {
        return name;
    }

    public String getStaticFieldType(String oldType, String oldName, String newType, String newName) {
        return null;
    }
}
