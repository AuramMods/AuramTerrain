package art.arcane.auramterrain;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.material.MaterialRuleList;

/** Standalone mapped regression. Supply the Tectonic 3.0.17 jar and a working OreVeinifierAccess invoker. */
public final class IrisVeinsSmoke {
    private record Target(ChunkPos pos, int hits4, int hits8) {}

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var lookup = VanillaRegistries.createLookup();
        var ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        var base = lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        var r = base.noiseRouter();
        var beard = (DensityFunctions.BeardifierOrMarker) DensityFunction.DIRECT_CODEC
                .parse(ops, JsonParser.parseString("{\"type\":\"minecraft:beardifier\"}")).result().orElseThrow();
        try (var pack = new ZipFile(args[0])) {
            var router = new NoiseRouter(r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(),
                    r.lavaNoise(), r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges(),
                    r.initialDensityWithoutJaggedness(), r.finalDensity(),
                    read(pack, ops, "toggle"), read(pack, ops, "ridged"), read(pack, ops, "gap"));
            for (int vertical : new int[]{1, 2}) {
                var noise = NoiseSettings.create(-64, 1088, 1, vertical);
                var settings = new NoiseGeneratorSettings(noise, base.defaultBlock(), base.defaultFluid(), router,
                        base.surfaceRule(), base.spawnTarget(), 63, false, true, true, false);
                var random = RandomState.create(settings, lookup.lookupOrThrow(Registries.NOISE), 104729L);
                var iron = IrisVeins.create(random, new ChunkPos(-1027, -1032), noise);
                var copper = IrisVeins.create(random, new ChunkPos(-1017, -1018), noise);
                var ironPoint = new DensityFunction.SinglePointContext(-16428, -39, -16503);
                var copperPoint = new DensityFunction.SinglePointContext(-16267, 16, -16280);
                if (iron.calculate(ironPoint) != Blocks.RAW_IRON_BLOCK.defaultBlockState()
                        || copper.calculate(copperPoint) != Blocks.RAW_COPPER_BLOCK.defaultBlockState()) {
                    throw new AssertionError("Missing raw ore blocks");
                }
                for (var target : new Target[]{
                        new Target(new ChunkPos(-1028, -1032), 217, 236),
                        new Target(new ChunkPos(-1027, -1032), 705, 824),
                        new Target(new ChunkPos(-1017, -1018), 246, 258),
                        new Target(new ChunkPos(-1024, -1024), 0, 0),
                        new Target(new ChunkPos(0, 0), 0, 0)}) {
                    var pos = target.pos();
                    int hits = compare(pos, settings, random, beard);
                    int expected = vertical == 1 ? target.hits4() : target.hits8();
                    if (hits != expected) throw new AssertionError(pos + " expected " + expected + " hits, got " + hits);
                    System.out.println("Matched " + pos + " cell height " + noise.getCellHeight() + ", hits " + hits);
                }
            }
        }
    }

    private static DensityFunction read(ZipFile pack, RegistryOps<JsonElement> ops, String name)
            throws Exception {
        String path = "resourcepacks/tectonic/data/minecraft/worldgen/density_function/overworld/noise_router/vein_";
        var entry = pack.getEntry(path + name + ".json");
        try (var in = new InputStreamReader(pack.getInputStream(entry), StandardCharsets.UTF_8)) {
            var function = DensityFunction.DIRECT_CODEC.parse(ops, JsonParser.parseReader(in)).result().orElseThrow();
            return new DensityFunctions.HolderHolder(Holder.direct(function));
        }
    }

    private static int compare(ChunkPos pos, NoiseGeneratorSettings settings, RandomState random,
                               DensityFunctions.BeardifierOrMarker beard) throws Exception {
        var noise = settings.noiseSettings();
        int width = noise.getCellWidth(), height = noise.getCellHeight();
        var actual = IrisVeins.create(random, pos, noise);
        var reference = new NoiseChunk(16 / width, random, pos.getMinBlockX(), pos.getMinBlockZ(), noise, beard, settings,
                (x, y, z) -> new Aquifer.FluidStatus(63, settings.defaultFluid()), Blender.empty());
        var field = NoiseChunk.class.getDeclaredField("blockStateRule");
        field.setAccessible(true);
        var expected = ((MaterialRuleList) field.get(reference)).materialRuleList().get(1);
        int hits = 0;
        reference.initializeForFirstCellX();
        try {
            for (int x = 0; x < 16 / width; x++) {
                reference.advanceCellX(x);
                for (int z = 0; z < 16 / width; z++) {
                    for (int y = 50 / height; y >= Math.floorDiv(-60, height); y--) {
                        reference.selectCellYZ(y - Math.floorDiv(noise.minY(), height), z);
                        hits += compareCell(reference, expected, actual, pos.getMinBlockX() + x * width,
                                y * height, pos.getMinBlockZ() + z * width, width, height);
                    }
                }
                reference.swapSlices();
            }
        } finally {
            reference.stopInterpolation();
        }
        return hits;
    }

    private static int compareCell(NoiseChunk chunk, NoiseChunk.BlockStateFiller expected,
                                   NoiseChunk.BlockStateFiller actual, int x, int y, int z, int width, int height) {
        int hits = 0;
        for (int dy = height - 1; dy >= 0; dy--) {
            if (y + dy < -60 || y + dy > 50) continue;
            chunk.updateForY(y + dy, (double) dy / height);
            for (int dx = 0; dx < width; dx++) {
                chunk.updateForX(x + dx, (double) dx / width);
                for (int dz = 0; dz < width; dz++) {
                    chunk.updateForZ(z + dz, (double) dz / width);
                    var point = new DensityFunction.SinglePointContext(x + dx, y + dy, z + dz);
                    var state = expected.calculate(chunk);
                    var found = actual.calculate(point);
                    if (state != found) throw new AssertionError(point + " expected " + state + ", got " + found);
                    if (state != null) hits++;
                }
            }
        }
        return hits;
    }
}
