package we.arketamine.christmasgift.mixin;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import we.arketamine.christmasgift.modules.TridentFly;
import we.arketamine.christmasgift.modules.mace.MaceFlightController;

/**
 * Intercepts wire-level outgoing packets for {@link TridentFly} and {@link MaceFlightController}.
 */
@Mixin(Connection.class)
public class ConnectionMixin {

    @Shadow
    @Final
    private PacketFlow receiving;

    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void tridentfly$onSendPacket(Packet<?> packet, ChannelFutureListener callbacks, boolean flush, CallbackInfo ci) {
        if (this.receiving != PacketFlow.CLIENTBOUND) return;
        if (TridentFly.onWireSendCheck(packet)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "sendPacket", at = @At("HEAD"), argsOnly = true)
    private Packet<?> tridentfly$replaceSendPacket(Packet<?> packet) {
        if (this.receiving != PacketFlow.CLIENTBOUND || !Minecraft.getInstance().isSameThread()) {
            return packet;
        }
        return TridentFly.replaceSteeringPacket(packet);
    }

    @Inject(method = "sendPacket", at = @At("RETURN"))
    private void tridentfly$onSendPacketReturn(Packet<?> packet, ChannelFutureListener callbacks, boolean flush, CallbackInfo ci) {
        if (this.receiving != PacketFlow.CLIENTBOUND) return;
        if (packet instanceof ServerboundPongPacket) {
            MaceFlightController.onWirePongSent();
        }
        if (Minecraft.getInstance().isSameThread()) {
            TridentFly.onWirePacketSent(packet);
        }
    }
}
