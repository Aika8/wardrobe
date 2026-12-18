package wardrobe.domain.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.trip.TripItems.ANY;
import static wardrobe.domain.trip.TripItems.allYear;
import static wardrobe.domain.trip.TripItems.clean;
import static wardrobe.domain.trip.TripItems.onlyPairs;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;

/** {@link PackingList#alone()}: packed items that go with none of the packed bottoms (AUTO-20261207-1). */
class PackTripAloneTest {

    /** 3 days, 0…10 degrees, no laundry: 3 tops, 1 bottom, 1 pair of shoes, 1 outerwear. */
    private static final Trip COOL_3_DAYS = new Trip(3, 0, 10, false);

    private static List<String> ids(List<Item> items) {
        return items.stream().map(i -> i.id().value()).toList();
    }

    private static List<Item> wardrobe() {
        return List.of(
                allYear("o1", ItemType.OUTERWEAR),
                allYear("s1", ItemType.SHOES),
                allYear("t1", ItemType.TOP), allYear("t2", ItemType.TOP), allYear("t3", ItemType.TOP),
                allYear("b1", ItemType.BOTTOM));
    }

    @Test
    void packed_items_that_go_with_no_bottom_are_named_in_slot_order() {
        PackingList list = PackTrip.pack(COOL_3_DAYS, wardrobe(), onlyPairs(Set.of(Set.of("t1", "b1"))));

        assertEquals(List.of("b1"), ids(list.chosen().get(ItemType.BOTTOM)));
        assertEquals(List.of("t1", "t2", "t3"), ids(list.chosen().get(ItemType.TOP)));
        assertEquals(List.of("t2", "t3", "s1", "o1"), ids(list.alone()),
                "TOP, then SHOES, then OUTERWEAR, each in its chosen order");
    }

    @Test
    void an_item_going_with_any_one_of_several_bottoms_is_not_alone() {
        Trip trip = new Trip(5, 0, 10, false);   // 5 tops, 2 bottoms, 1 shoes, 1 outerwear
        List<Item> items = List.of(
                allYear("t1", ItemType.TOP), allYear("t2", ItemType.TOP), allYear("t3", ItemType.TOP),
                allYear("t4", ItemType.TOP), allYear("t5", ItemType.TOP),
                allYear("b1", ItemType.BOTTOM), allYear("b2", ItemType.BOTTOM),
                allYear("s1", ItemType.SHOES), allYear("o1", ItemType.OUTERWEAR));
        var rule = onlyPairs(Set.of(Set.of("t1", "b1"), Set.of("t2", "b2"), Set.of("s1", "b2"), Set.of("o1", "b1")));

        PackingList list = PackTrip.pack(trip, items, rule);

        assertEquals(List.of("t3", "t4", "t5"), ids(list.alone()));
    }

    @Test
    void with_a_rule_where_everything_goes_nothing_is_alone() {
        PackingList list = PackTrip.pack(COOL_3_DAYS, wardrobe(), ANY);

        assertTrue(list.alone().isEmpty());
    }

    @Test
    void with_no_bottom_packed_nothing_is_alone() {
        List<Item> items = List.of(
                clean("t1", ItemType.TOP, Season.SUMMER), clean("t2", ItemType.TOP, Season.SUMMER),
                clean("s1", ItemType.SHOES, Season.SUMMER));

        PackingList list = PackTrip.pack(new Trip(3, 20, 25, false), items, onlyPairs(Set.of()));

        assertEquals(List.of(), list.chosen().get(ItemType.BOTTOM));
        assertTrue(list.alone().isEmpty());
    }

    @Test
    void alone_cannot_be_changed() {
        PackingList list = PackTrip.pack(COOL_3_DAYS, wardrobe(), onlyPairs(Set.of()));

        assertThrows(UnsupportedOperationException.class, () -> list.alone().clear());
    }
}
