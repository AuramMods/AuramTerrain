package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.util.IrisClimateTarget;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A cached leaf wins equal distances. Start Iris searches at the root with no incumbent,
 * and leave the worker's previous leaf intact for other samplers sharing this tree.
 */
@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree")
public abstract class ClimateRTreeTieMixin {
    @WrapOperation(method = "search", at = @At(value = "INVOKE", remap = false,
            target = "Ljava/lang/ThreadLocal;get()Ljava/lang/Object;"))
    private Object auram$previousLeaf(ThreadLocal<?> cache, Operation<Object> original,
                                      Climate.TargetPoint target) {
        return ((IrisClimateTarget) (Object) target).auram$isIrisClimateTarget() ? null : original.call(cache);
    }

    @WrapWithCondition(method = "search", at = @At(value = "INVOKE", remap = false,
            target = "Ljava/lang/ThreadLocal;set(Ljava/lang/Object;)V"))
    private boolean auram$rememberLeaf(ThreadLocal<?> cache, Object leaf,
                                       Climate.TargetPoint target) {
        return !((IrisClimateTarget) (Object) target).auram$isIrisClimateTarget();
    }
}
