package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.redwood.RedwoodDispatch;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.Consumer;

@Mixin(PlacedFeature.class)
public abstract class IrisRedwoodMixin {
    // Both the checked selector and its chosen child reach this terminal operation.
    // The original stream still runs every placement modifier, lazily and in order.
    @ModifyArg(method = "placeWithContext", index = 0, at = @At(value = "INVOKE", remap = false,
            target = "Ljava/util/stream/Stream;forEach(Ljava/util/function/Consumer;)V"))
    private Consumer<BlockPos> auram$redwood(Consumer<BlockPos> original,
                                             @Local(argsOnly = true) PlacementContext context,
                                             @Local(argsOnly = true) RandomSource random,
                                             @Local MutableBoolean success) {
        return RedwoodDispatch.wrap((PlacedFeature) (Object) this, context, random, success, original);
    }
}
