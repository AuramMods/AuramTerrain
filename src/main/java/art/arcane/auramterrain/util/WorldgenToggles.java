package art.arcane.auramterrain.util;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Worldgen optimizations read on hot worker paths. Each value mirrors the common config and can be
 * forced with {@code -Dauram.worldgen.<key>=true|false} for A/B measurements.
 */
public final class WorldgenToggles {
    public static volatile boolean reuseTerrainNoise = initial("reuseTerrainNoise");
    public static volatile boolean reuseChunkNoise = initial("reuseChunkNoise");
    public static volatile boolean parallelWorldgen = initial("parallelWorldgen");
    public static volatile boolean surfaceBiomeCache = initial("surfaceBiomeCache");
    public static volatile boolean protoChunkBounds = initial("protoChunkBounds");
    public static volatile boolean directLayerScan = initial("directLayerScan");
    public static volatile boolean reuseRouterWrappers = initial("reuseRouterWrappers");

    private WorldgenToggles() {}

    public static final class Config {
        private final ForgeConfigSpec.BooleanValue reuseTerrainNoise;
        private final ForgeConfigSpec.BooleanValue reuseChunkNoise;
        private final ForgeConfigSpec.BooleanValue parallelWorldgen;
        private final ForgeConfigSpec.BooleanValue surfaceBiomeCache;
        private final ForgeConfigSpec.BooleanValue protoChunkBounds;
        private final ForgeConfigSpec.BooleanValue directLayerScan;
        private final ForgeConfigSpec.BooleanValue reuseRouterWrappers;

        public Config(ForgeConfigSpec.Builder builder) {
            builder.push("Worldgen");
            reuseTerrainNoise = builder
                    .comment("Reuse each worker's mapped terrain samplers for structure height probes instead of rebuilding the noise router per probe.")
                    .define("reuseTerrainNoise", true);
            reuseChunkNoise = builder
                    .comment("Reuse mapped noise samplers across chunks for biomes, terrain fill, surface and carvers.")
                    .define("reuseChunkNoise", true);
            parallelWorldgen = builder
                    .comment("Run structure starts, structure references, surface and carvers on the worker pool instead of the single worldgen queue. Features stay serialized.")
                    .define("parallelWorldgen", true);
            surfaceBiomeCache = builder
                    .comment("Skip surface-rule biome dithering only where every possible sampled biome agrees.")
                    .define("surfaceBiomeCache", true);
            protoChunkBounds = builder
                    .comment("Cache the immutable build bounds of server ProtoChunks.")
                    .define("protoChunkBounds", true);
            directLayerScan = builder
                    .comment("Resolve the chunk once per CountOnEveryLayer vertical scan.")
                    .define("directLayerScan", true);
            reuseRouterWrappers = builder
                    .comment("Reuse mapped wrappers by wired router node identity within each NoiseChunk.")
                    .define("reuseRouterWrappers", true);
            builder.pop();
        }

        public void apply() {
            WorldgenToggles.reuseTerrainNoise = resolve("reuseTerrainNoise", this.reuseTerrainNoise);
            WorldgenToggles.reuseChunkNoise = resolve("reuseChunkNoise", this.reuseChunkNoise);
            WorldgenToggles.parallelWorldgen = resolve("parallelWorldgen", this.parallelWorldgen);
            WorldgenToggles.surfaceBiomeCache = resolve("surfaceBiomeCache", this.surfaceBiomeCache);
            WorldgenToggles.protoChunkBounds = resolve("protoChunkBounds", this.protoChunkBounds);
            WorldgenToggles.directLayerScan = resolve("directLayerScan", this.directLayerScan);
            WorldgenToggles.reuseRouterWrappers = resolve("reuseRouterWrappers", this.reuseRouterWrappers);
        }
    }

    private static boolean initial(String key) {
        String forced = System.getProperty("auram.worldgen." + key);
        return forced == null || Boolean.parseBoolean(forced);
    }

    private static boolean resolve(String key, ForgeConfigSpec.BooleanValue value) {
        String forced = System.getProperty("auram.worldgen." + key);
        return forced != null ? Boolean.parseBoolean(forced) : value.get();
    }
}
