package com.skid.vector.mixin;

import com.skid.vector.events.JumpEvent;
import meteordevelopment.meteorclient.MeteorClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.11: PlayerEntity does not declare jump(); it is declared in LivingEntity.
@Mixin(LivingEntity.class)
public class PlayerEntityMixin {
    @Inject(method = "jump", at = @At("HEAD"), cancellable = true)
    private void onJump(CallbackInfo info) {
        if (MeteorClient.EVENT_BUS.post(JumpEvent.get()).isCancelled()) info.cancel();
    }
}
