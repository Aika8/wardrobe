package wardrobe.domain.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.trip.TripItems.ANY;
import static wardrobe.domain.trip.TripItems.allYear;
import static wardrobe.domain.trip.TripItems.clean;
import static wardrobe.domain.trip.TripItems.item;
import static wardrobe.domain.trip.TripItems.onlyPairs;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;
import wardrobe.domain.trip.PackingList.Shortage;

class PackTripTest {

    /** 3 days, 20…25 degrees, no laundry: 3 tops, 1 bottom, 1 pair of shoes, no outerwear. */
    private static final Trip SUMMER_3_DAYS = new Trip(3, 20, 25, false);

    private static List<String> ids(List<Item> items) {
        return items.stream().map(i -> i.id().value()).toList();
    }

    @Test
    void three_day_trip_without_laundry_with_enough_items() {
        List<Item> items = List.of(
                allYear("t1", ItemType.TOP), allYear("t2", ItemType.TOP), allYear("t3", ItemType.TOP),
                allYear("t4", ItemType.TOP), allYear("b1", ItemType.BOTTOM), allYear("b2", ItemType.BOTTOM),
                allYear("s1", ItemType.SHOES), allYear("o1", ItemType.OUTERWEAR));

        PackingList list = PackTrip.pack(SUMMER_3_DAYS, items, ANY);

        assertEquals(TripNeeds.of(SUMMER_3_DAYS), list.needs());
        assertEquals(List.of("t1", "t2", "t3"), ids(list.chosen().get(ItemType.TOP)));
        assertEquals(List.of("b1"), ids(list.chosen().get(ItemType.BOTTOM)));
        assertEquals(List.of("s1"), ids(list.chosen().get(ItemType.SHOES)));
        assertFalse(list.chosen().containsKey(ItemType.OUTERWEAR), "a slot needing 0 is absent");
        assertTrue(list.shortages().isEmpty());
    }

    @Test
    void an_item_not_clean_is_never_chosen() {
        List<Item> items = List.of(
                item("wash", ItemType.TOP, ItemStatus.IN_WASH, Season.SUMMER),
                item("repair", ItemType.TOP, ItemStatus.IN_REPAIR, Season.SUMMER),
                item("away", ItemType.TOP, ItemStatus.ON_TRIP, Season.SUMMER),
                clean("t1", ItemType.TOP, Season.SUMMER),
                clean("b1", ItemType.BOTTOM, Season.SUMMER),
                clean("s1", ItemType.SHOES, Season.SUMMER));

        PackingList list = PackTrip.pack(SUMMER_3_DAYS, items, ANY);

        assertEquals(List.of("t1"), ids(list.chosen().get(ItemType.TOP)));
        list.chosen().values().forEach(chosen -> chosen.forEach(
                i -> assertEquals(ItemStatus.CLEAN, i.status(), () -> i.id() + " is not clean")));
        assertEquals(List.of(new Shortage(ItemType.TOP, 3, 1)), list.shortages());
    }

    @Test
    void a_summer_only_top_is_not_chosen_for_a_winter_trip() {
        Trip winter = new Trip(2, -15, -5, false);
        List<Item> items = List.of(
                clean("summer", ItemType.TOP, Season.SUMMER),
                clean("warm", ItemType.TOP, Season.WINTER, Season.AUTUMN),
                clean("w2", ItemType.TOP, Season.WINTER));

        PackingList list = PackTrip.pack(winter, items, ANY);

        assertEquals(List.of("warm", "w2"), ids(list.chosen().get(ItemType.TOP)));
    }

    @Test
    void outerwear_for_five_to_twenty_five_degrees_needs_spring_or_autumn() {
        Trip trip = new Trip(2, 5, 25, false);
        List<Item> items = List.of(
                clean("summer-coat", ItemType.OUTERWEAR, Season.SUMMER),
                clean("winter-coat", ItemType.OUTERWEAR, Season.WINTER),
                clean("autumn-coat", ItemType.OUTERWEAR, Season.AUTUMN),
                clean("spring-coat", ItemType.OUTERWEAR, Season.SPRING));

        PackingList list = PackTrip.pack(trip, items, ANY);

        assertEquals(List.of("autumn-coat"), ids(list.chosen().get(ItemType.OUTERWEAR)));
    }

    @Test
    void outerwear_of_the_wrong_season_only_is_a_shortage() {
        Trip trip = new Trip(2, 5, 25, false);
        List<Item> items = List.of(clean("summer-coat", ItemType.OUTERWEAR, Season.SUMMER));

        PackingList list = PackTrip.pack(trip, items, ANY);

        assertEquals(List.of(), list.chosen().get(ItemType.OUTERWEAR));
        assertTrue(list.shortages().contains(new Shortage(ItemType.OUTERWEAR, 1, 0)));
    }

