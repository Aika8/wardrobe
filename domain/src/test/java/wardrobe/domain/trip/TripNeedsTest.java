package wardrobe.domain.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;

class TripNeedsTest {

    private static TripNeeds needs(int days, boolean laundry) {
        return TripNeeds.of(new Trip(days, 20, 25, laundry));
    }

    // --- counts -------------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "{0} days, laundry={1}: {2} tops, {3} bottoms")
    @CsvSource({
        "1, false, 1, 1",
        "3, false, 3, 1",
        "4, false, 4, 2",
        "7, false, 7, 3",
        "1, true, 1, 1",
        "3, true, 3, 1",
        "4, true, 4, 2",
        "5, true, 4, 2",
        "7, true, 4, 2",
        "60, false, 60, 20",
        "60, true, 4, 2",
    })
    void tops_and_bottoms_follow_days_and_laundry(int days, boolean laundry, int tops, int bottoms) {
        Map<ItemType, Integer> counts = needs(days, laundry).counts();
        assertEquals(tops, counts.get(ItemType.TOP));
        assertEquals(bottoms, counts.get(ItemType.BOTTOM));
    }

    @ParameterizedTest(name = "{0} days without laundry: {1} bottoms")
    @CsvSource({"2, 1", "3, 1", "4, 2", "6, 2", "7, 3", "9, 3", "10, 4"})
    void bottoms_round_days_over_three_up(int days, int bottoms) {
        assertEquals(bottoms, needs(days, false).counts().get(ItemType.BOTTOM));
    }

    @ParameterizedTest
    @CsvSource({"1, false", "7, true", "60, false"})
    void always_one_pair_of_shoes(int days, boolean laundry) {
        assertEquals(1, needs(days, laundry).counts().get(ItemType.SHOES));
    }

    @Test
    void outerwear_when_the_coldest_day_is_at_most_fifteen() {
        assertEquals(1, TripNeeds.of(new Trip(3, 15, 30, false)).counts().get(ItemType.OUTERWEAR));
        assertEquals(0, TripNeeds.of(new Trip(3, 16, 30, false)).counts().get(ItemType.OUTERWEAR));
        assertEquals(1, TripNeeds.of(new Trip(3, -20, -10, true)).counts().get(ItemType.OUTERWEAR));
    }

    @Test
    void dress_and_accessory_are_not_planned_and_keys_are_in_enum_order() {
        Map<ItemType, Integer> counts = needs(3, false).counts();
        assertFalse(counts.containsKey(ItemType.DRESS));
        assertFalse(counts.containsKey(ItemType.ACCESSORY));
        assertEquals(List.of(ItemType.TOP, ItemType.BOTTOM, ItemType.OUTERWEAR, ItemType.SHOES),
                List.copyOf(counts.keySet()));
    }

    @Test
    void the_answer_cannot_be_changed() {
        TripNeeds n = needs(3, false);
        assertThrows(UnsupportedOperationException.class, () -> n.counts().put(ItemType.DRESS, 1));
        assertThrows(UnsupportedOperationException.class, () -> n.seasons().add(Season.WINTER));
        assertThrows(UnsupportedOperationException.class, () -> n.coldestSeasons().clear());
    }

    // --- bands --------------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "{0}° → {1}")
    @CsvSource({
        "-50, WINTER",
        "-1, WINTER",
        "0, WINTER",
        "1, SPRING AUTUMN",
        "15, SPRING AUTUMN",
        "16, SUMMER",
        "50, SUMMER",
    })
    void one_degree_falls_in_one_band(int celsius, String expected) {
        EnumSet<Season> seasons = EnumSet.noneOf(Season.class);
        for (String s : expected.split(" ")) {
            seasons.add(Season.valueOf(s));
        }
        TripNeeds n = TripNeeds.of(new Trip(2, celsius, celsius, false));
        assertEquals(seasons, n.seasons());
        assertEquals(seasons, n.coldestSeasons());
    }

    @Test
    void from_minus_five_to_twenty_covers_all_four_seasons_in_enum_order() {
        TripNeeds n = TripNeeds.of(new Trip(5, -5, 20, false));
        assertEquals(List.of(Season.WINTER, Season.SPRING, Season.SUMMER, Season.AUTUMN), List.copyOf(n.seasons()));
        assertEquals(EnumSet.of(Season.WINTER), n.coldestSeasons());
    }

    @Test
    void seasons_are_the_union_over_every_degree_and_coldest_is_the_min_band_alone() {
        TripNeeds zeroToOne = TripNeeds.of(new Trip(2, 0, 1, false));
        assertEquals(EnumSet.of(Season.WINTER, Season.SPRING, Season.AUTUMN), zeroToOne.seasons());
        assertEquals(EnumSet.of(Season.WINTER), zeroToOne.coldestSeasons());

        TripNeeds fifteenToSixteen = TripNeeds.of(new Trip(2, 15, 16, false));
        assertEquals(EnumSet.of(Season.SPRING, Season.SUMMER, Season.AUTUMN), fifteenToSixteen.seasons());
        assertEquals(EnumSet.of(Season.SPRING, Season.AUTUMN), fifteenToSixteen.coldestSeasons());

        TripNeeds minusOneToZero = TripNeeds.of(new Trip(2, -1, 0, false));
        assertEquals(EnumSet.of(Season.WINTER), minusOneToZero.seasons());
    }

    // --- validation ---------------------------------------------------------------------------------------------

    @ParameterizedTest(name = "{0}, {1}…{2} is a valid trip")
    @CsvSource({"1, -50, -50", "60, 50, 50", "1, -50, 50", "30, 7, 7"})
    void accepts_the_edges(int days, int minTemp, int maxTemp) {
        Trip trip = new Trip(days, minTemp, maxTemp, true);
        assertEquals(days, trip.days());
        assertEquals(minTemp, trip.minTemp());
        assertEquals(maxTemp, trip.maxTemp());
        assertTrue(trip.laundry());
    }

    @ParameterizedTest(name = "{0}, {1}…{2} is refused naming {3}")
    @CsvSource({
        "0, 10, 20, days",
        "61, 10, 20, days",
        "-1, 10, 20, days",
        "3, -51, 20, minTemp",
        "3, 51, 51, minTemp",
        "3, 10, 51, maxTemp",
        "3, -51, -51, minTemp",
        "3, 10, 9, minTemp",
    })
    void refuses_a_bad_field_and_names_it(int days, int minTemp, int maxTemp, String field) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Trip(days, minTemp, maxTemp, false));
        assertTrue(e.getMessage().startsWith(field + ":"), e.getMessage());
    }

    @Test
    void max_temp_below_the_range_is_named() {
        // minTemp is valid and maxTemp below −50 cannot be reached without minTemp > maxTemp; maxTemp's own range
        // check comes first, so the message names maxTemp.
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> new Trip(3, -50, -51, false));
        assertTrue(e.getMessage().startsWith("maxTemp:"), e.getMessage());
    }
}
