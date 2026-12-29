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

import java.util.function.IntBinaryOperator;

@Mixin(ChunkGenerator.class)
public abstract class IrisClimateBindingMixin {
    @Inject(method = "createState", at = @At("HEAD"))
    private void auram$bindIrisClimate(HolderLookup<StructureSet> structures, RandomState state, long seed,
                                       CallbackInfoReturnable<ChunkGeneratorStructureState> callback) {
        ChunkGenerator generator = (ChunkGenerator) (Object) this;
        var type = generator.getTypeNameForDataFixer().orElse(null);
        if (type == null || !type.location().toString().equals("irisworldgen:iris")) return;
        var sampler = IrisClimate.adapt(state.sampler(), (IntBinaryOperator) generator);
        ((IrisClimateAccess) (Object) state).auram$setIrisSampler(sampler);
    }
}
