package art.arcane.auramterrain;

import art.arcane.auramterrain.util.ChunkNoisePool;
import art.arcane.auramterrain.util.TerrainNoisePool;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(AuramTerrain.MOD_ID)
public final class AuramTerrain {
    public static final String MOD_ID = "auramterrain";

    public AuramTerrain() {
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> invalidatePools());
    }

    static void invalidatePools() {
        TerrainNoisePool.invalidate();
        ChunkNoisePool.invalidate();
    }
}