    @Test
    void tops_and_shoes_that_go_with_the_chosen_bottom_come_first() {
        List<Item> items = List.of(
                clean("t-alone1", ItemType.TOP, Season.SUMMER),
                clean("t-alone2", ItemType.TOP, Season.SUMMER),
                clean("t-goes1", ItemType.TOP, Season.SUMMER),
                clean("t-alone3", ItemType.TOP, Season.SUMMER),
                clean("t-goes2", ItemType.TOP, Season.SUMMER),
                clean("s-alone", ItemType.SHOES, Season.SUMMER),
                clean("s-goes", ItemType.SHOES, Season.SUMMER),
                clean("b1", ItemType.BOTTOM, Season.SUMMER),
                clean("b2", ItemType.BOTTOM, Season.SUMMER));
        var rule = onlyPairs(Set.of(Set.of("t-goes1", "b1"), Set.of("t-goes2", "b1"), Set.of("s-goes", "b1"),
                Set.of("t-alone1", "b2")));

        PackingList list = PackTrip.pack(SUMMER_3_DAYS, items, rule);

        assertEquals(List.of("b1"), ids(list.chosen().get(ItemType.BOTTOM)), "bottoms in catalogue order");
        assertEquals(List.of("t-goes1", "t-goes2", "t-alone1"), ids(list.chosen().get(ItemType.TOP)),
                "tops that go with b1 first, then the rest in catalogue order");
        assertEquals(List.of("s-goes"), ids(list.chosen().get(ItemType.SHOES)));
    }

    @Test
    void without_a_bottom_tops_and_shoes_are_taken_in_catalogue_order() {
        List<Item> items = List.of(
                clean("t1", ItemType.TOP, Season.SUMMER), clean("t2", ItemType.TOP, Season.SUMMER),
                clean("t3", ItemType.TOP, Season.SUMMER), clean("s1", ItemType.SHOES, Season.SUMMER));

        PackingList list = PackTrip.pack(SUMMER_3_DAYS, items, onlyPairs(Set.of()));

        assertEquals(List.of("t1", "t2", "t3"), ids(list.chosen().get(ItemType.TOP)));
        assertEquals(List.of("s1"), ids(list.chosen().get(ItemType.SHOES)));
        assertEquals(List.of(), list.chosen().get(ItemType.BOTTOM));
        assertEquals(List.of(new Shortage(ItemType.BOTTOM, 1, 0)), list.shortages());
    }

    @Test
    void every_shortage_is_reported_with_its_counts() {
        Trip trip = new Trip(5, 0, 10, false);   // 5 tops, 2 bottoms, 1 shoes, 1 outerwear
        List<Item> items = List.of(
                allYear("t1", ItemType.TOP), allYear("t2", ItemType.TOP), allYear("t3", ItemType.TOP),
                allYear("b1", ItemType.BOTTOM));

        PackingList list = PackTrip.pack(trip, items, ANY);

        assertEquals(List.of(
                new Shortage(ItemType.TOP, 5, 3),
                new Shortage(ItemType.BOTTOM, 2, 1),
                new Shortage(ItemType.OUTERWEAR, 1, 0),
                new Shortage(ItemType.SHOES, 1, 0)), list.shortages());
        assertEquals(List.of("t1", "t2", "t3"), ids(list.chosen().get(ItemType.TOP)), "a short slot gets all found");
        assertEquals("need 5 TOP for this trip, found 3 clean that suit it", list.shortages().get(0).message());
    }

    @Test
    void the_same_input_gives_the_same_list() {
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            items.add(clean("t" + i, ItemType.TOP, i % 2 == 0 ? Season.SUMMER : Season.WINTER));
            items.add(clean("b" + i, ItemType.BOTTOM, Season.SUMMER, Season.SPRING));
        }
        items.add(clean("s1", ItemType.SHOES, Season.SUMMER));
        Trip trip = new Trip(7, 18, 30, false);
        var rule = onlyPairs(Set.of(Set.of("t4", "b0"), Set.of("t2", "b1")));

        PackingList first = PackTrip.pack(trip, items, rule);
        PackingList second = PackTrip.pack(trip, List.copyOf(items), rule);

        assertNotSame(first, second);
        assertEquals(first, second);
        assertEquals(List.of("t2", "t4", "t0"), ids(first.chosen().get(ItemType.TOP)));
    }
}
