package legacyconnector.v1_12_2.net.minecraft.client.gui;

/** 1.12.2's sound options; displaying it opens the modern sound options screen (see ClientGui1122). */
public class GuiScreenOptionsSounds extends GuiScreen implements MccParented {
    private final GuiScreen parentScreen;

    public GuiScreenOptionsSounds(GuiScreen parent, legacyconnector.v1_12_2.net.minecraft.client.settings.GameSettings settings) {
        this.parentScreen = parent;
    }

    @Override
    public GuiScreen mcc$parent() {
        return parentScreen;
    }
}
