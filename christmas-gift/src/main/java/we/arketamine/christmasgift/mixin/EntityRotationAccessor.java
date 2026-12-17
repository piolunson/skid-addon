package we.arketamine.christmasgift.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes last-sent packet position and rotation fields on {@link LocalPlayer}.
 */
@Mixin(LocalPlayer.class)
public interface EntityRotationAccessor {
    @Accessor("xLast")
    void tridentfly$setXLast(double value);

    @Accessor("yLast")
    void tridentfly$setYLast(double value);

    @Accessor("zLast")
    void tridentfly$setZLast(double value);

    @Accessor("yRotLast")
    float tridentfly$getYRotLast();

    @Accessor("yRotLast")
    void tridentfly$setYRotLast(float value);

    @Accessor("xRotLast")
    void tridentfly$setXRotLast(float value);

    @Accessor("lastOnGround")
    void tridentfly$setLastOnGround(boolean value);

    @Accessor("positionReminder")
    void tridentfly$setPositionReminder(int value);
}
