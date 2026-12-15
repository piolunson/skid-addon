package com.skid.mixin.render;

import com.skid.systems.modules.visual.SkidNoMineAnimation;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class MixinWorldRendererBreaking {

    @Inject(method = "setBlockBreakingInfo", at = @At("HEAD"), cancellable = true)
    private void skid$hookSetBlockBreakingInfo(int breakerId, BlockPos pos, int stage, CallbackInfo ci) {
        SkidNoMineAnimation module = Modules.get().get(SkidNoMineAnimation.class);
        if (module != null && module.shouldCancel(breakerId)) {
            ci.cancel();
        }
    }
}
