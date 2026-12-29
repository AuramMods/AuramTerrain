package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.util.IrisSurfaceHeights;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.IntBinaryOperator;

@Mixin(NoiseChunk.class)
public abstract class IrisPreliminarySurfaceMixin implements IrisSurfaceHeights.Access {
    @Unique private IrisSurfaceHeights auram$irisSurface;

    @Override
    public void auram$bindIrisSurface(IntBinaryOperator groundY) {
        auram$irisSurface = new IrisSurfaceHeights(groundY);
    }

    // Intercept before either vanilla or AuramTerrain caches the stock density estimate.
    @Inject(method = "preliminarySurfaceLevel", at = @At("HEAD"), cancellable = true)
    private void auram$irisGroundHeight(int x, int z, CallbackInfoReturnable<Integer> cir) {
        if (auram$irisSurface != null) {
            cir.setReturnValue(auram$irisSurface.preliminarySurfaceLevel(x, z));
        }
    }
}
