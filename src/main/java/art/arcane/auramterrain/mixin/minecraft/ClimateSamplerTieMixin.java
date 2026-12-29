package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.IrisClimate;
import art.arcane.auramterrain.util.IrisClimateTarget;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Marks only target points emitted by the opt-in Iris-adapted sampler. */
@Mixin(Climate.Sampler.class)
public abstract class ClimateSamplerTieMixin {
    @ModifyReturnValue(method = "sample", at = @At("RETURN"))
    private Climate.TargetPoint auram$markAdaptedTarget(Climate.TargetPoint target) {
        if (IrisClimate.isAdapted((Climate.Sampler) (Object) this)) {
            ((IrisClimateTarget) (Object) target).auram$setIrisClimateTarget();
        }
        return target;
    }
}
