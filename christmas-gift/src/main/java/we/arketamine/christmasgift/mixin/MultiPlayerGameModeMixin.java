package we.arketamine.christmasgift.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import we.arketamine.christmasgift.modules.MaceKill;

/**
 * Routes manual player attacks through {@link MaceKill#onManualAttack(Player, Entity)}.
 */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void tridentfly$onAttack(Player player, Entity target, CallbackInfo ci) {
        if (MaceKill.onManualAttack(player, target)) {
            ci.cancel();
        }
    }
}
