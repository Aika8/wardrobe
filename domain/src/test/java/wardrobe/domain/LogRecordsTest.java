package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;
import wardrobe.domain.wear.WearEvent;

/** WR-066: the records of the wear log and of the status history. */
class LogRecordsTest {

    static final Day DAY = Day.of(2026, 11, 29);
    static final ItemId SHIRT = new ItemId("shirt");
    static final ItemId JEANS = new ItemId("jeans");

    @Test
    void wearEventKeepsItsItemsInOrder() {
        WearEvent e = new WearEvent(DAY, List.of(SHIRT, JEANS));
        assertEquals(DAY, e.on());
        assertEquals(List.of(SHIRT, JEANS), e.items());
    }

    @Test
    void wearEventCopiesTheList() {
        List<ItemId> items = new ArrayList<>(List.of(SHIRT));
        WearEvent e = new WearEvent(DAY, items);
        items.add(JEANS);
        assertEquals(List.of(SHIRT), e.items());
        assertThrows(UnsupportedOperationException.class, () -> e.items().add(JEANS));
    }

    @Test
    void wearEventRefusesBadInput() {
        assertThrows(NullPointerException.class, () -> new WearEvent(null, List.of(SHIRT)));
        assertThrows(NullPointerException.class, () -> new WearEvent(DAY, null));
        assertThrows(IllegalArgumentException.class, () -> new WearEvent(DAY, List.of()));
        List<ItemId> withNull = new ArrayList<>();
        withNull.add(null);
        assertThrows(NullPointerException.class, () -> new WearEvent(DAY, withNull));
        IllegalArgumentException twice = assertThrows(IllegalArgumentException.class,
                () -> new WearEvent(DAY, List.of(SHIRT, JEANS, new ItemId("shirt"))));
        assertTrue(twice.getMessage().contains("shirt"), twice.getMessage());
    }

    @Test
    void statusChangeNeedsAChange() {
        StatusChange c = new StatusChange(SHIRT, ItemStatus.CLEAN, ItemStatus.IN_WASH, DAY);
        assertEquals(ItemStatus.IN_WASH, c.to());
        assertThrows(IllegalArgumentException.class,
                () -> new StatusChange(SHIRT, ItemStatus.CLEAN, ItemStatus.CLEAN, DAY));
    }

    @Test
    void statusChangeDoesNotJudgeTheTable() {
        // IN_REPAIR -> ON_TRIP is not in ItemStatus's table; the record only stores what happened.
        assertTrue(!ItemStatus.IN_REPAIR.canBecome(ItemStatus.ON_TRIP));
        new StatusChange(SHIRT, ItemStatus.IN_REPAIR, ItemStatus.ON_TRIP, DAY);
    }

    @Test
    void statusChangeRefusesNulls() {
        assertThrows(NullPointerException.class, () -> new StatusChange(null, ItemStatus.CLEAN, ItemStatus.IN_WASH, DAY));
        assertThrows(NullPointerException.class, () -> new StatusChange(SHIRT, null, ItemStatus.IN_WASH, DAY));
        assertThrows(NullPointerException.class, () -> new StatusChange(SHIRT, ItemStatus.CLEAN, null, DAY));
        assertThrows(NullPointerException.class,
                () -> new StatusChange(SHIRT, ItemStatus.CLEAN, ItemStatus.IN_WASH, null));
    }

    @Test
    void historyOfFiltersOneItemInOrder() {
        List<StatusChange> stored = new ArrayList<>();
        StatusHistory history = new StatusHistory() {
            @Override
            public void record(StatusChange change) {
                stored.add(change);
            }

            @Override
            public List<StatusChange> all() {
                return List.copyOf(stored);
            }
        };
        StatusChange a = new StatusChange(SHIRT, ItemStatus.CLEAN, ItemStatus.IN_WASH, DAY);
        StatusChange b = new StatusChange(JEANS, ItemStatus.CLEAN, ItemStatus.ON_TRIP, DAY);
        StatusChange c = new StatusChange(SHIRT, ItemStatus.IN_WASH, ItemStatus.CLEAN, DAY.plusDays(1));
        history.record(a);
        history.record(b);
        history.record(c);
        assertEquals(List.of(a, c), history.of(SHIRT));
        assertEquals(List.of(b), history.of(JEANS));
        assertEquals(List.of(), history.of(new ItemId("coat")));
    }
}
