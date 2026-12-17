package we.arketamine.christmasgift.mixin;

import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import we.arketamine.christmasgift.modules.Disabler;
import we.arketamine.christmasgift.modules.MaceKill;

/**
 * Notifies {@link Disabler} and {@link MaceKill} right after incoming clientbound packets update world state.
 */
@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public class PacketProcessorMixin {

    @Shadow
    @Final
    private PacketListener listener;

    @Shadow
    @Final
    private Packet<?> packet;

    @Inject(
            method = "handle",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V",
                    shift = At.Shift.AFTER
            )
    )
    private void tridentfly$afterApply(CallbackInfo ci) {
        if (listener.flow() == PacketFlow.CLIENTBOUND) {
            Disabler.onPacketReceivePostStatic(packet);
            MaceKill.onPacketReceivePostStatic(packet);
        }
    }
}
