package wardrobe.domain.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.trip.TripItems.ANY;
import static wardrobe.domain.trip.TripItems.allYear;
import static wardrobe.domain.trip.TripItems.clean;
import static wardrobe.domain.trip.TripItems.item;

import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;
import wardrobe.domain.trip.PackingList.Shortage;

/** AUTO-20261207-2: a short slot keeps the items that suit the trip but are not clean; they are never packed. */
class PackTripWaitingTest {

    /** 4 days, −15…−5 degrees, no laundry: 4 tops, outerwear needed. */
    private static final Trip WINTER_4_DAYS = new Trip(4, -15, -5, false);

    private static List<String> ids(List<Item> items) {
        return items.stream().map(i -> i.id().value()).toList();
    }

    private static Item allYearIn(String id, ItemType type, ItemStatus status) {
        return item(id, type, status, Season.WINTER, Season.SPRING, Season.SUMMER, Season.AUTUMN);
    }

    @Test
    void a_short_winter_top_slot_keeps_only_the_all_year_top_in_the_wash() {
        List<Item> items = List.of(
                clean("t1", ItemType.TOP, Season.WINTER),
                allYearIn("wash", ItemType.TOP, ItemStatus.IN_WASH),
                item("repair", ItemType.TOP, ItemStatus.IN_REPAIR, Season.SUMMER),
                clean("t2", ItemType.TOP, Season.WINTER),
                clean("t3", ItemType.TOP, Season.WINTER),
                allYear("b1", ItemType.BOTTOM), allYear("b2", ItemType.BOTTOM),
                allYear("s1", ItemType.SHOES), allYear("s2", ItemType.SHOES),
                allYear("o1", ItemType.OUTERWEAR));

        PackingList list = PackTrip.pack(WINTER_4_DAYS, items, ANY);

        assertTrue(list.shortages().contains(new Shortage(ItemType.TOP, 4, 3)), list.shortages().toString());
        assertEquals(List.of("wash"), ids(list.waiting().get(ItemType.TOP)));
        assertEquals(List.of("t1", "t2", "t3"), ids(list.chosen().get(ItemType.TOP)), "waiting items are not packed");
    }

    @Test
    void a_slot_that_is_not_short_has_no_key() {
        List<Item> items = List.of(
                allYear("t1", ItemType.TOP), allYear("t2", ItemType.TOP),
                allYearIn("wash", ItemType.TOP, ItemStatus.IN_WASH),
                allYear("b1", ItemType.BOTTOM), allYearIn("bw", ItemType.BOTTOM, ItemStatus.IN_WASH),
                allYear("s1", ItemType.SHOES));

        PackingList list = PackTrip.pack(new Trip(3, 20, 25, false), items, ANY);

        assertEquals(List.of(new Shortage(ItemType.TOP, 3, 2)), list.shortages());
        assertEquals(List.of(ItemType.TOP), List.copyOf(list.waiting().keySet()));
        assertFalse(list.waiting().containsKey(ItemType.BOTTOM));
    }

    @Test
    void a_short_slot_with_nothing_waiting_has_an_empty_list() {
        List<Item> items = List.of(allYear("t1", ItemType.TOP), allYear("b1", ItemType.BOTTOM),
                allYear("s1", ItemType.SHOES));

        PackingList list = PackTrip.pack(new Trip(3, 20, 25, false), items, ANY);

        assertEquals(List.of(), list.waiting().get(ItemType.TOP));
    }

    @Test
    void waiting_keeps_catalogue_order_and_every_status_but_clean() {
        List<Item> items = List.of(
                allYearIn("away", ItemType.TOP, ItemStatus.ON_TRIP),
                allYearIn("repair", ItemType.TOP, ItemStatus.IN_REPAIR),
                allYearIn("wash", ItemType.TOP, ItemStatus.IN_WASH),
                allYear("b1", ItemType.BOTTOM), allYear("s1", ItemType.SHOES));

        PackingList list = PackTrip.pack(new Trip(3, 20, 25, false), items, ANY);

        assertEquals(List.of("away", "repair", "wash"), ids(list.waiting().get(ItemType.TOP)));
    }

    @Test
    void waiting_outerwear_is_judged_against_the_coldest_day() {
        // −5…15 degrees: the trip has winter in it, so autumn-only outerwear does not suit the coldest day.
        Trip cold = new Trip(2, -5, 15, false);
        List<Item> items = List.of(
                item("autumn", ItemType.OUTERWEAR, ItemStatus.IN_WASH, Season.AUTUMN),
                item("winter", ItemType.OUTERWEAR, ItemStatus.IN_REPAIR, Season.WINTER),
                allYear("t1", ItemType.TOP), allYear("t2", ItemType.TOP),
                allYear("b1", ItemType.BOTTOM), allYear("s1", ItemType.SHOES));

        PackingList list = PackTrip.pack(cold, items, ANY);

        assertTrue(list.shortages().stream().anyMatch(s -> s.slot() == ItemType.OUTERWEAR), list.toString());
        assertEquals(List.of("winter"), ids(list.waiting().get(ItemType.OUTERWEAR)));
    }

    @Test
    void waiting_cannot_be_changed() {
        List<Item> items = List.of(allYearIn("wash", ItemType.TOP, ItemStatus.IN_WASH),
                allYear("b1", ItemType.BOTTOM), allYear("s1", ItemType.SHOES));

        PackingList list = PackTrip.pack(new Trip(3, 20, 25, false), items, ANY);

        assertThrows(UnsupportedOperationException.class, () -> list.waiting().remove(ItemType.TOP));
        assertThrows(UnsupportedOperationException.class, () -> list.waiting().get(ItemType.TOP).clear());
    }
}
