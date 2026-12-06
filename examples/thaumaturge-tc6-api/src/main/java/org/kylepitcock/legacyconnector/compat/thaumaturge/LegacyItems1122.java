package org.kylepitcock.legacyconnector.compat.thaumaturge;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.taint.item.ItemEssentiaCrystal;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Vanilla1122;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.items.ItemGenericEssentiaContainer;
import thaumcraft.api.items.ItemsTC;

/** Exact TC6 item aliases and component conversion for Thaumaturge's native items. */
final class LegacyItems1122 {
    private static ItemGenericEssentiaContainer crystalEssence;

    private LegacyItems1122() {}

    static int populate() {
        int populated = 0;
        for (var field : ItemsTC.class.getFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) || field.getType() != Item.class) continue;
            String path = LegacyItemIds1122.nativePath(field.getName(), candidate -> {
                ResourceLocation id = ResourceLocation.tryBuild("thaumaturge", candidate);
                return id != null && BuiltInRegistries.ITEM.containsKey(id);
            });
            if (path == null) continue;
            ResourceLocation id = ResourceLocation.tryBuild("thaumaturge", path);
            if (id == null) continue;
            var modern = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            if (modern == null) continue;
            try {
                if (field.get(null) != null) continue;
                Item legacy = field.getName().equals("crystalEssence") ? crystalEssence(modern) : Vanilla1122.standIn(modern);
                field.set(null, legacy);
                populated++;
            } catch (IllegalAccessException | RuntimeException ignored) {
                // Preserve an existing API value if another provider has already initialized it.
            }
        }
        return populated;
    }

    private static ItemGenericEssentiaContainer crystalEssence(net.minecraft.world.item.Item modern) {
        if (crystalEssence == null) {
            crystalEssence = new ItemGenericEssentiaContainer(1);
            crystalEssence.setRegistryName("thaumcraft", "crystal_essence");
            Vanilla1122.aliasItem(crystalEssence, modern);
            Stacks1122.addHook(new Stacks1122.Hook() {
                @Override
                public net.minecraft.world.item.ItemStack toModern(ItemStack legacy,
                                                                   net.minecraft.world.item.ItemStack converted) {
                    if (legacy.getItem() != crystalEssence) return converted;
                    AspectList oldAspects = crystalEssence.getAspects(legacy);
                    if (oldAspects == null || oldAspects.size() != 1) return converted;
                    Aspect oldAspect = oldAspects.getAspects()[0];
                    Holder<IAspect> modernAspect = aspect(oldAspect);
                    if (modernAspect == null) return converted;
                    converted.set(TTDataComponents.CRYSTAL_ASPECT.get(),
                            new AspectInstance(modernAspect, oldAspects.getAmount(oldAspect)));
                    CustomData data = converted.get(DataComponents.CUSTOM_DATA);
                    if (data != null) {
                        var tag = data.copyTag();
                        tag.remove("Aspects");
                        if (tag.isEmpty()) converted.remove(DataComponents.CUSTOM_DATA);
                        else converted.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                    }
                    return converted;
                }

                @Override
                public void fromModern(net.minecraft.world.item.ItemStack modernStack, ItemStack legacy) {
                    if (modernStack.getItem() != modern) return;
                    var aspectData = modernStack.get(TTDataComponents.CRYSTAL_ASPECT.get());
                    if (aspectData == null) return;
                    Aspect oldAspect = NativeMethods.aspect(aspectData.aspect().value());
                    AspectList oldAspects = new AspectList().add(oldAspect, aspectData.amount());
                    var tag = new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound();
                    oldAspects.writeToNBT(tag);
                    legacy.setTagCompound(tag);
                }
            });
        } else {
            Vanilla1122.aliasItem(crystalEssence, modern);
        }
        return crystalEssence;
    }

    private static Holder<IAspect> aspect(Aspect legacy) {
        Registry<IAspect> registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .registryOrThrow(IAspect.REGISTRY_KEY);
        ResourceLocation id = ResourceLocation.tryBuild("thaumaturge", legacy.getTag());
        if (id == null) return null;
        return registry.getHolder(id).filter(holder -> holder.value().tag().equals(legacy.getTag())).orElse(null);
    }
}
