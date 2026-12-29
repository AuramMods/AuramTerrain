package art.arcane.auramterrain.redwood;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class RedwoodPlacementTest {
    private static final BlockPos ORIGIN = new BlockPos(-16, 72, 15);
    private static final RedwoodShapes.Shape LARGE = RedwoodShapes.select(104729, -16, 15, 3);

    @Test
    public void everyOrientationWritesExactlyTheValidatedTreeAcrossChunkSeams() {
        for (int width = 1; width <= 3; width++) {
            Set<RedwoodShapes.Shape> shapes = new HashSet<>();
            for (int x = -16; x < 16; x++) {
                for (int z = -16; z < 16; z++) shapes.add(RedwoodShapes.select(104729, x, z, width));
            }
            assertEquals(64, shapes.size());
            for (var shape : shapes) {
                var plot = new Plot();
                assertTrue(RedwoodPlacement.place(plot, ORIGIN, shape));
                assertEquals(1, plot.finishes);
                assertEquals(shape.size(), plot.writes.size());
                for (int i = 0; i < shape.size(); i++) {
                    BlockPos pos = ORIGIN.offset(shape.dx(i), shape.dy(i), shape.dz(i));
                    assertEquals(Integer.valueOf(shape.type(i)), plot.writes.get(pos));
                }
            }
        }
    }

    @Test
    public void mixedSlopeKeepsBothSoilsAndExtendsEveryFootToSupport() {
        var plot = new Plot();
        var uphill = ORIGIN.east();
        var downhill = ORIGIN.west();
        plot.surface.put(uphill, 1);
        plot.surface.put(downhill, -1);
        assertTrue(RedwoodPlacement.place(plot, ORIGIN, LARGE));
        assertFalse(plot.writes.containsKey(uphill));
        assertEquals(Integer.valueOf(8), plot.writes.get(ORIGIN));
        assertEquals(Integer.valueOf(8), plot.writes.get(downhill.below()));
        assertEquals(Integer.valueOf(8), plot.writes.get(downhill));
        for (int i = 0; i < LARGE.size(); i++) {
            BlockPos pos = ORIGIN.offset(LARGE.dx(i), LARGE.dy(i) + 1, LARGE.dz(i));
            assertEquals(Integer.valueOf(LARGE.type(i)), plot.writes.get(pos));
        }
    }

    @Test
    public void allDeclinesPrecedeAnyWriteOrEdgeUpdate() {
        var soil = new Plot();
        soil.badSoil = ORIGIN;
        decline(soil);
        var cliff = new Plot();
        cliff.surface.put(ORIGIN.east(), -2);
        decline(cliff);
        var bank = new Plot();
        bank.surface.put(ORIGIN.west(), 2);
        decline(bank);
        var wetFoot = new Plot();
        wetFoot.surface.put(ORIGIN.west(), -1);
        wetFoot.blocked = ORIGIN.west().below();
        decline(wetFoot);
        var trunk = new Plot();
        trunk.blocked = ORIGIN;
        decline(trunk);
        var crown = new Plot();
        int last = LARGE.size() - 1;
        crown.blocked = ORIGIN.offset(LARGE.dx(last), LARGE.dy(last), LARGE.dz(last));
        decline(crown);
        var edge = new Plot();
        edge.maxX = ORIGIN.getX();
        decline(edge);
        var ceiling = new Plot();
        ceiling.maxY = ORIGIN.getY() + LARGE.height();
        decline(ceiling);
        var raised = new Plot();
        raised.maxY = ceiling.maxY + 1;
        raised.surface.put(ORIGIN.east(), 1);
        decline(raised);
        var base = new Plot();
        base.minY = ORIGIN.getY();
        decline(base);
        var nativeLimit = new Plot();
        assertFalse(RedwoodPlacement.place(nativeLimit, ORIGIN.atY(255 - LARGE.height()), LARGE));
        assertEquals(0, nativeLimit.reads);
    }

    private static void decline(Plot plot) {
        assertFalse(RedwoodPlacement.place(plot, ORIGIN, LARGE));
        assertTrue(plot.writes.isEmpty());
        assertEquals(0, plot.finishes);
    }

    @Test
    public void commitFailureCannotTellDispatchToTryNative() {
        var plot = new Plot();
        plot.rejectAt = 4;
        assertThrows(IllegalStateException.class, () -> RedwoodPlacement.place(plot, ORIGIN, LARGE));
        assertEquals(4, plot.writes.size());
        assertEquals(0, plot.finishes);
    }

    private static final class Plot implements RedwoodPlacement.Site {
        final Map<BlockPos, Integer> surface = new HashMap<>();
        final Map<BlockPos, Integer> writes = new HashMap<>();
        final Set<BlockPos> validated = new HashSet<>();
        BlockPos blocked, badSoil;
        int minY = -64, maxY = 1024, maxX = 15;
        int reads, finishes, rejectAt = -1;
        boolean foliage;

        public boolean contains(BlockPos pos) {
            return pos.getY() >= minY && pos.getY() < maxY && pos.getX() >= -32 && pos.getX() <= maxX
                    && pos.getZ() >= -16 && pos.getZ() <= 31;
        }

        private int firstAir(BlockPos pos) {
            assertTrue(contains(pos));
            assertTrue(writes.isEmpty());
            reads++;
            return ORIGIN.getY() + surface.getOrDefault(pos.atY(ORIGIN.getY()), 0);
        }

        public boolean supports(BlockPos foot) {
            return firstAir(foot) == foot.getY() && !foot.equals(badSoil);
        }

        public boolean clear(BlockPos pos) {
            if (pos.getY() < firstAir(pos) || pos.equals(blocked)) return false;
            validated.add(pos.immutable());
            return true;
        }

        public boolean write(BlockPos pos, int type) {
            assertTrue(validated.contains(pos));
            if (writes.size() == rejectAt) return false;
            if (type <= 6) foliage = true;
            else assertFalse(foliage);
            assertNull(writes.put(pos.immutable(), type));
            return true;
        }

        public void finish(DiscreteVoxelShape occupied, BlockPos min) {
            finishes++;
            Set<BlockPos> mask = new HashSet<>();
            occupied.forAllBoxes((x, y, z, x1, y1, z1) -> mask.add(min.offset(x, y, z)), false);
            assertEquals(writes.keySet(), mask);
            occupied.forAllFaces((dir, x, y, z) -> assertTrue(contains(min.offset(x, y, z).relative(dir))));
        }
    }
}
