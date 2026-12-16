package wardrobe.domain.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Day;

class PeriodTest {
    private static Day nov(int day) {
        return Day.of(2026, 11, day);
    }

    @Test
    void bothEndsAreInclusive() {
        Period period = new Period(Optional.of(nov(10)), Optional.of(nov(20)));
        assertFalse(period.contains(nov(9)));
        assertTrue(period.contains(nov(10)));
        assertTrue(period.contains(nov(15)));
        assertTrue(period.contains(nov(20)));
        assertFalse(period.contains(nov(21)));
    }

    @Test
    void anEmptyStartHasNoLowerBound() {
        Period period = new Period(Optional.empty(), Optional.of(nov(20)));
        assertTrue(period.contains(Day.of(1970, 1, 1)));
        assertTrue(period.contains(nov(20)));
        assertFalse(period.contains(nov(21)));
    }

    @Test
    void anEmptyEndHasNoUpperBound() {
        Period period = new Period(Optional.of(nov(10)), Optional.empty());
        assertFalse(period.contains(nov(9)));
        assertTrue(period.contains(nov(10)));
        assertTrue(period.contains(Day.of(2099, 12, 31)));
    }

    @Test
    void bothEndsEmptyContainsEveryDay() {
        Period period = new Period(Optional.empty(), Optional.empty());
        assertTrue(period.contains(Day.of(1970, 1, 1)));
        assertTrue(period.contains(Day.of(2099, 12, 31)));
    }

    @Test
    void aOneDayPeriodContainsOnlyThatDay() {
        Period period = new Period(Optional.of(nov(15)), Optional.of(nov(15)));
        assertFalse(period.contains(nov(14)));
        assertTrue(period.contains(nov(15)));
        assertFalse(period.contains(nov(16)));
    }

    @Test
    void aReversedPeriodIsRefused() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Period(Optional.of(nov(21)), Optional.of(nov(20))));
        assertEquals("period start 2026-11-21 is after its end 2026-11-20", e.getMessage());
    }

    @Test
    void nullsAreRefused() {
        assertThrows(NullPointerException.class, () -> new Period(null, Optional.empty()));
        assertThrows(NullPointerException.class, () -> new Period(Optional.empty(), null));
        Period period = new Period(Optional.empty(), Optional.empty());
        assertThrows(NullPointerException.class, () -> period.contains(null));
    }
}
