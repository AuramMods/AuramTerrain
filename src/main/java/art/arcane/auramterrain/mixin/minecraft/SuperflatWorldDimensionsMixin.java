package art.arcane.auramterrain.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Registry;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(WorldDimensions.class)
public abstract class SuperflatWorldDimensionsMixin {
    @Shadow public abstract ChunkGenerator overworld();

    @ModifyVariable(method = "bake", at = @At("HEAD"), argsOnly = true)
    private Registry<LevelStem> auram$preserveSuperflatGenerator(Registry<LevelStem> datapackDimensions) {
        if (!(overworld() instanceof FlatLevelSource flatGenerator)) return datapackDimensions;

        LevelStem datapackOverworld = datapackDimensions.get(LevelStem.OVERWORLD);
        if (datapackOverworld == null) return datapackDimensions;

        // Baking prefers the datapack stem. Keep its dimension type while preserving the selected flat settings.
        return WorldDimensions.withOverworld(datapackDimensions, datapackOverworld.type(), flatGenerator);
    }

    @WrapMethod(method = "bake")
    private WorldDimensions.Complete auram$preserveIrisGenerator(Registry<LevelStem> datapackDimensions,
                                                                Operation<WorldDimensions.Complete> original) {
        // Witchery copies the baked generator into Dream at RETURN. Restore Iris only after Dream has resolved.
        var baked = original.call(datapackDimensions);
        var selected = overworld();
        var current = baked.dimensions().getOrThrow(LevelStem.OVERWORLD);
        if (current.generator() == selected || selected.getTypeNameForDataFixer()
                .filter(key -> key.location().toString().equals("irisworldgen:iris")).isEmpty()) {
            return baked;
        }

        return new WorldDimensions.Complete(
                WorldDimensions.withOverworld(baked.dimensions(), current.type(), selected),
                baked.specialWorldProperty());
    }
}
