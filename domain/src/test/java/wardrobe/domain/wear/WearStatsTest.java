package wardrobe.domain.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.wear.WearItems.clean;
import static wardrobe.domain.wear.WearItems.item;
import static wardrobe.domain.wear.WearItems.worn;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;

class WearStatsTest {
    private static final Day FROM = Day.of(2026, 11, 1);
    private static final Day TO = Day.of(2026, 11, 30);

    private static Day nov(int day) {
        return Day.of(2026, 11, day);
    }

    private static WearStats stats(List<Item> items, WearEvent... events) {
        return WearStats.of(items, List.of(events), Optional.of(FROM), TO);
    }

    private static List<String> ids(List<ItemWear> wears) {
        return wears.stream().map(w -> w.item().id().value()).toList();
    }

    @Test
    void twoEventsOnOneDayCountOnce() {
        Item a = clean("a");
        WearStats stats = stats(List.of(a), worn(nov(5), "a"), worn(nov(5), "a"), worn(nov(7), "a"));

        assertEquals(new ItemWear(a, 2, Optional.of(nov(7)), OptionalLong.of(23)), stats.items().get(0));
    }

    @Test
    void eventsExactlyOnTheEdgesCountAndOneDayOutsideDoesNot() {
        Item a = clean("a");
        Item b = clean("b");
        WearStats stats = stats(List.of(a, b),
                worn(FROM, "a"), worn(TO, "a"),
                worn(FROM.plusDays(-1), "b"), worn(TO.plusDays(1), "b"));

        assertEquals(new ItemWear(a, 2, Optional.of(TO), OptionalLong.of(0)), stats.items().get(0));
        assertEquals(new ItemWear(b, 0, Optional.empty(), OptionalLong.empty()), stats.items().get(1));
    }

    @Test
    void anEmptyStartMeansSinceTheFirstEvent() {
        Item a = clean("a");
        WearStats stats = WearStats.of(List.of(a),
                List.of(worn(Day.of(2020, 1, 1), "a"), worn(nov(10), "a"), worn(TO.plusDays(1), "a")),
                Optional.empty(), TO);

        assertEquals(new ItemWear(a, 2, Optional.of(nov(10)), OptionalLong.of(20)), stats.items().get(0));
    }

    @Test
    void anUnknownIdIsIgnoredAndItsEventStillCountsForKnownItems() {
        Item a = clean("a");
        WearStats stats = stats(List.of(a), worn(nov(3), "ghost"), worn(nov(4), "ghost", "a"));

        assertEquals(List.of(new ItemWear(a, 1, Optional.of(nov(4)), OptionalLong.of(26))), stats.items());
    }

    @Test
    void itemsComeInCatalogueOrderAndEveryStatusIsCounted() {
        Item z = item("z", ItemType.TOP, ItemStatus.IN_WASH);
        Item a = item("a", ItemType.TOP, ItemStatus.ON_TRIP);
        WearStats stats = stats(List.of(z, a), worn(nov(2), "a", "z"));

        assertEquals(List.of("z", "a"), ids(stats.items()));
        assertEquals(1, stats.items().get(0).timesWorn());
        assertEquals(1, stats.items().get(1).timesWorn());
    }

