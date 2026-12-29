package art.arcane.auramterrain;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongBinaryOperator;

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

    private static void checkShore(Climate.Sampler source) {
        // Quart (-1, 1) anchors at block (-4, 4). Two probes cross zero.
        long[][] neighbors = {{-12, 4}, {4, 4}, {-4, -4}, {-4, 12}};
        for (int hit = 0; hit < neighbors.length; hit++) {
            long[] wet = neighbors[hit];
            AtomicInteger calls = new AtomicInteger();
            var sampler = IrisClimate.adapt(source, (x, z) -> {
                calls.incrementAndGet();
                if (x == -4 && z == 4) return 0x0100004100410041L;
                return x == wet[0] && z == wet[1] ? 0x0100003e003e003dL : 0x0101003e003e003dL;
            });
            assertEquals(new Climate.TargetPoint(1250, -2500, -1300, 2737, 78, 1025), sampler.sample(-1, 16, 1));
            assertEquals(-1300, sampler.sample(-1, -8, 1).continentalness());
            assertEquals(hit + 2, calls.get());
        }

        AtomicInteger attempts = new AtomicInteger();
        var retry = IrisClimate.adapt(source, (x, z) -> {
            if (x == -4 && z == 4) return 0x0100004200420042L;
            return attempts.incrementAndGet() == 1 ? 0L : 0x0100003e003effd7L;
        });
        assertThrows(IllegalStateException.class, () -> retry.sample(-1, 16, 1));
        assertEquals(-1200, retry.sample(-1, 16, 1).continentalness());
        assertEquals(2, attempts.get());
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
        LongBinaryOperator packedColumn = (x, z) -> {
            assertEquals(-4, x);
            assertEquals(-8, z);
            return switch (attempts.incrementAndGet()) {
                case 1 -> throw new IllegalStateException("unbound");
                case 2 -> 0x0102003e003e0038L;
                default -> 0x0101003e003e0038L;
            };
        };
        var sampler = IrisClimate.adapt(source, packedColumn);
        assertSame(sampler, IrisClimate.adapt(sampler, packedColumn));
        assertSame(source.spawnTarget(), sampler.spawnTarget());
        assertTrue(IrisClimate.isAdapted(sampler));
        assertSame(sampler, IrisClimate.forFill(sampler, chunk));
        assertThrows(IllegalStateException.class, () -> IrisClimate.adapt(sampler, (x, z) -> 74));
        assertEquals(0, attempts.get());
        assertEquals("unbound", assertThrows(IllegalStateException.class, () -> sampler.sample(-1, 0, -2)).getMessage());
        assertThrows(IllegalStateException.class, () -> sampler.sample(-1, 12, -2));
        assertEquals(0, axes.get());
        var river = sampler.sample(-1, 12, -2);
        assertEquals(new Climate.TargetPoint(1250, -2500, -1500, 2500, 625, 8), river);
        assertEquals(0, sampler.sample(-1, 14, -2).depth());
        assertTrue(sampler.sample(-1, -16, -2).depth() > 10000);
        assertEquals(3, attempts.get());
        assertEquals(5, axes.get());
        var other = IrisClimate.adapt(source, (x, z) -> 0x0100003e003effd7L);
        assertEquals(new Climate.TargetPoint(1250, -2500, -9800, 2500, -6953, 250), other.sample(-1, 12, -2));
        assertEquals(river, sampler.sample(-1, 12, -2));
        assertEquals(10, axes.get());

        var worker = Executors.newSingleThreadExecutor();
        try {
            assertEquals(river, worker.submit(() -> sampler.sample(-1, 12, -2)).get());
            assertEquals(river, worker.submit(() -> sampler.sample(-1, 12, -2)).get());
        } finally {
            worker.shutdownNow();
        }
        assertEquals(4, attempts.get());
        assertEquals(15, axes.get());

        var uncut = IrisClimate.adapt(source, (x, z) -> 0x0100003e003e0038L);
        assertEquals(new Climate.TargetPoint(1250, -2500, -4020, 2500, 625, 250), uncut.sample(-1, 12, -2));
        var coast = IrisClimate.adapt(source, (x, z) -> 0x0100004100410041L);
        assertEquals(new Climate.TargetPoint(1250, -2500, -583, 2737, 78, 1025), coast.sample(-1, 16, -2));
        var peak = IrisClimate.adapt(source, (x, z) -> 0x010000a000a000a0L);
        assertEquals(new Climate.TargetPoint(1250, -2500, 7076, -8662, 0, 250), peak.sample(-1, 40, -2));
        assertEquals(7500, peak.sample(-1, 16, -2).depth());

        checkShore(source);
        axes.set(0);
        AtomicInteger columns = new AtomicInteger();
        var fill = IrisClimate.adapt(source, (x, z) -> {
            columns.incrementAndGet();
            long ground = 68 + x - z;
            long top = Math.max(62, ground);
            return (1L << 56) | (top << 32) | (top << 16) | ground;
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
        System.out.println("PASS controls, cold and invalid retry, quantized channel, sea, coast, shore probes, peak, signed quarts, state and thread isolation, 4352 samples / 16 columns, eviction");
    }
}
