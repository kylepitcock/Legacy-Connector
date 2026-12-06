package legacyconnector.v1_7_10.minetweaker.api.liquid;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;

public interface ILiquidDefinition {
    ILiquidStack asStack(int millibuckets);
    String getName();
    String getDisplayName();
    int getLuminosity();
    void setLuminosity(int luminosity);
    int getDensity();
    void setDensity(int density);
    int getTemperature();
    void setTemperature(int temperature);
    int getViscosity();
    void setViscosity(int viscosity);
    boolean isGaseous();
    void setGaseous(boolean gaseous);
    List<IItemStack> getContainers();
    void addContainer(IItemStack empty, IItemStack full, int amount);
    void removeContainer(IItemStack full);
}
