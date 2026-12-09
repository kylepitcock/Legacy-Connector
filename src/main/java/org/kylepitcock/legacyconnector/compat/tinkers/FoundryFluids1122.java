package org.kylepitcock.legacyconnector.compat.tinkers;

import com.google.common.base.CaseFormat;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.FluidBridge1122;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Binds the original public TinkerFluids fields to the modern smeltery's fluids before addons read them. */
public final class FoundryFluids1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FoundryFluids");
    private FoundryFluids1122() {}

    public static void bind() {
        String nativeId = NativeTinkers.id();
        if (nativeId == null) return;
        try {
            Class<?> holders = Class.forName("legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.shared.TinkerFluids",
                    true, Thread.currentThread().getContextClassLoader());
            int count = 0;
            for (var field : holders.getDeclaredFields()) {
                if (!field.getType().getSimpleName().equals("FluidMolten")) continue;
                String path = field.getName().equals("searedStone") ? "seared_stone" : "molten_" + CaseFormat.LOWER_CAMEL.to(CaseFormat.LOWER_UNDERSCORE, field.getName());
                var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(nativeId, path);
                var nativeFluid = BuiltInRegistries.FLUID.getOptional(id).orElse(null);
                if (nativeFluid == null) continue;
                try {
                    Fluid legacy = (Fluid) field.get(null);
                    if (legacy == null) {
                        // The legacy registerBlocks event created these holders; native Foundry supplies the blocks now.
                        String name = field.getName().equals("searedStone") ? "stone" : field.getName();
                        var file = ModList.get().getModFileById(nativeId).getFile().findResource("assets/" + nativeId + "/" + NativeTinkers.library(nativeId) + "/fluid_texture/" + path + ".json");
                        try (var reader = Files.newBufferedReader(file)) {
                            var textures = JsonParser.parseReader(reader).getAsJsonObject();
                            int color = Integer.parseUnsignedInt(textures.get("color").getAsString(), 16);
                            legacy = (Fluid) field.getType().getConstructor(String.class, int.class, ResourceLocation.class, ResourceLocation.class)
                                    .newInstance(name, color, new ResourceLocation(textures.get("still").getAsString()), new ResourceLocation(textures.get("flowing").getAsString()));
                        }
                        var props = nativeFluid.getFluidType();
                        legacy.setTemperature(props.getTemperature()).setDensity(props.getDensity()).setLuminosity(props.getLightLevel()).setViscosity(props.getViscosity());
                        if (!FluidRegistry.registerFluid(legacy)) {
                            legacy = FluidRegistry.getFluid(name);
                            if (!field.getType().isInstance(legacy)) continue;
                        }
                        field.set(null, legacy);
                    }
                    if (FluidBridge1122.bindNative(legacy, nativeFluid)) count++;
                } catch (ReflectiveOperationException | IOException | RuntimeException ex) {
                    LOG.warn("Could not bind original fluid holder {} to {}", field.getName(), id, ex);
                }
            }
            LOG.info("Bound {} original molten fluid holders to {}", count, NativeTinkers.displayName(nativeId));
        } catch (ClassNotFoundException ignored) {
            // No original API installed.
        } catch (LinkageError | RuntimeException ex) {
            LOG.warn("Could not read the original Tinkers fluid holders", ex);
        }
    }
}
