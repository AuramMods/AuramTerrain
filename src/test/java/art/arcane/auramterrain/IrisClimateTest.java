package art.arcane.auramterrain;

import org.junit.Test;

import static org.junit.Assert.*;

public class IrisClimateTest {
    private static IrisClimate.Column dryOrUncut(int ground, float continentalness, float erosion, float weirdness) {
        var terrain = new IrisClimate.Terrain(ground, Math.max(0, 62 - ground), false);
        return IrisClimate.project(-4, 8, terrain, .21f, -.31f, continentalness, erosion, weirdness);
    }

    @Test
    public void signedInclusiveHeightsAndChannelBitMatchIrisV1() {
        assertEquals(new IrisClimate.Terrain(-41, 103, false), IrisClimate.Terrain.decode(0x0100003e003effd7L));
        assertEquals(new IrisClimate.Terrain(54, 8, true), IrisClimate.Terrain.decode(0x0101003e003e0036L));
        assertEquals(new IrisClimate.Terrain(62, 0, false), IrisClimate.Terrain.decode(0x0100003e003e003eL));
        assertEquals(new IrisClimate.Terrain(1023, 0, false), IrisClimate.Terrain.decode(0x010003ff03ff03ffL));
    }

    @Test
    public void invalidVersionRoleLevelsAndDryChannelFail() {
        for (long packed : new long[]{0L, 0x0200003e003e0036L, 0x0102003e003e0036L,
                0x0100003d003d0036L, 0x0100003d003e0036L, 0x0100003e003e0040L,
                0x0101003e003e003eL, 0x0101004000400040L}) {
            var error = assertThrows(IllegalStateException.class, () -> IrisClimate.Terrain.decode(packed));
            assertTrue(error.getMessage().contains(Long.toHexString(packed)));
        }
    }

    @Test
    public void onlyCutWetChannelsProjectRiverValleys() {
        var cut = IrisClimate.Terrain.decode(0x0101003e003e0036L);
        var river = IrisClimate.project(-4, 8, cut, .21f, -.31f, -.8f, .4f, -.8f);
        assertEquals(-.15f, river.continentalness(), 0);
        assertEquals(-.028f, river.weirdness(), 1e-6f);
        assertEquals(.4f, river.erosion(), 0);
        assertEquals(.21f, river.temperature(), 0);
        assertEquals(-.31f, river.humidity(), 0);
        assertEquals(.035f, IrisClimate.project(0, 0, cut, 0, 0, .2f, 0, 1.2f).weirdness(), 0);
        var pond = dryOrUncut(54, .2f, .4f, -.04f);
        assertEquals(-.416f, pond.continentalness(), 1e-6f);
        assertEquals(-.04f, pond.weirdness(), 0);
        assertEquals(-.416f, dryOrUncut(54, -.8f, .4f, -.8f).continentalness(), 1e-6f);
    }

    @Test
    public void wetAndDrySidesOfTheWaterlineUseDifferentClimateBands() {
        assertEquals(-.367f, dryOrUncut(61, .5f, .4f, .8f).continentalness(), 1e-6f);
        assertEquals(-.444f, dryOrUncut(50, .5f, .4f, .8f).continentalness(), 1e-6f);
        assertEquals(-.76f, dryOrUncut(49, .5f, .4f, .8f).continentalness(), 0);
        assertEquals(-.98f, dryOrUncut(-64, .5f, .4f, .8f).continentalness(), 0);
        assertEquals(-.17f, dryOrUncut(62, -.7f, .4f, .8f).continentalness(), 0);
        assertEquals(-.13f, dryOrUncut(64, -.7f, .4f, .8f).continentalness(), 1e-6f);
        assertEquals(-.0374f, dryOrUncut(65, .525f, .4f, .8f).continentalness(), 1e-6f);
        assertEquals(.284493f, dryOrUncut(72, .125f, .4f, .8f).continentalness(), 1e-6f);
        assertEquals(.76f, dryOrUncut(76, .525f, .4f, .8f).continentalness(), 1e-6f);
    }

