package wardrobe.domain.wear;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.TestItems;
import wardrobe.domain.UnknownItem;

class LogWearTest {
    private static final Day TODAY = Day.of(2026, 11, 26);

    private final FakeWearLog log = new FakeWearLog();
    private final LogWear logWear = new LogWear(
            new Catalog(TestItems.item("a", ItemStatus.CLEAN), TestItems.item("b", ItemStatus.IN_WASH),
                    TestItems.item("c", ItemStatus.IN_REPAIR)),
            log);

    private static List<ItemId> ids(String... ids) {
        return Arrays.stream(ids).map(ItemId::new).toList();
    }

    @Test
    void aDayAfterTodayIsRefusedAndNothingIsLogged() {
        WearRefused refused = assertThrows(WearRefused.class,
                () -> logWear.log(Day.of(2026, 12, 1), ids("a"), TODAY));

        assertEquals("cannot log wearing on 2026-12-01, it is after today 2026-11-26", refused.getMessage());
        assertEquals(List.of(), log.all());
    }

    @Test
    void anEmptyListIsRefusedAndNothingIsLogged() {
        assertThrows(WearRefused.class, () -> logWear.log(TODAY, List.of(), TODAY));
        assertEquals(List.of(), log.all());
    }

    @Test
    void anIdTwiceIsRefusedAndNothingIsLogged() {
        assertThrows(WearRefused.class, () -> logWear.log(TODAY, ids("a", "b", "a"), TODAY));
        assertEquals(List.of(), log.all());
    }

    @Test
    void theFirstUnknownIdInInputOrderIsReportedAndNothingIsLogged() {
        UnknownItem unknown = assertThrows(UnknownItem.class,
                () -> logWear.log(TODAY, ids("a", "zz", "b", "yy"), TODAY));

        assertEquals(new ItemId("zz"), unknown.id());
        assertEquals(List.of(), log.all());
    }

    @Test
    void wearingTodayIsLoggedAndReturned() {
        WearEvent event = logWear.log(TODAY, ids("a", "b"), TODAY);

        assertEquals(new WearEvent(TODAY, ids("a", "b")), event);
        assertEquals(List.of(event), log.all());
    }

    @Test
    void wearingOnAPastDayIsLogged() {
        Day past = TODAY.plusDays(-30);
        WearEvent event = logWear.log(past, ids("c"), TODAY);

        assertEquals(List.of(new WearEvent(past, ids("c"))), log.all());
        assertEquals(event, log.all().get(0));
    }

    @Test
    void twoEventsOnOneDayAreBothStoredInOrder() {
        WearEvent first = logWear.log(TODAY, ids("a"), TODAY);
        WearEvent second = logWear.log(TODAY, ids("a", "b"), TODAY);

        assertEquals(List.of(first, second), log.all());
    }

    /** Items by id; this package cannot see {@code wardrobe.domain.FakeCatalog}. */
    private static final class Catalog implements ItemCatalog {
        private final List<Item> items;

        Catalog(Item... items) {
            this.items = new ArrayList<>(List.of(items));
        }

        @Override
        public List<Item> all() {
            return List.copyOf(items);
        }

        @Override
        public Optional<Item> find(ItemId id) {
            return items.stream().filter(i -> i.id().equals(id)).findFirst();
        }

        @Override
        public void replace(Item item) {
            throw new AssertionError("LogWear must not change items");
        }
    }
}
