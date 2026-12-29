package art.arcane.auramterrain.util;

import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Stable weighted draw order for the Iris Overworld. TerraBlender still owns every region index. */
public final class IrisRegionOrder {
    private static final ThreadLocal<Boolean> INITIALIZING = new ThreadLocal<>();

    // Preserve the pilot's weighted intervals, including the order within each namespace.
    // Additional regions follow these entries in full namespace:path order.
    private static final List<String> PILOT = List.of(
            "minecraft:overworld",
            "natures_spirit:terra_ferax", "natures_spirit:terra_solaris", "natures_spirit:terra_flava",
            "natures_spirit:terra_mater", "natures_spirit:terra_laeta",
            "nyctophobia:biome_provider",
            "biomesoplenty:overworld_primary", "biomesoplenty:overworld_secondary", "biomesoplenty:overworld_rare",
            "integrateddynamics:overworld",
            "biomeswevegone:region_0", "biomeswevegone:region_1", "biomeswevegone:region_2",
            "hexerei:overworld", "ars_nouveau:overworld", "nuclearcraft:wasteland",
            "regions_unexplored:primary", "regions_unexplored:secondary", "quark:biome_provider");

    private IrisRegionOrder() {}

    public static void duringInitialization(boolean iris, Runnable initialize) {
        Boolean previous = INITIALIZING.get();
        INITIALIZING.set(iris);
        try {
            initialize.run();
        } finally {
            if (previous == null) INITIALIZING.remove();
            else INITIALIZING.set(previous);
        }
    }

    public static boolean isInitializingIris() {
        return Boolean.TRUE.equals(INITIALIZING.get());
    }

    public static <T> List<T> ordered(List<T> entries, Function<T, ResourceLocation> name) {
        if (!isInitializingIris()) return entries;
        Comparator<String> order = Comparator.comparingInt(IrisRegionOrder::rank).thenComparing(Comparator.naturalOrder());
        return entries.stream().sorted(Comparator.comparing(entry -> name.apply(entry).toString(), order)).toList();
    }

    private static int rank(String id) {
        int rank = PILOT.indexOf(id);
        return rank < 0 ? PILOT.size() : rank;
    }
}
