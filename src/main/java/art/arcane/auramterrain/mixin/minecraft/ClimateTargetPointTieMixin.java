package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.util.IrisClimateTarget;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** The marker is separate from the six coordinates used by record equality and hashing. */
@Mixin(Climate.TargetPoint.class)
public abstract class ClimateTargetPointTieMixin implements IrisClimateTarget {
    @Unique
    private boolean auram$irisClimateTarget;

    @Override
    public boolean auram$isIrisClimateTarget() {
        return auram$irisClimateTarget;
    }

    @Override
    public void auram$setIrisClimateTarget() {
        auram$irisClimateTarget = true;
    }
}
