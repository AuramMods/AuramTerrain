package art.arcane.auramterrain;

import org.junit.Test;

import static org.junit.Assert.*;

public class IrisClimateTest {
    private static IrisClimate.Column column(int ground, float continentalness, float weirdness) {
        return IrisClimate.project(-4, 8, ground, .21f, -.31f, continentalness, .4f, weirdness);
    }

    @Test
    public void wetAndDrySidesOfTheWaterlineUseDifferentClimateBands() {
        assertEquals(-.367f, column(61, .5f, .8f).continentalness(), 1e-6f);
        assertEquals(-.444f, column(50, .5f, .8f).continentalness(), 1e-6f);
        assertEquals(-.76f, column(49, .5f, .8f).continentalness(), 0);
        assertEquals(-.98f, column(-64, .5f, .8f).continentalness(), 0);
        assertEquals(-.17f, column(62, -.7f, .8f).continentalness(), 0);
        assertEquals(-.13f, column(64, -.7f, .8f).continentalness(), 1e-6f);
        assertTrue(column(65, -.7f, .8f).continentalness() > -.11f);
    }

    @Test
    public void valleyNeedsShallowWaterAndInlandClimate() {
        var river = column(54, .2f, -.04f);
        assertEquals(-.15f, river.continentalness(), 0);
        assertEquals(-.032f, river.weirdness(), 1e-6f);
        assertTrue(column(53, .2f, .04f).continentalness() < -.35f);
        assertTrue(column(54, -.19f, .04f).continentalness() < -.35f);
        assertTrue(column(54, .2f, .05f).continentalness() < -.35f);
        assertEquals(-.08f, column(62, .2f, -.04f).weirdness(), 1e-6f);
        assertEquals(.06f, column(70, .2f, 0).weirdness(), 0);
        assertEquals(.12f, column(70, .2f, .12f).weirdness(), 0);
    }

    @Test
    public void reliefAndDepthPreserveTheHorizontalAndVerticalTransitions() {
        var low = column(72, .525f, .8f);
        var high = column(96, .525f, .8f);
        assertEquals(.4f, low.erosion(), 0);
        assertEquals(-.852f, high.erosion(), 1e-6f);
        assertEquals(.97f, high.continentalness(), 1e-6f);
        assertTrue(low.continentalness() < high.continentalness());
        assertEquals(.21f, high.temperature(), 0);
        assertEquals(-.31f, high.humidity(), 0);
        assertEquals(.8f, high.weirdness(), 0);
        assertEquals(0, high.depth(96), 0);
        assertEquals(-.5f, high.depth(160), 0);
        assertEquals(.5f, high.depth(32), 0);
        assertEquals(19f / 12f, high.depth(-64), 1e-6f);
        var peak = column(160, -.5f, .4f);
        assertEquals(.8f, peak.depth(32), 0);
        assertEquals(1.03125f, peak.depth(28), 0);
        assertEquals(2f, peak.depth(-64), 0);
    }
}
