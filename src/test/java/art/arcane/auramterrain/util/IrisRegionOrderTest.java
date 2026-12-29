package art.arcane.auramterrain.util;

import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class IrisRegionOrderTest {
    private record Entry(ResourceLocation name, int weight) {
        Entry(String name, int weight) {
            this(ResourceLocation.tryParse(name), weight);
        }
    }

    @Test
    public void irisPreservesThePilotDrawWhenProvidersRegisterOutOfOrder() {
        var vanilla = new Entry("minecraft:overworld", 10);
        var bwg0 = new Entry("biomeswevegone:region_0", 8);
        var bwg1 = new Entry("biomeswevegone:region_1", 8);
        var hexerei = new Entry("hexerei:overworld", 2);
        var first = new Entry("a:z", 0);
        var last = new Entry("z:a", 7);
        var input = List.of(vanilla, hexerei, last, bwg1, first, bwg0);
        var expected = List.of(vanilla, bwg0, bwg1, hexerei, first, last);
        IrisRegionOrder.duringInitialization(true, () -> {
            var ordered = IrisRegionOrder.ordered(input, Entry::name);
            assertEquals(expected, ordered);
            assertSame(hexerei, ordered.get(3));
            assertEquals(expected, IrisRegionOrder.ordered(expected, Entry::name));
        });
        assertSame(hexerei, input.get(1));
    }

    @Test
    public void nestedNormalInitializationAndFailuresRestoreTheCaller() {
        var input = List.of(new Entry("hexerei:overworld", 2), new Entry("minecraft:overworld", 10));
        assertFalse(IrisRegionOrder.isInitializingIris());
        assertThrows(IllegalStateException.class, () -> IrisRegionOrder.duringInitialization(true, () -> {
            assertTrue(IrisRegionOrder.isInitializingIris());
            IrisRegionOrder.duringInitialization(false, () -> {
                assertFalse(IrisRegionOrder.isInitializingIris());
                assertSame(input, IrisRegionOrder.ordered(input, Entry::name));
            });
            assertTrue(IrisRegionOrder.isInitializingIris());
            throw new IllegalStateException();
        }));
        assertFalse(IrisRegionOrder.isInitializingIris());
        assertSame(input, IrisRegionOrder.ordered(input, Entry::name));
    }
}
