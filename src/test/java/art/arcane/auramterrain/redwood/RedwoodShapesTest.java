package art.arcane.auramterrain.redwood;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static art.arcane.auramterrain.redwood.RedwoodShapes.select;
import static org.junit.Assert.*;

public class RedwoodShapesTest {
    private record Pos(int x, int y, int z) {
        List<Pos> neighbors() {
            return List.of(new Pos(x + 1, y, z), new Pos(x - 1, y, z), new Pos(x, y + 1, z),
                    new Pos(x, y - 1, z), new Pos(x, y, z + 1), new Pos(x, y, z - 1));
        }
    }

    @Test
    public void everySizeHasEightDistinctFormsWithAllTurnsAndReflections() {
        for (int width = 1; width <= 3; width++) {
            Set<RedwoodShapes.Shape> selected = new HashSet<>();
            for (int x = -16; x < 16; x++) {
                for (int z = -16; z < 16; z++) {
                    selected.add(select(104729L, x, z, width));
                }
            }
            assertEquals(64, selected.size());
            Set<Map<Pos, Integer>> forms = new HashSet<>();
            for (var shape : selected) forms.add(check(shape, width));
            assertEquals(64, forms.size());
            for (var form : forms) {
                Map<Pos, Integer> turned = new HashMap<>(), mirrored = new HashMap<>();
                form.forEach((p, type) -> {
                    int axis = switch (type) { case 7 -> 9; case 9 -> 7; default -> type; };
                    turned.put(new Pos(-p.z, p.y, p.x), axis);
                    mirrored.put(new Pos(-p.x, p.y, p.z), type);
                });
                assertTrue(forms.contains(turned));
                assertTrue(forms.contains(mirrored));
            }
        }
    }

    private static Map<Pos, Integer> check(RedwoodShapes.Shape shape, int width) {
        Map<Pos, Integer> cells = new HashMap<>();
        Set<Pos> timber = new HashSet<>();
        int height = 0;
        for (int i = 0; i < shape.size(); i++) {
            Pos p = new Pos(shape.dx(i), shape.dy(i), shape.dz(i));
            int type = shape.type(i);
            assertNull(cells.put(p, type));
            assertTrue(Math.abs(p.x) <= 6 && Math.abs(p.z) <= 6 && p.y >= 0);
            assertTrue(type >= 1 && type <= 9);
            height = Math.max(height, p.y + 1);
            if (type >= 7) {
                assertEquals("wood must precede leaves", i, timber.size());
                timber.add(p);
            } else {
                assertTrue(p.y >= 5);
            }
        }
        assertEquals(height, shape.height());
        assertTrue(height >= switch (width) { case 1 -> 20; case 2 -> 29; default -> 48; });
        assertTrue(height <= switch (width) { case 1 -> 28; case 2 -> 37; default -> 59; });
        assertTrue(timber.size() < cells.size());

        ArrayDeque<Pos> queue = new ArrayDeque<>();
        Pos base = new Pos(0, 0, 0);
        assertTrue(timber.remove(base));
        queue.add(base);
        while (!queue.isEmpty()) {
            for (Pos p : queue.remove().neighbors()) if (timber.remove(p)) queue.add(p);
        }
        assertTrue("detached timber", timber.isEmpty());

        // A strictly decreasing chain from each leaf must end at wood within six face steps.
        cells.forEach((pos, type) -> {
            if (type >= 7) return;
            int nearest = 7;
            for (Pos neighbor : pos.neighbors()) {
                Integer next = cells.get(neighbor);
                if (next != null) nearest = Math.min(nearest, next >= 7 ? 0 : next);
            }
            assertEquals(nearest + 1, type.intValue());
        });
        return cells;
    }

    @Test
    public void signedWorldCoordinatesSelectTheSameOrientedVoxelsRegardlessOfCallOrder() {
        var first = select(104729L, -16376, 10920, 1);
        assertEquals(0x610ae852, fingerprint(first));
        assertEquals(0x60ba2a7c, fingerprint(select(-123456789L, 17, -1, 2)));
        assertEquals(0x78daeec0, fingerprint(select(8675309L, -1, -17, 3)));
        assertEquals(0x7bbfa53e, fingerprint(select(0, 0, 0, 2)));
        assertEquals(0x99d89618, fingerprint(select(Long.MIN_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, 2)));
        assertSame(first, select(104729L, -16376, 10920, 1));
        assertThrows(IllegalArgumentException.class, () -> select(0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> select(0, 0, 0, 4));
    }

    private static int fingerprint(RedwoodShapes.Shape shape) {
        int hash = 1;
        for (int i = 0; i < shape.size(); ++i) {
            hash = 31 * hash + shape.dx(i);
            hash = 31 * hash + shape.dy(i);
            hash = 31 * hash + shape.dz(i);
            hash = 31 * hash + shape.type(i);
        }
        return hash;
    }
}
