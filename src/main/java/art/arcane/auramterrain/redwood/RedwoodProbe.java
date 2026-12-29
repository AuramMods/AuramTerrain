package art.arcane.auramterrain.redwood;

import java.util.concurrent.atomic.LongAdder;

/** Optional JVM totals for disposable worldgen runs. */
final class RedwoodProbe {
    final LongAdder parents = new LongAdder();
    final LongAdder selected = new LongAdder();
    final LongAdder attempted = new LongAdder();
    final LongAdder placed = new LongAdder();
    final LongAdder delegated = new LongAdder();

    RedwoodProbe() {
        Runtime.getRuntime().addShutdownHook(new Thread(() ->
                System.out.printf("Auram redwoods parents=%d selected=%d attempted=%d placed=%d delegated=%d%n",
                        parents.sum(), selected.sum(), attempted.sum(), placed.sum(), delegated.sum()), "auram-redwood-probe"));
    }
}
