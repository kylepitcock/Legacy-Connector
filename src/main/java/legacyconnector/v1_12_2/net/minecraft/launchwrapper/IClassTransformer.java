package legacyconnector.v1_12_2.net.minecraft.launchwrapper;

/** Legacy bytecode transformer. The loader applies these to legacy bytes before the runtime classes are defined. */
public interface IClassTransformer {
    byte[] transform(String name, String transformedName, byte[] basicClass);
}
