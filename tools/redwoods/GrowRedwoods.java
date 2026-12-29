package art.arcane.iris.generation.procedural.part;

import art.arcane.iris.generation.procedural.ProceduralInputs;
import art.arcane.volmlib.nativelib.terrain.NativeBlockState;
import art.arcane.volmlib.util.math.RNG;
import com.google.gson.Gson;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Proxy;

/** Offline only. Feed one adapted Iris recipe per line, emit one role grid per variant. */
public final class GrowRedwoods {
    // EdgeJoiner asks whether each painted cell is firm. Only wood is firm in these two-role recipes.
    private static NativeBlockState material(boolean wood) {
        return (NativeBlockState) Proxy.newProxyInstance(GrowRedwoods.class.getClassLoader(),
                new Class<?>[]{NativeBlockState.class}, (self, method, args) -> switch (method.getName()) {
                    case "key", "materialKey" -> "biomesoplenty:redwood_" + (wood ? "wood" : "leaves");
                    case "namespace" -> "biomesoplenty";
                    case "isLeaves", "isFoliage" -> !wood;
                    case "isSolid", "isLog", "isOccluding" -> wood;
                    case "isTreeBlock" -> true;
                    case "hashCode" -> System.identityHashCode(self);
                    case "equals" -> self == args[0];
                    default -> false;
                });
    }

    public static void main(String[] args) throws Exception {
        var wood = material(true);
        var leaves = material(false);
        var gson = new Gson();
        var input = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = input.readLine()) != null;) {
            var tree = gson.fromJson(line, ProceduralObject.class);
            for (int i = 0; i < tree.variants(); i++) {
                var recipe = VariantRecipe.draw(tree, PartOutline.of(tree), ProceduralInputs.NONE,
                        new VariantRolls(tree.seed(), i, tree.variants()), params -> {
                            throw new IllegalArgumentException("Unexpected params in redwood recipe");
                        });
                var canvas = new PartCanvas();
                // Same per-variant RNG as ProceduralVariants and ObjectBaker in AuramIris 5.2.0.
                new PartGrower(canvas, recipe, null).growRoots(new RNG(tree.seed() + 7919L * i).nextLong());
                var paint = new Long2ObjectOpenHashMap<NativeBlockState>();
                for (long key : canvas.cells().keySet()) {
                    paint.put(key, canvas.roleName(canvas.get(key).role()).equals("wood") ? wood : leaves);
                }
                EdgeJoiner.join(canvas, paint);
                for (long key : canvas.cells().keySet()) {
                    var cell = canvas.get(key);
                    String material = canvas.roleName(cell.role()).equals("wood") ? cell.axis().name() : "leaf";
                    System.out.println(PartCanvas.x(key) + " " + PartCanvas.y(key) + " " + PartCanvas.z(key) + " " + material);
                }
                System.out.println();
            }
        }
    }
}
