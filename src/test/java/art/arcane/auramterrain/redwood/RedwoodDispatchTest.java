package art.arcane.auramterrain.redwood;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class RedwoodDispatchTest {
    private static final BlockPos ORIGIN = new BlockPos(-16375, 72, 10922);

    @Test
    public void onlyTheThreeBopChildrenHaveWidths() {
        assertEquals(1, RedwoodDispatch.width(ResourceLocation.tryParse("biomesoplenty:redwood_tree")));
        assertEquals(2, RedwoodDispatch.width(ResourceLocation.tryParse("biomesoplenty:redwood_tree_medium")));
        assertEquals(3, RedwoodDispatch.width(ResourceLocation.tryParse("biomesoplenty:redwood_tree_large")));
        assertEquals(0, RedwoodDispatch.width(ResourceLocation.tryParse("biomesoplenty:trees_redwood_forest")));
        assertEquals(0, RedwoodDispatch.width(ResourceLocation.tryParse("natures_spirit:redwood_tree")));
        assertEquals(0, RedwoodDispatch.width(null));
    }

    @Test
    public void onlyOneDirectChildCanClaimEachSelectionEvenAcrossNestedFailures() {
        var random = RandomSource.create(104729);
        var outer = new RedwoodDispatch.Selection(null, random, ORIGIN);
        var inner = new RedwoodDispatch.Selection(null, random, ORIGIN.east());
        RedwoodDispatch.select(outer, pos -> {
            assertSame(ORIGIN, pos);
            assertThrows(IllegalStateException.class, () -> RedwoodDispatch.select(inner, nested -> {
                assertSame(inner, RedwoodDispatch.takeSelection());
                assertNull(RedwoodDispatch.takeSelection());
                throw new IllegalStateException();
            }));
            assertSame(outer, RedwoodDispatch.takeSelection());
            assertNull(RedwoodDispatch.takeSelection());
        });
        assertNull(RedwoodDispatch.takeSelection());
        assertThrows(IllegalStateException.class, () -> RedwoodDispatch.select(outer, pos -> {
            throw new IllegalStateException();
        }));
        assertNull(RedwoodDispatch.takeSelection());
    }

    @Test
    public void declinedTreeDelegatesOnceWithTheNativeRandomAtTheSamePosition() {
        for (long seed : new long[]{104729, -123456789, 8675309}) {
            RandomSource nativeRandom = RandomSource.create(seed);
            RandomSource actual = RandomSource.create(seed);
            var calls = new AtomicInteger();
            var success = new MutableBoolean();
            RedwoodDispatch.select(new RedwoodDispatch.Selection(null, actual, ORIGIN), pos -> {
                var selection = RedwoodDispatch.takeSelection();
                assertSame(actual, selection.random());
                assertEquals(nativeRandom.nextFloat(), actual.nextFloat(), 0);
                RedwoodDispatch.child(selection.origin(), success, at -> {
                    assertSame(pos, at);
                    assertNull(RedwoodDispatch.takeSelection());
                    calls.incrementAndGet();
                    assertEquals(nativeRandom.nextInt(), actual.nextInt());
                }, at -> false).accept(pos);
            });
            assertEquals(1, calls.get());
            assertFalse(success.isTrue());
            assertEquals(nativeRandom.nextLong(), actual.nextLong());
        }
    }

    @Test
    public void survivingChildCanSucceedWithoutNativeWritesAndThrowsNeverRetry() {
        var success = new MutableBoolean();
        var paints = new AtomicInteger();
        Consumer<BlockPos> noRetry = pos -> fail("native placement after custom write");
        var attempt = RedwoodDispatch.child(ORIGIN, success, noRetry, pos -> {
            paints.incrementAndGet();
            return true;
        });
        Stream.<BlockPos>empty().forEach(attempt);
        assertFalse(success.isTrue());
        assertEquals(0, paints.get());
        attempt.accept(ORIGIN);
        assertTrue(success.isTrue());
        assertEquals(1, paints.get());
        assertThrows(IllegalStateException.class, () -> RedwoodDispatch.child(ORIGIN, success, noRetry,
                pos -> { throw new IllegalStateException(); }).accept(ORIGIN));
    }

    @Test
    public void movedPositionStaysNativeAndDoesNotClearEarlierSuccess() {
        var success = new MutableBoolean(true);
        var moved = ORIGIN.west();
        var calls = new AtomicInteger();
        RedwoodDispatch.child(ORIGIN, success, pos -> {
            assertSame(moved, pos);
            calls.incrementAndGet();
        }, pos -> { throw new AssertionError("wrong origin"); }).accept(moved);
        assertTrue(success.isTrue());
        assertEquals(1, calls.get());
    }
}
