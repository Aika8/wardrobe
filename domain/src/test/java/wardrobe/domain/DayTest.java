package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** WR-066: the domain's own calendar day agrees with java.time on 1900–2100. */
class DayTest {

    @Test
    void agreesWithLocalDateOnEveryDayFrom1900To2100() {
        LocalDate last = LocalDate.of(2100, 12, 31);
        int checked = 0;
        for (LocalDate d = LocalDate.of(1900, 1, 1); !d.isAfter(last); d = d.plusDays(1)) {
            Day day = Day.of(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
            assertEquals(d.toEpochDay(), day.epochDay(), d.toString());
            assertEquals(d.toString(), day.toString());
            assertEquals(d.getYear(), day.year());
            assertEquals(d.getMonthValue(), day.month());
            assertEquals(d.getDayOfMonth(), day.dayOfMonth());
            assertEquals(day, Day.parse(day.toString()));
            assertEquals(day, new Day(d.toEpochDay()));
            checked++;
        }
        assertEquals(73_414, checked);
    }

    @Test
    void edgesOfTheRangeAgreeToo() {
        for (LocalDate d : List.of(LocalDate.of(1, 1, 1), LocalDate.of(9999, 12, 31), LocalDate.of(1600, 2, 29))) {
            Day day = Day.of(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
            assertEquals(d.toEpochDay(), day.epochDay());
            assertEquals(d.toString(), day.toString());
        }
        assertThrows(IllegalArgumentException.class, () -> Day.of(9999, 12, 31).plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> Day.of(1, 1, 1).plusDays(-1));
    }

    @Test
    void leapYearsAreGregorian() {
        assertEquals(LocalDate.of(2024, 2, 29).toEpochDay(), Day.of(2024, 2, 29).epochDay());
        assertEquals(LocalDate.of(2000, 2, 29).toEpochDay(), Day.of(2000, 2, 29).epochDay());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Day.of(2100, 2, 29));
        assertTrue(e.getMessage().contains("day of month"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> Day.of(2026, 4, 31));
    }

    @Test
    void badPartsAreNamed() {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Day.of(0, 1, 1)).getMessage().contains("year"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Day.of(10_000, 1, 1)).getMessage()
                .contains("year"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Day.of(2026, 13, 1)).getMessage()
                .contains("month"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Day.of(2026, 0, 1)).getMessage()
                .contains("month"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> Day.of(2026, 1, 0)).getMessage()
                .contains("day of month"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-2-1", "2026-02-30", "2026-02-01T00:00", "", " ", "26-02-01", "2026/02/01",
            "+2026-02-01", "2026-02-1a", "０２０２6-02-01", "2026-13-01", "0000-01-01"})
    void parseIsStrict(String text) {
        assertThrows(IllegalArgumentException.class, () -> Day.parse(text));
    }

    @Test
    void parseRefusesNull() {
        assertThrows(IllegalArgumentException.class, () -> Day.parse(null));
    }

    @Test
    void parseReadsIso() {
        assertEquals(Day.of(2026, 2, 1), Day.parse("2026-02-01"));
        assertEquals("0042-03-07", Day.of(42, 3, 7).toString());
        assertEquals(Day.of(42, 3, 7), Day.parse("0042-03-07"));
    }

    @Test
    void daysUntilGoesBothWays() {
        Day a = Day.of(2026, 12, 25);
        Day b = Day.of(2027, 1, 4);
        assertEquals(10, a.daysUntil(b));
        assertEquals(-10, b.daysUntil(a));
        assertEquals(0, a.daysUntil(a));
        assertEquals(b, a.plusDays(10));
        assertEquals(a, b.plusDays(-10));
        assertEquals(Day.of(2024, 3, 1), Day.of(2024, 2, 28).plusDays(2));
    }

    @Test
    void ordersByTime() {
        Day early = Day.of(1999, 12, 31);
        Day mid = Day.of(2000, 1, 1);
        Day late = Day.of(2026, 11, 29);
        List<Day> days = new ArrayList<>(List.of(late, early, mid));
        Collections.sort(days);
        assertEquals(List.of(early, mid, late), days);
        assertTrue(early.compareTo(late) < 0);
        assertEquals(0, mid.compareTo(Day.of(2000, 1, 1)));
    }
}
