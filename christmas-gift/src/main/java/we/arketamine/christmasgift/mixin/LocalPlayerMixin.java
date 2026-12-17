package we.arketamine.christmasgift.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import we.arketamine.christmasgift.modules.Disabler;
import we.arketamine.christmasgift.modules.MaceKill;
import we.arketamine.christmasgift.modules.TridentFly;
import we.arketamine.christmasgift.modules.mace.MaceFlightController;

/**
 * Hooks {@link LocalPlayer} tick stages, movement input, and silent steer rotation sending.
 */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

    @Unique private float tridentfly$posOrigYaw, tridentfly$posOrigPitch;
    @Unique private boolean tridentfly$posApplied;

    @Inject(method = "tick", at = @At("HEAD"))
    private void tridentfly$onTickHead(CallbackInfo ci) {
        if ((Object) this != Minecraft.getInstance().player) return;
        MaceFlightController.onPlayerPreTick();
        Disabler.onPlayerPreTickStatic();
        MaceKill.onPlayerPreTickStatic();
        TridentFly tf = TridentFly.getInstance();
        if (tf != null) tf.onPlayerPreTick();
    }

    @Inject(
            method = "aiStep",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/ClientInput;tick()V", shift = At.Shift.AFTER)
    )
    private void tridentfly$onAfterInputTick(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self == Minecraft.getInstance().player) {
            Disabler.applyInputStatic(self);
        }
    }

    @Inject(method = "sendPosition", at = @At("HEAD"))
    private void tridentfly$onSendPositionHead(CallbackInfo ci) {
        tridentfly$posApplied = false;
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self != Minecraft.getInstance().player) return;
        MaceKill.onWalkingUpdatePreStatic();
        Disabler.onMovementPreStatic();
        if (Disabler.isSteeringStatic()) {
            tridentfly$posOrigYaw = self.getYRot();
            tridentfly$posOrigPitch = self.getXRot();
            self.setYRot(Disabler.getSteerYawStatic());
            self.setXRot(Disabler.getSteerPitchStatic(tridentfly$posOrigPitch));
            tridentfly$posApplied = true;
        }
    }

    @Inject(method = "sendPosition", at = @At("RETURN"))
    private void tridentfly$onSendPositionReturn(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (tridentfly$posApplied) {
            tridentfly$posApplied = false;
            self.setYRot(tridentfly$posOrigYaw);
            self.setXRot(tridentfly$posOrigPitch);
        }
        if (self == Minecraft.getInstance().player) {
            Disabler.onMovementPostStatic();
            TridentFly tf = TridentFly.getInstance();
            if (tf != null) tf.onPlayerPostTick();
        }
    }
}
