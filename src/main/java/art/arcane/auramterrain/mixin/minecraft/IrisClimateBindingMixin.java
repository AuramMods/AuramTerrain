package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.IrisClimate;
import com.google.common.base.Suppliers;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.LongBinaryOperator;
import java.util.function.LongFunction;
import java.util.function.Supplier;

@Mixin(ChunkGenerator.class)
public abstract class IrisClimateBindingMixin {
    @Shadow @Final @Mutable protected BiomeSource biomeSource;
    @Shadow @Final @Mutable private Supplier<List<FeatureSorter.StepFeatureData>> featuresPerStep;

    @Inject(method = "createState", at = @At("HEAD"))
    private void auram$bindIrisClimate(HolderLookup<StructureSet> structures, RandomState state, long seed,
                                       CallbackInfoReturnable<ChunkGeneratorStructureState> callback) {
        ChunkGenerator generator = (ChunkGenerator) (Object) this;
        var type = generator.getTypeNameForDataFixer().orElse(null);
        if (type == null || !type.location().toString().equals("irisworldgen:iris")) return;
        if (!(generator instanceof LongBinaryOperator columns)) {
            throw new IllegalStateException("Iris climate requires AuramIris with the v1 packed column callback");
        }
        // Blueprint captures its final source in the feature supplier. Rebase both before
        // createState filters structure sets, even if this RandomState is already adapted.
        if (generator instanceof LongFunction<?> factory) {
            if (!(factory.apply(seed) instanceof BiomeSource source)) {
                throw new IllegalStateException("Iris biome factory did not return a biome source");
            }
            if (source != biomeSource) {
                @SuppressWarnings("deprecation")
                var features = Suppliers.memoize(() -> FeatureSorter.buildFeaturesPerStep(
                        List.copyOf(source.possibleBiomes()), biome -> generator.getBiomeGenerationSettings(biome).features(), true));
                biomeSource = source;
                featuresPerStep = features;
            }
        }

        var original = state.sampler();
        var sampler = IrisClimate.adapt(original, columns);
        if (sampler == original) return;

        // Fabric Biome API seeds the original sampler in RandomState and reads it in NoiseChunk.
        for (var hook : original.getClass().getInterfaces()) {
            if (!hook.getName().equals("net.fabricmc.fabric.impl.biome.MultiNoiseSamplerHooks")) continue;
            try {
                var liveSeed = hook.getMethod("fabric_getSeed").invoke(original);
                hook.getMethod("fabric_setSeed", long.class).invoke(sampler, liveSeed);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Cannot transfer Fabric Biome API seed to Iris climate sampler", failure);
            }
            break;
        }
        ((IrisClimateAccess) (Object) state).auram$setIrisSampler(sampler);
    }
}
