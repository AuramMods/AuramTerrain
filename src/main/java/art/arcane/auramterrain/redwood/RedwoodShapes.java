package art.arcane.auramterrain.redwood;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.zip.GZIPInputStream;

/** The BOP child determines the size. Only the tree's form and orientation come from its position. */
final class RedwoodShapes {
    private static final int VARIANTS = 8;
    private static final int ORIENTATIONS = 8;
    private static final Shape[] SHAPES = load();

    private RedwoodShapes() {}

    static Shape select(long seed, int x, int z, int trunkWidth) {
        if (trunkWidth < 1 || trunkWidth > 3) throw new IllegalArgumentException("Redwood width " + trunkWidth);
        // SplitMix64 finalizer. The low three bits choose the orientation, the next three the variant.
        long h = seed ^ 0x69726973L ^ (x * 0x9e3779b97f4a7c15L) ^ (z * 0xd1b54a32d192ed03L);
        h = (h ^ (h >>> 30)) * 0xbf58476d1ce4e5b9L;
        h = (h ^ (h >>> 27)) * 0x94d049bb133111ebL;
        h ^= h >>> 31;
        int groupSize = VARIANTS * ORIENTATIONS;
        return SHAPES[(trunkWidth - 1) * groupSize + ((int) h & (groupSize - 1))];
    }

    private static Shape[] load() {
        var resource = RedwoodShapes.class.getResourceAsStream("redwoods.irw.gz");
        if (resource == null) throw new IllegalStateException("Missing redwoods.irw.gz");
        Shape[] shapes = new Shape[3 * VARIANTS * ORIENTATIONS];
        try (resource; var in = new DataInputStream(new GZIPInputStream(resource))) {
            if (in.readInt() != 0x49525731) throw new IOException("Expected IRW1");
            for (int start = 0; start < shapes.length; start += ORIENTATIONS) {
                byte[] source = new byte[in.readUnsignedShort() * 3];
                in.readFully(source);
                for (int orientation = 0; orientation < ORIENTATIONS; orientation++) {
                    shapes[start + orientation] = new Shape(source, orientation);
                }
            }
            if (in.read() != -1) throw new IOException("Unexpected trailing redwood data");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read redwoods.irw.gz", e);
        }
        return shapes;
    }

    /** Offsets from the first air block above soil. Timber precedes foliage in every orientation. */
    static final class Shape {
        private final byte[] cells;
        private final int height;

        private Shape(byte[] source, int orientation) {
            cells = new byte[source.length / 3 * 4];
            int top = 0;
            int turns = orientation & 3;
            for (int i = 0, j = 0; i < source.length; i += 3) {
                int x = ((source[i] & 255) >>> 4) - 8;
                int z = (source[i] & 15) - 8;
                int y = source[i + 1] & 255;
                int type = source[i + 2] & 255;
                if ((orientation & 4) != 0) x = -x;
                for (int turn = 0; turn < turns; turn++) {
                    int oldX = x;
                    x = -z;
                    z = oldX;
                }
                // An odd number of quarter turns swaps X (7) and Z (9), leaving Y (8) unchanged.
                if (type >= 7 && (turns & 1) != 0) type = 16 - type;
                cells[j++] = (byte) x;
                cells[j++] = (byte) y;
                cells[j++] = (byte) z;
                cells[j++] = (byte) type;
                top = Math.max(top, y + 1);
            }
            height = top;
        }

        int size() { return cells.length / 4; }
        int dx(int i) { return cells[4 * i]; }
        int dy(int i) { return cells[4 * i + 1]; }
        int dz(int i) { return cells[4 * i + 2]; }
        /** 1–6 are leaf distances. 7, 8 and 9 are timber along X, Y and Z. */
        int type(int i) { return cells[4 * i + 3]; }
        int height() { return height; }
    }
}
