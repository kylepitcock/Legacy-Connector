package org.kylepitcock.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.PackRepository;
import org.kylepitcock.legacyconnector.v1_12_2.client.EarlyPackProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The initial pack open runs before NeoForge creates its loading overlay. */
@Mixin(Minecraft.class)
public abstract class MinecraftEarlyPackProgressMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/PackRepository;openAllSelected()Ljava/util/List;"))
    private List<PackResources> legacyconnector$openInitialPacks(PackRepository repository, Operation<List<PackResources>> original) {
        EarlyPackProgress.begin();
        try {
            return original.call(repository);
        } finally {
            EarlyPackProgress.end();
        }
    }
}
