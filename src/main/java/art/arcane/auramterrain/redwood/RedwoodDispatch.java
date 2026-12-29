package art.arcane.auramterrain.redwood;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.apache.commons.lang3.mutable.MutableBoolean;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Only the direct, surviving child of BOP's checked forest selector can become an Iris tree. */
public final class RedwoodDispatch {
    private static final boolean NATIVE = Boolean.getBoolean("auram.iris.nativeRedwoods");
    private static final RedwoodProbe PROBE = Boolean.getBoolean("auram.iris.redwoodProbe") ? new RedwoodProbe() : null;
    private static final ResourceLocation IRIS = ResourceLocation.tryParse("irisworldgen:iris");
    private static final ResourceLocation FOREST = ResourceLocation.tryParse("biomesoplenty:redwood_forest");
    private static final ResourceLocation SELECTOR = ResourceLocation.tryParse("biomesoplenty:trees_redwood_forest");
    // BOP uses the small tree ID for the feature type shared by all three sizes.
    private static final ResourceLocation TREE = ResourceLocation.tryParse("biomesoplenty:redwood_tree");
    private static final ResourceLocation MEDIUM = ResourceLocation.tryParse("biomesoplenty:redwood_tree_medium");
    private static final ResourceLocation LARGE = ResourceLocation.tryParse("biomesoplenty:redwood_tree_large");
    private static final ThreadLocal<Selection> ACTIVE = new ThreadLocal<>();

    private RedwoodDispatch() {}

    public static Consumer<BlockPos> wrap(PlacedFeature placed, PlacementContext context, RandomSource random,
                                          MutableBoolean success, Consumer<BlockPos> original) {
        if (NATIVE) return original;
        var top = context.topFeature().orElse(null);
        if (top != null) {
            if (top != placed || placed.feature().value().feature() != Feature.RANDOM_SELECTOR
                    || !placed.feature().is(SELECTOR)) return original;
            if (!(context.getLevel() instanceof WorldGenRegion region)
                    || region.getLevel().dimension() != Level.OVERWORLD) return original;
            var generator = context.generator().getTypeNameForDataFixer().orElse(null);
            if (generator == null || !IRIS.equals(generator.location())
                    || region.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(SELECTOR) != placed) {
                return original;
            }

            if (PROBE != null) PROBE.parents.increment();
            return pos -> select(new Selection(context, random, pos), original);
        }

        Selection parent = takeSelection();
        if (parent == null || parent.context.getLevel() != context.getLevel()
                || parent.context.generator() != context.generator() || parent.random != random) return original;

        var region = (WorldGenRegion) context.getLevel();
        var registries = region.registryAccess();
        var id = registries.registryOrThrow(Registries.PLACED_FEATURE).getKey(placed);
        int width = width(id);
        if (width == 0 || !placed.feature().is(id)
                || registries.registryOrThrow(Registries.FEATURE).get(TREE) != placed.feature().value().feature()) {
            return original;
        }

        if (PROBE != null) PROBE.selected.increment();
        return child(parent.origin, success, original, pos -> {
            if (!region.getBiome(pos).is(FOREST) || !region.ensureCanWrite(pos)) return false;
            if (PROBE != null) PROBE.attempted.increment();
            return RedwoodPlacement.tryPlace(region, pos, width);
        });
    }

    static int width(ResourceLocation id) {
        return TREE.equals(id) ? 1 : MEDIUM.equals(id) ? 2 : LARGE.equals(id) ? 3 : 0;
    }

    record Selection(PlacementContext context, RandomSource random, BlockPos origin) {}

    static void select(Selection selection, Consumer<BlockPos> selector) {
        Selection previous = ACTIVE.get();
        ACTIVE.set(selection);
        try {
            // Vanilla owns both probability draws and the chosen child's place() call.
            selector.accept(selection.origin);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    static Selection takeSelection() {
        Selection selection = ACTIVE.get();
        // Consume before any child modifiers or native fallback can recurse.
        if (selection != null) ACTIVE.remove();
        return selection;
    }

    static Consumer<BlockPos> child(BlockPos origin, MutableBoolean success, Consumer<BlockPos> original,
                                     Predicate<BlockPos> paint) {
        return pos -> {
            if (origin.equals(pos) && paint.test(pos)) {
                success.setTrue();
                if (PROBE != null) PROBE.placed.increment();
            } else {
                if (PROBE != null) PROBE.delegated.increment();
                original.accept(pos);
            }
        };
    }
}
