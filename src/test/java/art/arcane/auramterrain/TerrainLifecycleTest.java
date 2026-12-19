package art.arcane.auramterrain;

import art.arcane.auramterrain.util.ChunkNoisePool;
import art.arcane.auramterrain.util.ParallelWorldgenWork;
import art.arcane.auramterrain.util.SurfaceBiomeSampler;
import art.arcane.auramterrain.util.TerrainNoisePool;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.BiomeManager;
import org.junit.Test;

import java.util.Random;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.junit.Assert.*;

public class TerrainLifecycleTest {
    @Test
    public void samplesAgreeWithVanillaAcrossSeedsAndSlotCollisions() {
        for (long seed : new long[]{0, -813219, Long.MAX_VALUE, Long.MIN_VALUE}) {
            var random = new Random(seed);
            long[] columns = new long[2];
            var reference = new BiomeManager((quartX, quartY, quartZ) -> {
                columns[0] = BlockPos.asLong(quartX, quartY, quartZ);
                return null;
            }, seed);
            var sampler = new SurfaceBiomeSampler(seed, (quartX, quartY, quartZ) -> {
                columns[1] = BlockPos.asLong(quartX, quartY, quartZ);
                return null;
            });
            for (int sample = 0; sample < 4096; sample++) {
                var point = new BlockPos(random.nextInt(2048) - 1024, random.nextInt(384) - 64, random.nextInt(2048) - 1024);
                reference.getBiome(point);
                sampler.apply(point);
                assertEquals(columns[0], columns[1]);
            }
        }
    }

    @Test
    public void workerIsCleanAfterNestedFailureAndWorldStop() throws Exception {
        var worker = Executors.newSingleThreadExecutor();
        try {
            worker.submit(() -> {
                assertFalse(ParallelWorldgenWork.isActive());
                assertThrows(IllegalStateException.class, () -> ParallelWorldgenWork.run(() ->
                        ParallelWorldgenWork.run(() -> {
                            assertTrue(ParallelWorldgenWork.isActive());
                            throw new IllegalStateException();
                        })));
                assertFalse(ParallelWorldgenWork.isActive());
            }).get();
            var idle = ChunkNoisePool.class.getDeclaredField("IDLE");
            idle.setAccessible(true);
            @SuppressWarnings("unchecked")
            var entries = (Map<Object, Object>) idle.get(null);
            entries.put(new Object(), new Object());
            assertFalse(entries.isEmpty());
            var epoch = TerrainNoisePool.class.getDeclaredField("generation");
            epoch.setAccessible(true);
            int before = epoch.getInt(null);
            AuramTerrain.invalidatePools();
            assertTrue(entries.isEmpty());
            assertEquals(before + 1, epoch.getInt(null));
            worker.submit(() -> assertFalse(ParallelWorldgenWork.isActive())).get();
        } finally {
            worker.shutdownNow();
        }
    }
}
