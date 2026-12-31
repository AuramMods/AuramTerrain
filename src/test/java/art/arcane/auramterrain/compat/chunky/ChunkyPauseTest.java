package art.arcane.auramterrain.compat.chunky;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.*;

public class ChunkyPauseTest {
    private final Semaphore permits = new Semaphore(1);
    private final CountDownLatch pausedChecks = new CountDownLatch(2);
    private volatile boolean paused = true;
    private volatile boolean stopped;
    private volatile boolean running = true;
    private boolean cancelled;
    private boolean cancelledAtExit;
    private boolean interrupted;
    private int dispatched;
    private Thread worker;

    private void start() {
        worker = new Thread(() -> {
            try {
                ChunkyPause.acquire(permits, () -> {
                    boolean current = paused;
                    if (current) pausedChecks.countDown();
                    return current;
                }, () -> stopped || !running);
                dispatched++;
            } catch (InterruptedException e) {
                // Mirror GenerationTask.run's handler, including reading the plain cancellation flag.
                Thread.currentThread().interrupt();
                cancelledAtExit = cancelled;
                interrupted = true;
            }
        });
        worker.setDaemon(true);
        worker.start();
    }

    @After
    public void cleanUp() throws InterruptedException {
        if (worker != null) {
            worker.interrupt();
            worker.join(2000);
        }
    }

    private void awaitPermitWait() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!permits.hasQueuedThreads() && System.nanoTime() < deadline) Thread.sleep(1);
        assertTrue("producer never waited for a permit", permits.hasQueuedThreads());
    }

    private void awaitPause() throws InterruptedException {
        assertTrue("producer never parked", pausedChecks.await(2, TimeUnit.SECONDS));
        assertEquals(0, permits.availablePermits());
        assertEquals(0, dispatched);
    }

    private void expectExit(boolean aborted, int remainingPermits) throws InterruptedException {
        worker.join(2000);
        assertFalse("producer still waiting", worker.isAlive());
        assertEquals(aborted, interrupted);
        assertEquals(aborted ? 0 : 1, dispatched);
        assertEquals(remainingPermits, permits.availablePermits());
    }

    @Test
    public void resumesOnceWithSamePermitAndDoesNotPauseAnotherServer() throws InterruptedException {
        start();
        awaitPause();
        Semaphore other = new Semaphore(1);
        ChunkyPause.acquire(other, () -> false, () -> false);
        assertEquals(0, other.availablePermits());
        paused = false;
        expectExit(false, 0);
    }

    @Test
    public void sameProducerSurvivesRepeatedPauses() throws InterruptedException {
        CountDownLatch[] parked = {new CountDownLatch(1), new CountDownLatch(1), new CountDownLatch(1)};
        worker = new Thread(() -> {
            try {
                for (CountDownLatch check : parked) {
                    paused = true;
                    ChunkyPause.acquire(permits, () -> {
                        boolean current = paused;
                        if (current) check.countDown();
                        return current;
                    }, () -> false);
                    dispatched++;
                    permits.release();
                }
            } catch (InterruptedException e) {
                interrupted = true;
            }
        });
        worker.setDaemon(true);
        worker.start();
        for (int cycle = 0; cycle < parked.length; cycle++) {
            assertTrue(parked[cycle].await(2, TimeUnit.SECONDS));
            assertEquals(cycle, dispatched);
            paused = false;
        }
        worker.join(2000);
        assertFalse(worker.isAlive());
        assertFalse(interrupted);
        assertEquals(3, dispatched);
        assertEquals(1, permits.availablePermits());
    }

    @Test
    public void inFlightCompletionDuringPauseCannotAdmitWork() throws InterruptedException {
        permits.acquire();
        paused = false;
        start();
        awaitPermitWait();
        paused = true;
        permits.release();
        awaitPause();
        paused = false;
        expectExit(false, 0);
    }

    @Test
    public void stopWhilePausedLeavesProgressResumable() throws InterruptedException {
        start();
        awaitPause();
        stopped = true;
        expectExit(true, 1);
        assertFalse(cancelledAtExit);
    }

    @Test
    public void replacementPublishesCancellationBeforeExit() throws InterruptedException {
        start();
        awaitPause();
        cancelled = true;
        stopped = true;
        expectExit(true, 1);
        assertTrue(cancelledAtExit);
    }

    @Test
    public void shutdownWhilePausedReturnsPermit() throws InterruptedException {
        start();
        awaitPause();
        running = false;
        expectExit(true, 1);
    }

    @Test
    public void interruptWhilePausedReturnsPermit() throws InterruptedException {
        start();
        awaitPause();
        worker.interrupt();
        expectExit(true, 1);
    }

    @Test
    public void interruptBeforeAcquiringDoesNotCreatePermit() throws InterruptedException {
        permits.acquire();
        start();
        awaitPermitWait();
        worker.interrupt();
        expectExit(true, 0);
    }

    @Test
    public void stopDuringPermitWaitPreventsDispatchEvenWhenTicking() throws InterruptedException {
        permits.acquire();
        paused = false;
        start();
        awaitPermitWait();
        stopped = true;
        permits.release();
        expectExit(true, 1);
    }
}
