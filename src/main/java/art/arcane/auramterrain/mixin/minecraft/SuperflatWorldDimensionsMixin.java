package art.arcane.auramterrain.mixin.minecraft;

import art.arcane.auramterrain.IrisVeins;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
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
        ChunkGenerator selected = overworld();
        boolean iris = auram$isIris(selected);

        // Witchery can copy the baked Overworld into Dream at RETURN. Even without a datapack
        // Overworld it must see a plain generator, never the Iris preset instance.
        if (iris && selected instanceof NoiseBasedChunkGenerator noise && selected instanceof UnaryOperator<?>
                && datapackDimensions.get(LevelStem.OVERWORLD) == null) {
            var stem = ((WorldDimensions) (Object) this).get(LevelStem.OVERWORLD).orElseThrow();
            var plain = new NoiseBasedChunkGenerator(noise.getBiomeSource(), noise.generatorSettings());
            datapackDimensions = WorldDimensions.withOverworld(datapackDimensions, stem.type(), plain);
        }

        var baked = original.call(datapackDimensions);
        if (!iris) return baked;

        var current = baked.dimensions().getOrThrow(LevelStem.OVERWORLD);
        var dream = baked.dimensions().get(ResourceLocation.tryParse("witchery:dream"));
        if (dream != null && auram$isIris(dream.generator())) {
            throw new IllegalStateException("witchery:dream cannot use the Iris Overworld generator");
        }

        ChunkGenerator replacement = selected;
        if (selected instanceof UnaryOperator<?> operator) {
            if (!(selected instanceof NoiseBasedChunkGenerator)) {
                throw new IllegalStateException("The selected Iris operator must be a noise generator");
            }
            if (!(current.generator() instanceof NoiseBasedChunkGenerator base) || auram$isIris(base)) {
                throw new IllegalStateException("Iris requires a non-Iris noise Overworld base, got "
                        + current.generator().getClass().getName());
            }
            // AuramIris 5.1 supplies a fresh generator using the winning source and settings holder.
            @SuppressWarnings("unchecked")
            var handoff = (UnaryOperator<NoiseBasedChunkGenerator>) operator;
            var live = handoff.apply(base);
            if (live == null || live == selected || !auram$isIris(live)
                    || live.getBiomeSource() != base.getBiomeSource()
                    || live.generatorSettings() != base.generatorSettings()) {
                throw new IllegalStateException("Expected fresh Iris with the baked Overworld biome source and settings");
            }
            if (!(live instanceof Consumer<?> receiver)) {
                throw new IllegalStateException("The Iris Overworld generator cannot receive the ore vein factory");
            }
            // Resolve settings at fill time. Startup modifiers may replace the baked holder.
            @SuppressWarnings("unchecked")
            var veins = (Consumer<BiFunction<RandomState, ChunkPos, NoiseChunk.BlockStateFiller>>) receiver;
            veins.accept((random, pos) -> IrisVeins.create(random, pos, live.generatorSettings().value().noiseSettings()));
            replacement = live;
        } else if (current.generator() == selected) {
            // AuramIris 5.0 has no operator. Keep its selected generator.
            return baked;
        }

        return new WorldDimensions.Complete(
                WorldDimensions.withOverworld(baked.dimensions(), current.type(), replacement),
                baked.specialWorldProperty());
    }

    private static boolean auram$isIris(ChunkGenerator generator) {
        return generator.getTypeNameForDataFixer()
                .filter(key -> key.location().toString().equals("irisworldgen:iris")).isPresent();
    }
}