    @Test
    void aStartAfterTheEndIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> WearStats.of(List.of(), List.of(), Optional.of(TO.plusDays(1)), TO));
    }

    @Test
    void aOneDayPeriodIsAllowed() {
        Item a = clean("a");
        WearStats stats = WearStats.of(List.of(a), List.of(worn(TO, "a")), Optional.of(TO), TO);

        assertEquals(1, stats.items().get(0).timesWorn());
    }

    @Test
    void anItemListedTwiceIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> stats(List.of(clean("a"), clean("a"))));
    }

    @Test
    void forgottenExcludesItemsNotCleanAndPutsNeverWornFirst() {
        Item washing = item("washing", ItemType.TOP, ItemStatus.IN_WASH);
        Item old = clean("old");
        Item never1 = clean("never1");
        Item recent = clean("recent");
        Item never2 = clean("never2");
        WearStats stats = stats(List.of(washing, old, never1, recent, never2),
                worn(nov(2), "old"), worn(nov(29), "recent"));

        assertEquals(List.of("never1", "never2", "old"), ids(stats.forgotten(10)));
    }

    @Test
    void forgottenCountsTheBoundaryDaysExactly() {
        Item a = clean("a");
        WearStats stats = stats(List.of(a), worn(nov(20), "a"));   // 10 days before TO

        assertEquals(List.of("a"), ids(stats.forgotten(10)));
        assertEquals(List.of(), ids(stats.forgotten(11)));
    }

    @Test
    void forgottenWithZeroDaysListsEveryCleanItem() {
        Item a = clean("a");
        WearStats stats = stats(List.of(a), worn(TO, "a"));

        assertEquals(List.of("a"), ids(stats.forgotten(0)));
    }

    @Test
    void forgottenPutsTheLongestUnwornFirstAndKeepsCatalogueOrderOnTies() {
        WearStats stats = stats(List.of(clean("b1"), clean("c"), clean("b2"), clean("d")),
                worn(nov(10), "b1", "b2"), worn(nov(5), "c"), worn(nov(29), "d"));

        assertEquals(List.of("c", "b1", "b2"), ids(stats.forgotten(5)));
    }

    @Test
    void forgottenRefusesNegativeDays() {
        WearStats stats = stats(List.of(clean("a")));

        assertThrows(IllegalArgumentException.class, () -> stats.forgotten(-1));
    }

    @Test
    void mostWornPerTypeTakesTheMostWorn() {
        WearStats stats = stats(List.of(clean("once"), clean("twice")),
                worn(nov(1), "once", "twice"), worn(nov(2), "twice"));

        assertEquals("twice", stats.mostWornPerType().get(ItemType.TOP).item().id().value());
    }

    @Test
    void mostWornPerTypeTieGoesToTheMoreRecentlyWornWhicheverComesFirst() {
        WearStats earlierFirst = stats(List.of(clean("earlier"), clean("later")),
                worn(nov(1), "earlier"), worn(nov(2), "later"));
        WearStats laterFirst = stats(List.of(clean("later"), clean("earlier")),
                worn(nov(1), "earlier"), worn(nov(2), "later"));

        assertEquals("later", earlierFirst.mostWornPerType().get(ItemType.TOP).item().id().value());
        assertEquals("later", laterFirst.mostWornPerType().get(ItemType.TOP).item().id().value());
    }

    @Test
    void mostWornPerTypeFullTieGoesToCatalogueOrder() {
        WearStats ab = stats(List.of(clean("a"), clean("b")), worn(nov(3), "a", "b"));
        WearStats ba = stats(List.of(clean("b"), clean("a")), worn(nov(3), "a", "b"));

        assertEquals("a", ab.mostWornPerType().get(ItemType.TOP).item().id().value());
        assertEquals("b", ba.mostWornPerType().get(ItemType.TOP).item().id().value());
    }

    @Test
    void mostWornPerTypeLeavesOutTypesWithNoWearAndKeepsEnumOrder() {
        WearStats stats = stats(List.of(clean("shoes", ItemType.SHOES), clean("dress", ItemType.DRESS),
                        clean("top", ItemType.TOP)),
                worn(nov(1), "shoes"), worn(nov(2), "top"), worn(TO.plusDays(1), "dress"));

        Map<ItemType, ItemWear> most = stats.mostWornPerType();
        assertInstanceOf(EnumMap.class, most);
        assertEquals(List.of(ItemType.TOP, ItemType.SHOES), List.copyOf(most.keySet()));
        assertFalse(most.containsKey(ItemType.DRESS));
    }

    @Test
    void anItemWearMustBeConsistent() {
        Item a = clean("a");
        assertThrows(IllegalArgumentException.class,
                () -> new ItemWear(a, 1, Optional.empty(), OptionalLong.empty()));
        assertThrows(IllegalArgumentException.class,
                () -> new ItemWear(a, 0, Optional.of(TO), OptionalLong.of(0)));
        assertThrows(IllegalArgumentException.class,
                () -> new ItemWear(a, -1, Optional.empty(), OptionalLong.empty()));
    }
}
