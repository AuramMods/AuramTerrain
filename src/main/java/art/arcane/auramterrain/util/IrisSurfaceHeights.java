package art.arcane.auramterrain.util;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ColumnPos;

import java.util.function.IntBinaryOperator;

/** Solid ground Y for one Iris noise sampler, including aquifer probes outside its chunk. */
public final class IrisSurfaceHeights {
    public interface Access {
        void auram$bindIrisSurface(IntBinaryOperator groundY);
    }

    private static final int MAX_COLUMNS = 256;
    private final IntBinaryOperator groundY;
    private final Long2IntLinkedOpenHashMap heights = new Long2IntLinkedOpenHashMap();

    public IrisSurfaceHeights(IntBinaryOperator groundY) {
        this.groundY = groundY;
    }

    public synchronized int preliminarySurfaceLevel(int blockX, int blockZ) {
        int x = QuartPos.toBlock(QuartPos.fromBlock(blockX));
        int z = QuartPos.toBlock(QuartPos.fromBlock(blockZ));
        long column = ColumnPos.asLong(x, z);
        int cached = heights.getAndMoveToFirst(column);
        if (cached != 0 || heights.containsKey(column)) return cached;

        int height = groundY.applyAsInt(x, z);
        if (heights.size() == MAX_COLUMNS) heights.removeLastInt();
        heights.putAndMoveToFirst(column, height);
        return height;
    }
}
