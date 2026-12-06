package legacyconnector.v1_7_10.minetweaker.mc1710.liquid;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;
import legacyconnector.v1_7_10.minetweaker.api.liquid.ILiquidDefinition;
import legacyconnector.v1_7_10.minetweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack;

/** A legacy fluid stack seen through MineTweaker 3's {@code ILiquidStack}. */
public class MCLiquidStack implements ILiquidStack {
    private final FluidStack stack;

    public MCLiquidStack(FluidStack stack) {
        this.stack = stack;
    }

    @Override public Object getInternal() { return stack; }
    @Override public String getName() { return stack.getFluid().getName(); }
    @Override public String getDisplayName() { return stack.getLocalizedName(); }
    @Override public int getAmount() { return stack.amount; }
    @Override public int getLuminosity() { return stack.getFluid().getLuminosity(); }
    @Override public int getDensity() { return stack.getFluid().getDensity(); }
    @Override public int getTemperature() { return stack.getFluid().getTemperature(); }
    @Override public int getViscosity() { return stack.getFluid().getViscosity(); }
    @Override public boolean isGaseous() { return stack.getFluid().isGaseous(); }
    @Override public List<IItemStack> getItems() { return List.of(); }
    @Override public List<ILiquidStack> getLiquids() { return List.of(this); }
    @Override public IIngredient amount(int amount) { return withAmount(amount); }
    @Override public ILiquidStack withAmount(int amount) { return new MCLiquidStack(new FluidStack(stack.getFluid(), amount)); }

    @Override
    public boolean matches(ILiquidStack liquid) {
        return liquid instanceof MCLiquidStack other && stack.getFluid() == other.stack.getFluid() && other.stack.amount >= stack.amount;
    }

    @Override
    public ILiquidDefinition getDefinition() {
        Fluid fluid = stack.getFluid();
        return new ILiquidDefinition() {
            @Override public ILiquidStack asStack(int millibuckets) { return new MCLiquidStack(new FluidStack(fluid, millibuckets)); }
            @Override public String getName() { return fluid.getName(); }
            @Override public String getDisplayName() { return fluid.getLocalizedName(new FluidStack(fluid, 1)); }
            @Override public int getLuminosity() { return fluid.getLuminosity(); }
            @Override public void setLuminosity(int luminosity) { fluid.setLuminosity(luminosity); }
            @Override public int getDensity() { return fluid.getDensity(); }
            @Override public void setDensity(int density) { fluid.setDensity(density); }
            @Override public int getTemperature() { return fluid.getTemperature(); }
            @Override public void setTemperature(int temperature) { fluid.setTemperature(temperature); }
            @Override public int getViscosity() { return fluid.getViscosity(); }
            @Override public void setViscosity(int viscosity) { fluid.setViscosity(viscosity); }
            @Override public boolean isGaseous() { return fluid.isGaseous(); }
            @Override public void setGaseous(boolean gaseous) { fluid.setGaseous(gaseous); }
            @Override public List<IItemStack> getContainers() { return List.of(); }
            @Override public void addContainer(IItemStack empty, IItemStack full, int amount) { /* container data lives in the native fluid items */ }
            @Override public void removeContainer(IItemStack full) { /* see addContainer */ }
        };
    }

    @Override public String toString() { return "<liquid:" + getName() + "> * " + stack.amount; }
}
