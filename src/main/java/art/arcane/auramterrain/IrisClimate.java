package art.arcane.auramterrain;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.function.IntBinaryOperator;

/** Per-RandomState climate inputs for the Auram Iris pilot. Biome selection stays with the live source. */
public final class IrisClimate {
    private static final int WATER_TOP = 62;
    private final Climate.Sampler source;
    private final IntBinaryOperator groundY;
    // The value holds only primitive column data. Workers must not retain the world through this cache.
    private final ThreadLocal<Column[]> columns = ThreadLocal.withInitial(() -> new Column[16]);

    private IrisClimate(Climate.Sampler source, IntBinaryOperator groundY) {
        this.source = source;
        this.groundY = groundY;
    }

    public static boolean isAdapted(Climate.Sampler sampler) {
        return sampler.depth() instanceof View;
    }

    public static Climate.Sampler adapt(Climate.Sampler sampler, IntBinaryOperator groundY) {
        if (sampler.depth() instanceof View view) {
            if (view.climate.groundY != groundY) {
                throw new IllegalStateException("Cannot share an Iris climate sampler across generators");
            }
            return sampler;
        }
        // Creation precedes LevelEvent.Load. Do not read a column until the engine is bound.
        IrisClimate climate = new IrisClimate(sampler, groundY);
        return new Climate.Sampler(new View(climate, Axis.TEMPERATURE), new View(climate, Axis.HUMIDITY),
                new View(climate, Axis.CONTINENTALNESS), new View(climate, Axis.EROSION),
                new View(climate, Axis.DEPTH), new View(climate, Axis.WEIRDNESS), sampler.spawnTarget());
    }

    public static Climate.Sampler forFill(Climate.Sampler state, Climate.Sampler chunk) {
        return isAdapted(state) ? state : chunk;
    }

    private Column column(int x, int z) {
        // Climate.Sampler already converted quarts to blocks. Keep all 4x4 columns across section fills.
        int slot = ((x >> 2) & 3) | (z & 12);
        Column[] cache = columns.get();
        Column column = cache[slot];
        if (column == null || column.x != x || column.z != z) {
            int ground = groundY.applyAsInt(x, z);
            // The five native horizontal axes are Y-independent in the pilot and Tectonic pack.
            var context = new DensityFunction.SinglePointContext(x, 0, z);
            column = project(x, z, ground, (float) source.temperature().compute(context),
                    (float) source.humidity().compute(context), coordinate(source.continentalness(), context),
                    coordinate(source.erosion(), context), coordinate(source.weirdness(), context));
            cache[slot] = column;
        }
        return column;
    }

    private static float coordinate(DensityFunction axis, DensityFunction.FunctionContext context) {
        // Compare against the same quantized bins as the native parameter trees.
        return Climate.unquantizeCoord(Climate.quantizeCoord((float) axis.compute(context)));
    }

    static Column project(int x, int z, int ground, float temperature, float humidity,
                          float continentalness, float erosion, float weirdness) {
        int water = WATER_TOP - ground;
        if (water > 0) {
            if (water <= 8 && Math.abs(weirdness) < .05f && continentalness > -.19f) {
                // Retain native valley corridors only where the pilot actually has shallow water.
                continentalness = -.15f;
                weirdness *= .8f;
            } else {
                // Clear Atmospheric's basin above -.35 and Terralith's skylands from -.745 to -.455.
                continentalness = water <= 12 ? -.36f - .007f * water : Math.max(-.98f, -.76f - .01f * (water - 13));
            }
        } else {
            // Tectonic's continental branch tops out at .525. Keep its variation over Iris land.
            float inland = unit((continentalness + 1.2f) / 1.725f);
            float relief = unit((ground - 64) / 24f);
            continentalness = ground <= 64 ? -.17f + .02f * (ground - WATER_TOP)
                    : Math.max(continentalness, -.09f + .64f * inland * inland + .42f * relief);
            float ridge = unit((ground - 72) / 24f);
            ridge = ridge * ridge * (3 - 2 * ridge);
            erosion += ridge * (Math.min(erosion, -.89f + .095f * erosion) - erosion);
            if (Math.abs(weirdness) < .12f) {
                weirdness = Math.copySign(.06f + .5f * Math.abs(weirdness), weirdness);
            }
        }
        return new Column(x, z, ground, temperature, humidity, continentalness, erosion, weirdness);
    }

    private static float unit(float value) {
        return Math.min(1, Math.max(0, value));
    }

    record Column(int x, int z, int ground, float temperature, float humidity,
                  float continentalness, float erosion, float weirdness) {
        float depth(int y) {
            // Anchor Tectonic's gradient at Iris ground and reach deep caves below the pilot's short hills.
            float depth = (ground - y) / 128f + Math.max(0, -y) / 192f;
            return Math.min(y >= 32 ? .8f : 2f, depth);
        }
    }

    private enum Axis { TEMPERATURE, HUMIDITY, CONTINENTALNESS, EROSION, DEPTH, WEIRDNESS }

    private record View(IrisClimate climate, Axis axis) implements DensityFunction.SimpleFunction {
        @Override
        public double compute(FunctionContext context) {
            Column column = climate.column(context.blockX(), context.blockZ());
            return switch (axis) {
                case TEMPERATURE -> column.temperature;
                case HUMIDITY -> column.humidity;
                case CONTINENTALNESS -> column.continentalness;
                case EROSION -> column.erosion;
                case DEPTH -> column.depth(context.blockY());
                case WEIRDNESS -> column.weirdness;
            };
        }

        @Override public double minValue() { return Double.NEGATIVE_INFINITY; }
        @Override public double maxValue() { return Double.POSITIVE_INFINITY; }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            throw new UnsupportedOperationException("Iris climate views are runtime-only");
        }
    }
}
