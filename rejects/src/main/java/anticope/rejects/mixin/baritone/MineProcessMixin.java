package anticope.rejects.mixin.baritone;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import anticope.rejects.modules.OreSim;
import baritone.api.utils.BlockOptionalMetaLookup;
import baritone.pathing.movement.CalculationContext;
import baritone.process.MineProcess;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Patched for the non-obfuscated Baritone bundled with this addon
 * (baritone-fabric). Upstream targeted the obfuscated meteordevelopment:baritone jar.
 * Baritone itself is not remapped, so method descriptors use intermediary MC names.
 */
@Mixin(MineProcess.class)
public class MineProcessMixin {

    @Shadow(remap = false)
    private List<BlockPos> knownOreLocations;

    @Inject(method = "rescan(Ljava/util/List;Lbaritone/pathing/movement/CalculationContext;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void onRescan(List<BlockPos> already, CalculationContext context, CallbackInfo ci) {
        OreSim oreSim = Modules.get().get(OreSim.class);
        if (oreSim == null || !oreSim.baritone())
            return;
        knownOreLocations = oreSim.oreGoals;
        ci.cancel();
    }

    @Redirect(method = "prune(Lbaritone/pathing/movement/CalculationContext;Ljava/util/List;Lbaritone/api/utils/BlockOptionalMetaLookup;ILjava/util/List;Ljava/util/List;)Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Lbaritone/api/utils/BlockOptionalMetaLookup;has(Lnet/minecraft/class_2680;)Z"), remap = false)
    private static boolean onPruneStream(BlockOptionalMetaLookup instance, BlockState blockState) {
        OreSim oreSim = Modules.get().get(OreSim.class);
        if (oreSim == null || !oreSim.baritone())
            return instance.has(blockState);
        return !blockState.isAir();
    }
}
