package art.arcane.auramterrain;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.function.LongBinaryOperator;

/** Per-RandomState climate inputs for the Auram Iris pilot. Biome selection stays with the live source. */
public final class IrisClimate {
    private static final int WATER_TOP = 62;
    private final Climate.Sampler source;
    private final LongBinaryOperator packedColumn;
    // The value holds only primitive column data. Workers must not retain the world through this cache.
    private final ThreadLocal<Column[]> columns = ThreadLocal.withInitial(() -> new Column[16]);

    private IrisClimate(Climate.Sampler source, LongBinaryOperator packedColumn) {
        this.source = source;
        this.packedColumn = packedColumn;
    }

    public static boolean isAdapted(Climate.Sampler sampler) {
        return sampler.depth() instanceof View;
    }

    public static Climate.Sampler adapt(Climate.Sampler sampler, LongBinaryOperator packedColumn) {
        if (sampler.depth() instanceof View view) {
            if (view.climate.packedColumn != packedColumn) {
                throw new IllegalStateException("Cannot share an Iris climate sampler across generators");
            }
            return sampler;
        }
        // Creation precedes LevelEvent.Load. Do not read a column until the engine is bound.
        IrisClimate climate = new IrisClimate(sampler, packedColumn);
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
            Terrain terrain = Terrain.decode(packedColumn.applyAsLong(x, z));
            // The five native horizontal axes are Y-independent in the pilot and Tectonic pack.
            var context = new DensityFunction.SinglePointContext(x, 0, z);
            column = project(x, z, terrain, (float) source.temperature().compute(context),
                    (float) source.humidity().compute(context), coordinate(source.continentalness(), context),
                    coordinate(source.erosion(), context), coordinate(source.weirdness(), context));
            column = column.extendShore(packedColumn);
            cache[slot] = column;
        }
        return column;
    }

    private static float coordinate(DensityFunction axis, DensityFunction.FunctionContext context) {
        // Compare against the same quantized bins as the native parameter trees.
        return Climate.unquantizeCoord(Climate.quantizeCoord((float) axis.compute(context)));
    }

    // TerrainColumn v1 uses signed, inclusive block heights and one wet-channel flag.
    record Terrain(int ground, int waterDepth, boolean channel) {
        static Terrain decode(long packed) {
            int ground = (short) packed;
            int water = (short) (packed >>> 16);
            int top = (short) (packed >>> 32);
            int role = (int) (packed >>> 48) & 0xff;
            if ((packed >>> 56) != 1 || role > 1 || water != Math.max(WATER_TOP, ground)
                    || top != water || (role == 1 && water == ground)) {
                throw new IllegalStateException("Invalid Iris v1 column 0x" + Long.toHexString(packed));
            }
            return new Terrain(ground, water - ground, role == 1);
        }
    }

    static Column project(int x, int z, Terrain terrain, float temperature, float humidity,
                          float continentalness, float erosion, float weirdness) {
        int ground = terrain.ground;
        int water = terrain.waterDepth;
        if (terrain.channel) {
            // Only a wet bed actually lowered by Iris gets a river target.
            continentalness = -.15f;
            weirdness = .035f * Math.max(-1f, Math.min(1f, weirdness));
        } else if (water > 0) {
            // Clear Atmospheric's basin above -.35 and Terralith's skylands from -.745 to -.455.
            continentalness = water <= 12 ? -.36f - .007f * water : Math.max(-.98f, -.76f - .01f * (water - 13));
        } else if (ground <= 64) {
            continentalness = -.17f + .02f * (ground - WATER_TOP);
            weirdness = avoidRiver(weirdness, .06f);
        } else {
            // Keep some regional variation even on the first block inland from the beach.
            float inland = unit((continentalness + 1.2f) / 1.725f);
            float relief = unit((ground - 64) / 24f);
            continentalness = Math.max(continentalness, -.09f + .64f * inland * inland + .42f * relief);
            if (ground < 76) {
                continentalness = -.09f + (continentalness + .09f) * (.08f + .92f * smooth(65, 76, ground));
            }

            // R80 has taller slopes. Taper the lowland lift before starting the highland ramp.
            if (ground < 77) {
                erosion += .12f * smooth(.15f, .5f, erosion) * (1 - smooth(.5f, .8f, erosion))
                        * (1 - smooth(68, 77, ground));
            } else if (ground > 80) {
                erosion += smooth(80, 128, ground) * (Math.min(erosion, -.89f + .095f * erosion) - erosion);
            }
            // Keep native valleys in the projected inland, low-erosion band.
            if (continentalness < .05f || erosion > -.40f) {
                weirdness = avoidRiver(weirdness, .09f);
            }
        }
        return new Column(x, z, ground, temperature, humidity, continentalness, erosion, weirdness);
    }

    private static float avoidRiver(float weirdness, float floor) {
        float magnitude = Math.abs(weirdness);
        return magnitude < 2 * floor ? Math.copySign(floor + .5f * magnitude, weirdness) : weirdness;
    }

    private static float smooth(float start, float end, float value) {
        float t = unit((value - start) / (end - start));
        return t * t * (3 - 2 * t);
    }

    private static float unit(float value) {
        return Math.min(1, Math.max(0, value));
    }

    record Column(int x, int z, int ground, float temperature, float humidity,
                  float continentalness, float erosion, float weirdness) {
        // Only non-channel water can extend the shore. The packed column includes pools as well as sea.
        Column extendShore(LongBinaryOperator packedColumn) {
            if (ground != 65 && ground != 66) {
                return this;
            }
            if (nonChannelWater(packedColumn, x - 8, z) || nonChannelWater(packedColumn, x + 8, z)
                    || nonChannelWater(packedColumn, x, z - 8) || nonChannelWater(packedColumn, x, z + 8)) {
                return new Column(x, z, ground, temperature, humidity, ground == 65 ? -.13f : -.12f, erosion, weirdness);
            }
            return this;
        }

        private static boolean nonChannelWater(LongBinaryOperator packedColumn, int x, int z) {
            Terrain neighbor = Terrain.decode(packedColumn.applyAsLong(x, z));
            return neighbor.waterDepth > 0 && !neighbor.channel;
        }

        float depth(int y) {
            // Start the extra deep-cave gradient below both sea-floor ground and Y=0.
            float depth = (ground - y) / 128f + Math.max(0, Math.min(0, ground) - y) / 192f;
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
