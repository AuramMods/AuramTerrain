package art.arcane.auramterrain.compat.chunky;

import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;

public interface ChunkyPause {
    boolean auram$isPausedForChunky();

    static void acquire(Semaphore permits, ChunkyPause server, BooleanSupplier stopped) throws InterruptedException {
        // A request already in flight can return a permit after the server pauses.
        permits.acquire();
        try {
            while (true) {
                boolean paused = server.auram$isPausedForChunky();
                if (stopped.getAsBoolean() || Thread.interrupted()) {
                    // Chunky's acquire handler preserves cancellation and saves completed progress.
                    throw new InterruptedException();
                }
                if (!paused) return;
                Thread.sleep(50);
            }
        } catch (InterruptedException interrupted) {
            // No request was dispatched, so there will be no completion callback to release it.
            permits.release();
            throw interrupted;
        }
    }
}
