package com.skid.vector.mixin;

import com.skid.vector.modules.movement.NoFallPlus;
import com.skid.vector.modules.movement.PacketDigits;
import io.netty.channel.ChannelFutureListener;
import meteordevelopment.meteorclient.mixin.PlayerMoveC2SPacketAccessor;
import meteordevelopment.meteorclient.mixininterface.IPlayerMoveC2SPacket;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.VehicleMoveC2SPacket;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {
    @Shadow
    public abstract void send(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush);

    @Unique
    private boolean skid$modifyingPacket;

    @Inject(method = "send(Lnet/minecraft/network/packet/Packet;Lio/netty/channel/ChannelFutureListener;Z)V", at = @At("HEAD"), cancellable = true)
    private void onSend(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush, CallbackInfo info) {
        if (skid$modifyingPacket) return;

        PacketDigits digits = Modules.get().get(PacketDigits.class);
        NoFallPlus noFall = Modules.get().get(NoFallPlus.class);
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc == null || mc.player == null || digits == null || noFall == null) return;

        if (noFall.isActive()) {
            if (packet instanceof PlayerMoveC2SPacket && ((IPlayerMoveC2SPacket) packet).meteor$getTag() != 1337 && !mc.player.isGliding()) {
                ((PlayerMoveC2SPacketAccessor) packet).meteor$setOnGround(true);
            }
        }

        if (digits.isActive() || digits.shouldModifyFirstPacket() && mc.player.age <= 20) {
            if (packet instanceof PlayerMoveC2SPacket.PositionAndOnGround move) {
                PlayerMoveC2SPacket.PositionAndOnGround modified = new PlayerMoveC2SPacket.PositionAndOnGround(
                        digits.round(move.getX(0)),
                        digits.shouldModifyY() ? digits.round(move.getY(0)) : move.getY(0),
                        digits.round(move.getZ(0)),
                        move.isOnGround(),
                        move.horizontalCollision()
                );

                info.cancel();
                resend(modified, listener);
            } else if (packet instanceof PlayerMoveC2SPacket.Full move) {
                PlayerMoveC2SPacket.Full modified = new PlayerMoveC2SPacket.Full(
                        digits.round(move.getX(0)),
                        digits.shouldModifyY() ? digits.round(move.getY(0)) : move.getY(0),
                        digits.round(move.getZ(0)),
                        move.getYaw(mc.player.getYaw()),
                        move.getPitch(mc.player.getPitch()),
                        move.isOnGround(),
                        move.horizontalCollision()
                );

                info.cancel();
                resend(modified, listener);
            } else if (packet instanceof VehicleMoveC2SPacket move) {
                Vec3d pos = move.position();
                VehicleMoveC2SPacket modified = new VehicleMoveC2SPacket(
                        new Vec3d(
                                digits.round(pos.x),
                                digits.shouldModifyY() ? digits.round(pos.y) : pos.y,
                                digits.round(pos.z)
                        ),
                        move.yaw(),
                        move.pitch(),
                        move.onGround()
                );

                info.cancel();
                resend(modified, listener);
            }
        }
    }

    @Unique
    private void resend(Packet<?> packet, @Nullable ChannelFutureListener listener) {
        skid$modifyingPacket = true;
        try {
            send(packet, listener, true);
        } finally {
            skid$modifyingPacket = false;
        }
    }
}
