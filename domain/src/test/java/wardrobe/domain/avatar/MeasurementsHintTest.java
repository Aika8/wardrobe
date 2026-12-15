package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** A value that looks like centimetres gets a hint in the message; other out-of-range values do not. */
class MeasurementsHintTest {

    private static final Measurements M = TestFigures.MEDIUM;

    private static InvalidMeasurement height(int v) {
        return assertThrows(InvalidMeasurement.class,
                () -> new Measurements(v, M.shoulders(), M.chest(), M.waist(), M.hips(), M.arm(), M.inseam()));
    }

    private static InvalidMeasurement waist(int v) {
        return assertThrows(InvalidMeasurement.class,
                () -> new Measurements(M.height(), M.shoulders(), M.chest(), v, M.hips(), M.arm(), M.inseam()));
    }

    @Test
    void heightInCentimetresGetsAHint() {
        InvalidMeasurement e = height(165);
        assertEquals("height: 165 mm is outside 1300–2200 mm; in centimetres? 165 cm is 1650 mm", e.getMessage());
        assertEquals("height", e.field());
    }

    @Test
    void waistInCentimetresGetsAHint() {
        InvalidMeasurement e = waist(70);
        assertEquals("waist: 70 mm is outside 450–1500 mm; in centimetres? 70 cm is 700 mm", e.getMessage());
        assertEquals("waist", e.field());
    }

    @Test
    void tooSmallEvenTimesTenHasNoHint() {
        assertEquals("height: 1200 mm is outside 1300–2200 mm", height(1200).getMessage());
        assertEquals("height: 100 mm is outside 1300–2200 mm", height(100).getMessage());
    }

    @Test
    void tooBigHasNoHint() {
        assertEquals("height: 2300 mm is outside 1300–2200 mm", height(2300).getMessage());
    }

    @Test
    void hugeNegativeValueDoesNotWrapIntoAHint() {
        // int arithmetic would wrap these into the range; the check is done in long, so no hint
        assertEquals("height: " + Integer.MIN_VALUE + " mm is outside 1300–2200 mm",
                height(Integer.MIN_VALUE).getMessage());
        int wraps = Integer.MIN_VALUE + 165; // as int, wraps * 10 == 1650
        assertEquals(1650, wraps * 10);
        assertEquals("height: " + wraps + " mm is outside 1300–2200 mm", height(wraps).getMessage());
    }
}
