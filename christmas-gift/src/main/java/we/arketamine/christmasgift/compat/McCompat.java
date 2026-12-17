package we.arketamine.christmasgift.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.phys.Vec3;

/**
 * Minecraft 1.21.11 compatibility helpers.
 */
public final class McCompat {
    private McCompat() {}

    public static Packet<?> createSwingPacket(InteractionHand hand) {
        return new ServerboundSwingPacket(hand);
    }

    public static void swingHand(LocalPlayer player, InteractionHand hand, boolean sendPacket) {
        player.swing(hand, sendPacket);
    }

    public static Vec3 getInterpolationPosition(InterpolationHandler interp) {
        return interp.position();
    }

    public static Packet<?> createAttackPacket(Entity target, boolean shiftKeyDown) {
        return ServerboundInteractPacket.createAttackPacket(target, shiftKeyDown);
    }

    public static int getEntityMotionId(ClientboundSetEntityMotionPacket packet) {
        return packet.getId();
    }

    public static boolean hasOpenScreen(Minecraft mc) {
        return mc.screen != null;
    }

    public static void swapSlot(MultiPlayerGameMode gameMode, int containerId, int slot, int button, Player player) {
        gameMode.handleInventoryMouseClick(containerId, slot, button, ClickType.SWAP, player);
    }

    public static void pickupSlot(MultiPlayerGameMode gameMode, int containerId, int slot, int button, Player player) {
        gameMode.handleInventoryMouseClick(containerId, slot, button, ClickType.PICKUP, player);
    }
}
