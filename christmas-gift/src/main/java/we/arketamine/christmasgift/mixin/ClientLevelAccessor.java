package we.arketamine.christmasgift.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes package-private {@link ClientLevel#getBlockStatePredictionHandler()} for prediction sequence IDs.
 */
@Mixin(ClientLevel.class)
public interface ClientLevelAccessor {
    @Invoker("getBlockStatePredictionHandler")
    BlockStatePredictionHandler tridentfly$getBlockStatePredictionHandler();
}
