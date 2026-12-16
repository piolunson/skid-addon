package com.skid.mixin.render;

import com.skid.systems.modules.visual.SkidChristmasGift;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.render.block.entity.ChestBlockEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChestBlockEntityRenderer.class)
public class MixinChestBlockEntityRenderer {
    @ModifyArg(
        method = "updateRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/block/entity/ChestBlockEntityRenderer;getVariant(Lnet/minecraft/block/entity/BlockEntity;Z)Lnet/minecraft/client/render/block/entity/state/ChestBlockEntityRenderState$Variant;"
        ),
        index = 1
    )
    private boolean skid$christmasGift(boolean original) {
        if (Modules.get() == null) return original;

        SkidChristmasGift module = Modules.get().get(SkidChristmasGift.class);
        if (module != null && module.isActive()) return true;

        return original;
    }
}
