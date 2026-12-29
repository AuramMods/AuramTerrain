package art.arcane.auramterrain.mixin.terrablender;

import art.arcane.auramterrain.util.IrisRegionOrder;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.function.IntBinaryOperator;

@Pseudo
@Mixin(targets = "terrablender.util.LevelUtils", remap = false)
public abstract class IrisRegionInitializationMixin {
    @WrapMethod(method = "initializeBiomes")
    private static void auram$initializeRegions(RegistryAccess registries, Holder<DimensionType> type,
            ResourceKey<LevelStem> stem, ChunkGenerator generator, long seed, Operation<Void> original) {
        boolean iris = LevelStem.OVERWORLD.equals(stem) && generator instanceof IntBinaryOperator
                && generator.getTypeNameForDataFixer()
                .filter(key -> key.location().toString().equals("irisworldgen:iris")).isPresent();
        IrisRegionOrder.duringInitialization(iris, () -> original.call(registries, type, stem, generator, seed));
    }
}
