package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.util.IrisSurfaceHeights;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.IntBinaryOperator;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class IrisSurfaceBindingMixin {
    @Inject(method = "createNoiseChunk", at = @At("RETURN"))
    private void auram$bindIrisGround(CallbackInfoReturnable<NoiseChunk> cir) {
        NoiseBasedChunkGenerator generator = (NoiseBasedChunkGenerator) (Object) this;
        if (!(generator instanceof IntBinaryOperator groundY)) return;
        var type = generator.getTypeNameForDataFixer().orElse(null);
        if (type != null && type.location().toString().equals("irisworldgen:iris")) {
            ((IrisSurfaceHeights.Access) cir.getReturnValue()).auram$bindIrisSurface(groundY);
        }
    }
}
