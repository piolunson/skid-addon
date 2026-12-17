package we.arketamine.christmasgift.mixin;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Allows {@link we.arketamine.christmasgift.modules.Disabler} to override protected {@link ClientInput#moveVector}.
 */
@Mixin(ClientInput.class)
public interface ClientInputAccessor {
    @Accessor("moveVector")
    void tridentfly$setMoveVector(Vec2 vec);
}