    @Test
    public void coastalExtensionChangesOnlyContinentalnessOnTheTwoDrySteps() {
        for (int ground : new int[]{65, 66}) {
            var inland = dryOrUncut(ground, .5f, .5f, -.04f);
            assertSame(inland, inland.extendShore((x, z) -> 0x0100003e003e003eL)); // dry G62
            assertSame(inland, inland.extendShore((x, z) -> 0x0101003e003e003dL)); // channel G61
            var shore = inland.extendShore((x, z) -> 0x0100003e003e003dL); // other water G61
            assertEquals(new IrisClimate.Column(-4, 8, ground, inland.temperature(), inland.humidity(),
                    ground == 65 ? -.13f : -.12f, inland.erosion(), inland.weirdness()), shore);
        }
        for (int ground : new int[]{-41, 61, 62, 63, 64, 67, 128}) {
            var column = dryOrUncut(ground, .5f, .5f, -.04f);
            assertSame(column, column.extendShore((x, z) -> {
                throw new AssertionError("Unexpected neighbor lookup at ground " + ground);
            }));
        }
    }

    @Test
    public void dryValleyGuardUsesProjectedContinentalnessAndErosion() {
        assertEquals(-.08f, dryOrUncut(62, .2f, -.8f, -.04f).weirdness(), 1e-6f);
        assertEquals(-.11f, dryOrUncut(65, .5f, -.8f, -.04f).weirdness(), 1e-6f);
        assertEquals(.09f, dryOrUncut(76, .5f, -.3999f, 0).weirdness(), 0);
        assertEquals(.04f, dryOrUncut(76, .5f, -.4f, .04f).weirdness(), 0);
        assertEquals(-.04f, dryOrUncut(128, -.8f, .4f, -.04f).weirdness(), 0);
        assertEquals(.18f, dryOrUncut(70, .2f, .4f, .18f).weirdness(), 0);
    }

    @Test
    public void lowlandLiftIsTaperedAndHighlandTransitionSpansR80Slopes() {
        assertEquals(.15f, dryOrUncut(68, .2f, .15f, .8f).erosion(), 0);
        assertEquals(.62f, dryOrUncut(68, .2f, .5f, .8f).erosion(), 1e-6f);
        assertEquals(.71f, dryOrUncut(68, .2f, .65f, .8f).erosion(), 1e-6f);
        assertEquals(.8f, dryOrUncut(68, .2f, .8f, .8f).erosion(), 0);
        assertEquals(.5f, dryOrUncut(77, .2f, .5f, .8f).erosion(), 0);
        assertEquals(.4f, dryOrUncut(80, .525f, .4f, .8f).erosion(), 0);
        assertEquals(-.226f, dryOrUncut(104, .525f, .4f, .8f).erosion(), 1e-6f);
        var high = dryOrUncut(128, .525f, .4f, .8f);
        assertEquals(-.852f, high.erosion(), 1e-6f);
        assertEquals(.97f, high.continentalness(), 1e-6f);
        assertEquals(.21f, high.temperature(), 0);
        assertEquals(-.31f, high.humidity(), 0);
        assertEquals(.8f, high.weirdness(), 0);
    }

    @Test
    public void depthTracksActualGroundIncludingBedsAndHighPeaks() {
        for (int ground : new int[]{-41, 11, 54, 62, 65, 96, 160, 219}) {
            var column = dryOrUncut(ground, .2f, .4f, .8f);
            assertEquals(0, column.depth(ground), 0);
            assertTrue(column.depth(ground + 4) < 0);
            assertTrue(column.depth(ground - 4) > 0);
        }
        var peak = dryOrUncut(160, -.5f, .4f, .4f);
        assertEquals(.75f, peak.depth(64), 0);
        assertEquals(.8f, peak.depth(32), 0);
        assertEquals(1.03125f, peak.depth(28), 0);
        assertEquals(2f, peak.depth(-64), 0);
        assertEquals(.8f, dryOrUncut(219, .2f, .4f, .8f).depth(64), 0);
        assertEquals(19f / 12f, dryOrUncut(96, .2f, .4f, .8f).depth(-64), 1e-6f);
    }
}
