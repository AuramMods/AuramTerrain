package art.arcane.auramterrain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.CheckerboardColumnBiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidStructure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongBinaryOperator;
import java.util.function.LongFunction;
import java.util.function.Supplier;

import static org.junit.Assert.*;

/** Standalone with mapped Forge ChunkGenerator and RandomState transformed by both Iris climate mixins. */
public final class IrisBiomeBindingSmoke {
    private static final long SEED = -123456789L;

    private static class Legacy extends NoiseBasedChunkGenerator implements LongBinaryOperator {
        boolean iris = true;

        Legacy(BiomeSource source, Holder<NoiseGeneratorSettings> settings) {
            super(source, settings);
        }

        @Override
        public Optional<ResourceKey<Codec<? extends ChunkGenerator>>> getTypeNameForDataFixer() {
            return iris ? Optional.of(ResourceKey.create(Registries.CHUNK_GENERATOR,
                    ResourceLocation.tryParse("irisworldgen:iris"))) : super.getTypeNameForDataFixer();
        }

        @Override
        public long applyAsLong(long x, long z) {
            throw new AssertionError("Terrain sampled before level load");
        }
    }

    private static final class Adapter extends Legacy implements LongFunction<BiomeSource> {
        final List<Holder<Biome>> reads = new ArrayList<>();
        final BiomeGenerationSettings override;
        BiomeSource next;
        int calls;

        Adapter(BiomeSource source, Holder<NoiseGeneratorSettings> settings, BiomeGenerationSettings override) {
            super(source, settings);
            this.override = override;
            next = source;
        }

        @Override
        public BiomeSource apply(long seed) {
            assertEquals(SEED, seed);
            calls++;
            return next;
        }

        @Override
        @SuppressWarnings("deprecation")
        public BiomeGenerationSettings getBiomeGenerationSettings(Holder<Biome> biome) {
            reads.add(biome);
            return biome.is(Biomes.DESERT) ? override : super.getBiomeGenerationSettings(biome);
        }
    }

    @SuppressWarnings("unchecked")
    private static Supplier<List<FeatureSorter.StepFeatureData>> features(ChunkGenerator generator) throws Exception {
        var field = ChunkGenerator.class.getDeclaredField("featuresPerStep");
        field.setAccessible(true);
        return (Supplier<List<FeatureSorter.StepFeatureData>>) field.get(generator);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var lookup = VanillaRegistries.createLookup();
        var biomes = lookup.lookupOrThrow(Registries.BIOME);
        var settings = lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var plains = biomes.getOrThrow(Biomes.PLAINS);
        var desert = biomes.getOrThrow(Biomes.DESERT);
        var override = biomes.getOrThrow(Biomes.THE_VOID).value().getGenerationSettings();
        var nativeSource = new FixedBiomeSource(plains);
        var expanded = new CheckerboardColumnBiomeSource(HolderSet.direct(plains, desert), 0);
        var sets = new MappedRegistry<>(Registries.STRUCTURE_SET, Lifecycle.stable());
        var pyramid = new DesertPyramidStructure(new Structure.StructureSettings(HolderSet.direct(desert), Map.of(),
                GenerationStep.Decoration.SURFACE_STRUCTURES, TerrainAdjustment.NONE));
        Registry.register(sets, "test:desert", new StructureSet(Holder.direct(pyramid),
                new RandomSpreadStructurePlacement(32, 8, RandomSpreadType.LINEAR, 1)));
        sets.freeze();

        var legacy = new Legacy(nativeSource, settings);
        var legacyFeatures = features(legacy);
        var oldState = RandomState.create(settings.value(), lookup.lookupOrThrow(Registries.NOISE), SEED);
        legacy.createState(sets.asLookup(), oldState, SEED);
        assertTrue(IrisClimate.isAdapted(oldState.sampler()));
        assertSame(nativeSource, legacy.getBiomeSource());
        assertSame(legacyFeatures, features(legacy));

        var generator = new Adapter(nativeSource, settings, override);
        var state = RandomState.create(settings.value(), lookup.lookupOrThrow(Registries.NOISE), SEED);
        var original = features(generator);
        var sampler = state.sampler();
        generator.iris = false;
        generator.createState(sets.asLookup(), state, SEED);
        assertEquals(0, generator.calls);
        assertSame(sampler, state.sampler());
        assertSame(original, features(generator));

        generator.iris = true;
        assertTrue(generator.createState(sets.asLookup(), state, SEED).possibleStructureSets().isEmpty());
        assertSame(original, features(generator));
        var adapted = state.sampler();
        assertTrue(IrisClimate.isAdapted(adapted));
        generator.next = expanded;
        assertEquals(1, generator.createState(sets.asLookup(), state, SEED).possibleStructureSets().size());
        assertSame(expanded, generator.getBiomeSource());
        assertSame(adapted, state.sampler());
        var updated = features(generator);
        assertNotSame(original, updated);
        assertTrue(generator.reads.isEmpty());
        var sorted = updated.get();
        assertEquals(List.of(plains, desert), generator.reads);
        var expected = FeatureSorter.buildFeaturesPerStep(
                List.of(plains.value().getGenerationSettings(), override), BiomeGenerationSettings::features, true);
        assertEquals(expected.stream().map(FeatureSorter.StepFeatureData::features).toList(),
                sorted.stream().map(FeatureSorter.StepFeatureData::features).toList());

        generator.createState(sets.asLookup(), state, SEED);
        assertEquals(3, generator.calls);
        assertSame(updated, features(generator));
        assertSame(sorted, updated.get());
        assertEquals(2, generator.reads.size());
        assertSame(adapted, state.sampler());
        System.out.println("PASS legacy, non-Iris, unchanged, adapted, expanded, repeated, structure sets 0 -> 1, "
                + sorted.size() + " lazy feature steps in effective order");
    }
}
