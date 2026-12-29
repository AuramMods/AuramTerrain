package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.IrisClimate;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.LongBinaryOperator;

@Mixin(ChunkGenerator.class)
public abstract class IrisClimateBindingMixin {
    @Inject(method = "createState", at = @At("HEAD"))
    private void auram$bindIrisClimate(HolderLookup<StructureSet> structures, RandomState state, long seed,
                                       CallbackInfoReturnable<ChunkGeneratorStructureState> callback) {
        ChunkGenerator generator = (ChunkGenerator) (Object) this;
        var type = generator.getTypeNameForDataFixer().orElse(null);
        if (type == null || !type.location().toString().equals("irisworldgen:iris")) return;
        if (!(generator instanceof LongBinaryOperator columns)) {
            throw new IllegalStateException("Iris climate requires AuramIris with the v1 packed column callback");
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
