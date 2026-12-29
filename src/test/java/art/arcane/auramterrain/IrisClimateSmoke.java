package art.arcane.auramterrain;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntBinaryOperator;

import static org.junit.Assert.*;

/** Standalone with official-name vanilla 1.20.1 first. DensityFunction initializes Minecraft registries. */
public final class IrisClimateSmoke {
    private record Input(float value, AtomicInteger calls) implements DensityFunction.SimpleFunction {
        @Override
        public double compute(FunctionContext context) {
            assertEquals(0, context.blockY());
            calls.incrementAndGet();
            return value;
        }

        @Override public double minValue() { return value; }
        @Override public double maxValue() { return value; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { throw new AssertionError(); }
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        AtomicInteger axes = new AtomicInteger();
        AtomicInteger depths = new AtomicInteger();
        var source = new Climate.Sampler(new Input(.125f, axes), new Input(-.25f, axes),
                new Input(.125f, axes), new Input(.25f, axes), new Input(.75f, depths),
                new Input(.025f, axes), List.of(Climate.parameters(0, 0, 0, 0, 0, 0, 0)));
        var chunk = Climate.empty();
        assertFalse(IrisClimate.isAdapted(source));
        assertSame(chunk, IrisClimate.forFill(source, chunk));

        AtomicInteger attempts = new AtomicInteger();
        IntBinaryOperator ground = (x, z) -> {
            assertEquals(-4, x);
            assertEquals(-8, z);
            if (attempts.incrementAndGet() == 1) throw new IllegalStateException("unbound");
            return 56;
        };
        var sampler = IrisClimate.adapt(source, ground);
        assertSame(sampler, IrisClimate.adapt(sampler, ground));
        assertSame(source.spawnTarget(), sampler.spawnTarget());
        assertTrue(IrisClimate.isAdapted(sampler));
        assertSame(sampler, IrisClimate.forFill(sampler, chunk));
        assertThrows(IllegalStateException.class, () -> IrisClimate.adapt(sampler, (x, z) -> 74));
        assertEquals(0, attempts.get());
        assertEquals("unbound", assertThrows(IllegalStateException.class, () -> sampler.sample(-1, 0, -2)).getMessage());
        assertEquals(0, axes.get());
        var river = sampler.sample(-1, 12, -2);
        assertEquals(Climate.target(.125f, -.25f, -.15f, .25f, .0625f, .025f * .8f), river);
        assertEquals(0, sampler.sample(-1, 14, -2).depth());
        assertTrue(sampler.sample(-1, -16, -2).depth() > 10000);
        assertEquals(2, attempts.get());
        assertEquals(5, axes.get());
        var other = IrisClimate.adapt(source, (x, z) -> -1);
        assertEquals(Climate.quantizeCoord(-.98f), other.sample(-1, 12, -2).continentalness());
        assertEquals(river, sampler.sample(-1, 12, -2));
        assertEquals(10, axes.get());

        var worker = Executors.newSingleThreadExecutor();
        try {
            assertEquals(river, worker.submit(() -> sampler.sample(-1, 12, -2)).get());
            assertEquals(river, worker.submit(() -> sampler.sample(-1, 12, -2)).get());
        } finally {
            worker.shutdownNow();
        }
        assertEquals(3, attempts.get());
        assertEquals(15, axes.get());

        axes.set(0);
        AtomicInteger columns = new AtomicInteger();
        var fill = IrisClimate.adapt(source, (x, z) -> {
            columns.incrementAndGet();
            return 68 + x - z;
        });
        for (int section = -4; section < 64; section++) {
            for (int x = -4; x < 0; x++) {
                for (int y = section * 4; y < section * 4 + 4; y++) {
                    for (int z = 0; z < 4; z++) {
                        var point = fill.sample(x, y, z);
                        assertEquals(Climate.quantizeCoord((68 + 4 * (x - z - y)) / 128f
                                + Math.max(0, -4 * y) / 192f), point.depth());
                    }
                }
            }
        }
        assertEquals(16, columns.get());
        assertEquals(80, axes.get());
        var before = fill.sample(-4, 8, 0);
        assertNotEquals(before, fill.sample(0, 8, 0));
        assertEquals(before, fill.sample(-4, 8, 0));
        assertEquals(18, columns.get());
        assertEquals(0, depths.get());
        assertEquals(Climate.target(.125f, -.25f, .125f, .25f, .75f, .025f), source.sample(-1, 0, -2));
        assertEquals(1, depths.get());
        System.out.println("PASS controls, cold retry, signed quarts, state and thread isolation, 4352 samples / 16 columns, eviction");
    }
}
