package art.arcane.auramterrain.mixin.terrablender;

import art.arcane.auramterrain.IrisClimate;
import art.arcane.auramterrain.util.TerraBlenderRegions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class BiomeFillMixin {
    @WrapOperation(method = "doCreateBiomes", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/ChunkAccess;fillBiomesFromNoise(Lnet/minecraft/world/level/biome/BiomeResolver;Lnet/minecraft/world/level/biome/Climate$Sampler;)V"))
    private void auram$reuseRegions(ChunkAccess chunk, BiomeResolver resolver, Climate.Sampler sampler,
                                    Operation<Void> original, @Local(argsOnly = true) RandomState state) {
        // NoiseChunk builds its own sampler. Iris must use the one queried by structures and /locate.
        Climate.Sampler selected = IrisClimate.forFill(state.sampler(), sampler);
        TerraBlenderRegions.duringFill(() -> original.call(chunk, resolver, selected));
    }
}
