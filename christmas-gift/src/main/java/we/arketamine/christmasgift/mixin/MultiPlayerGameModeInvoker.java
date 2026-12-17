package we.arketamine.christmasgift.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Invoker interface for syncing the selected hotbar slot via {@link MultiPlayerGameMode#ensureHasSentCarriedItem()}.
 */
@Mixin(MultiPlayerGameMode.class)
public interface MultiPlayerGameModeInvoker {

    @Invoker("ensureHasSentCarriedItem")
    void christmasgift$ensureHasSentCarriedItem();
}
