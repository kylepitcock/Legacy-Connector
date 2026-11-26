package legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common;

/** Test fixture for the client bootstrap methods supplied by the isolated TConstruct API jar. */
public final class ClientProxy {
    public static Object[] RenderMaterials;
    public static int clientCalls;
    public static int materialCalls;

    public static void initClient() { clientCalls++; }
    public static void initRenderMaterials() { materialCalls++; RenderMaterials = new Object[4]; }
    public static void reset() { RenderMaterials = null; clientCalls = 0; materialCalls = 0; }
}
