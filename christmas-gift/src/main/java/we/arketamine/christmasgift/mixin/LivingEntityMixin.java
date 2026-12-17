package we.arketamine.christmasgift.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import we.arketamine.christmasgift.modules.Disabler;
import we.arketamine.christmasgift.modules.TridentFly;

/**
 * Hooks fall-flying and air/fluid travel for {@link TridentFly} and {@link Disabler}.
 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @Unique private float tridentfly$travelOrigYaw, tridentfly$travelOrigPitch;
    @Unique private boolean tridentfly$travelApplied;

    @Inject(method = {"travelInAir", "travelInFluid"}, at = @At("HEAD"), cancellable = true)
    private void tridentfly$onDisablerTravel(Vec3 movementInput, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && Disabler.handleTravelStatic()) {
            ci.cancel();
        }
    }

    @Inject(method = "travel", at = @At("HEAD"))
    private void tridentfly$onTravelHead(Vec3 movementInput, CallbackInfo ci) {
        tridentfly$travelApplied = false;
        LivingEntity self = (LivingEntity) (Object) this;
        if (self == Minecraft.getInstance().player && Disabler.isSteeringStatic()) {
            tridentfly$travelOrigYaw = self.getYRot();
            tridentfly$travelOrigPitch = self.getXRot();
            self.setYRot(Disabler.getSteerYawStatic());
            self.setXRot(Disabler.getSteerPitchStatic(tridentfly$travelOrigPitch));
            tridentfly$travelApplied = true;
        }
    }

    @Inject(method = "travel", at = @At("RETURN"))
    private void tridentfly$onTravelReturn(Vec3 movementInput, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (tridentfly$travelApplied) {
            tridentfly$travelApplied = false;
            self.setYRot(tridentfly$travelOrigYaw);
            self.setXRot(tridentfly$travelOrigPitch);
        }
    }

    @Inject(method = "travelFallFlying", at = @At("HEAD"), cancellable = true)
    private void tridentfly$onTravelFallFlyingHead(Vec3 movementInput, CallbackInfo ci) {
        if ((Object) this != Minecraft.getInstance().player) return;
        TridentFly tf = TridentFly.getInstance();
        if (tf == null) return;
        if (tf.handleHoverTravel()) {
            ci.cancel();
            return;
        }
        tf.beginSteeringTravel();
    }

    @Inject(method = "travelFallFlying", at = @At("RETURN"))
    private void tridentfly$onTravelFallFlyingReturn(Vec3 movementInput, CallbackInfo ci) {
        if ((Object) this != Minecraft.getInstance().player) return;
        TridentFly tf = TridentFly.getInstance();
        if (tf != null) tf.endSteeringTravel();
    }
}
