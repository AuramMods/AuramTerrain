package art.arcane.auramterrain.mixin.streamsreflowing;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.streamsreflowing.worldgen.StreamsWorldgen", remap = false)
public abstract class IrisRiverDensityMixin {
    // Iris inherits noise settings for native generation passes. Its solid columns come
    // from Iris, so the router cannot predict their surface or openings below it.
    @Definition(id = "Noise", type = NoiseBasedChunkGenerator.class)
    @Expression("? instanceof Noise")
    @WrapOperation(method = "engine(Lnet/minecraft/world/level/WorldGenLevel;)Ldev/streamsreflowing/core/RiverEngine;",
            at = {
                    @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1), // initial density estimate
                    @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 2)  // final density river probe
            }, require = 2, allow = 2, remap = false)
    private static boolean auram$useRiverDensity(Object generator, Operation<Boolean> original) {
        return original.call(generator) && !auram$isIris(generator);
    }

    // These two estimator factories run earlier in engine() and each checks the type
    // independently. Take their existing non-noise paths before they read the router.
    @Definition(id = "Noise", type = NoiseBasedChunkGenerator.class)
    @Expression("? instanceof Noise")
    @WrapOperation(method = {
            "proprietary1(Ldev/streamsreflowing/core/terrain/TerrainSampler;Lnet/minecraft/world/level/chunk/ChunkGenerator;"
                    + "Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/server/level/ServerLevel;J)"
                    + "Ldev/streamsreflowing/core/terrain/TerrainSampler;",
            "proprietary1(Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/levelgen/RandomState;"
                    + "Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/biome/Climate$Sampler;"
                    + "ILdev/streamsreflowing/core/terrain/TerrainSampler;Lnet/minecraft/server/level/ServerLevel;Z)"
                    + "Ldev/streamsreflowing/worldgen/StreamsWorldgen$AllRightsReservedNiceJohn_001;"
    }, at = @At("MIXINEXTRAS:EXPRESSION"), require = 2, allow = 2, remap = false)
    private static boolean auram$useRiverEstimate(Object generator, Operation<Boolean> original) {
        return original.call(generator) && !auram$isIris(generator);
    }

    private static boolean auram$isIris(Object generator) {
        if (!(generator instanceof NoiseBasedChunkGenerator noise)) return false;
        var type = noise.getTypeNameForDataFixer().orElse(null);
        return type != null && type.location().toString().equals("irisworldgen:iris");
    }
}
