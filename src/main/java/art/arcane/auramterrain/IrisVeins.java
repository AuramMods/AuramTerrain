package art.arcane.auramterrain;

import art.arcane.auramterrain.mixin.minecraft.OreVeinifierAccess;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;

/** Samples only the routed vein inputs. Running NoiseChunk's cell loop would also evaluate terrain density. */
public final class IrisVeins {
    // Bounds of OreVeinifier.VeinType in 1.20.1. Iris supplies raw stone positions in these bands.
    private static final int MIN_Y = -60;
    private static final int MAX_Y = 50;

    private IrisVeins() {}

    /** The returned filler belongs to this chunk and uses absolute block coordinates. */
    public static NoiseChunk.BlockStateFiller create(RandomState random, ChunkPos pos, NoiseSettings settings) {
        var interpolated = DensityFunctions.interpolated(DensityFunctions.zero()).codec();
        DensityFunction.Visitor visitor = function -> {
            if (function instanceof DensityFunctions.MarkerOrMarked marker && marker.codec() == interpolated) {
                return Grid.sample(marker.wrapped(), pos, settings.getCellWidth(), settings.getCellHeight());
            }
            return function;
        };
        var router = random.router();
        return OreVeinifierAccess.auram$create(router.veinToggle().mapAll(visitor),
                router.veinRidged().mapAll(visitor), router.veinGap().mapAll(visitor), random.oreRandom());
    }

    // Keep each interpolation marker in its original place, including inside abs/max in vein_ridged.
    private record Grid(int originX, int originY, int originZ, int width, int height, int row, int layer,
                        double[] values, double minValue, double maxValue) implements DensityFunction.SimpleFunction {
        static Grid sample(DensityFunction source, ChunkPos pos, int width, int height) {
            int x0 = Math.floorDiv(pos.getMinBlockX(), width) * width;
            int y0 = Math.floorDiv(MIN_Y, height) * height;
            int z0 = Math.floorDiv(pos.getMinBlockZ(), width) * width;
            // The last cell needs both its lower and upper corners, even at a chunk edge.
            int nx = (pos.getMaxBlockX() - x0) / width + 2;
            int ny = (MAX_Y - y0) / height + 2;
            int nz = (pos.getMaxBlockZ() - z0) / width + 2;
            double[] values = new double[nx * ny * nz];
            int index = 0;
            for (int y = 0; y < ny; y++) {
                for (int z = 0; z < nz; z++) {
                    for (int x = 0; x < nx; x++) {
                        values[index++] = source.compute(new SinglePointContext(
                                x0 + x * width, y0 + y * height, z0 + z * width));
                    }
                }
            }
            return new Grid(x0, y0, z0, width, height, nx, nx * nz, values, source.minValue(), source.maxValue());
        }

        @Override
        public double compute(FunctionContext point) {
            int x = point.blockX() - originX;
            int y = point.blockY() - originY;
            int z = point.blockZ() - originZ;
            int i = (y / height) * layer + (z / width) * row + x / width;
            int j = i + row;
            // Match NoiseInterpolator.updateForY, updateForX, updateForZ, including rounding order.
            return Mth.lerp3((double) (y % height) / height, (double) (x % width) / width, (double) (z % width) / width,
                    values[i], values[i + layer], values[i + 1], values[i + 1 + layer],
                    values[j], values[j + layer], values[j + 1], values[j + 1 + layer]);
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            throw new UnsupportedOperationException("Chunk-local vein samples cannot be serialized");
        }
    }
}
