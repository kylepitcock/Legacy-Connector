package legacyconnector.v1_7_10.minetweaker.api.liquid;

import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;

public interface ILiquidStack extends IIngredient {
    ILiquidDefinition getDefinition();
    String getName();
    String getDisplayName();
    @Override int getAmount();
    int getLuminosity();
    int getDensity();
    int getTemperature();
    int getViscosity();
    boolean isGaseous();
    ILiquidStack withAmount(int amount);
    @Override Object getInternal();
}
