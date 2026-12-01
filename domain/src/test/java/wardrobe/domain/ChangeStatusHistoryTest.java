package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.ChangeStatusTest.item;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import wardrobe.domain.history.StatusChange;

class ChangeStatusHistoryTest {
    private static final Day MONDAY = Day.of(2026, 12, 7);
    private static final Day TUESDAY = Day.of(2026, 12, 8);

    @Test
    void oneChangeIsRecordedOnceWithTheSuppliedDay() {
        FakeCatalog catalog = new FakeCatalog(item("a", ItemStatus.CLEAN));
        FakeStatusHistory history = new FakeStatusHistory();

        new ChangeStatus(catalog, history, () -> MONDAY).change(new ItemId("a"), ItemStatus.IN_WASH);

        assertEquals(List.of(new StatusChange(new ItemId("a"), ItemStatus.CLEAN, ItemStatus.IN_WASH, MONDAY)),
                history.all());
        assertEquals(1, catalog.replaces);
    }

    @Test
    void twoChangesOnDifferentDaysAreRecordedInOrder() {
        FakeCatalog catalog = new FakeCatalog(item("a", ItemStatus.CLEAN));
        FakeStatusHistory history = new FakeStatusHistory();
        AtomicReference<Day> today = new AtomicReference<>(MONDAY);
        ChangeStatus changeStatus = new ChangeStatus(catalog, history, today::get);

        changeStatus.change(new ItemId("a"), ItemStatus.IN_WASH);
        today.set(TUESDAY);
        changeStatus.change(new ItemId("a"), ItemStatus.CLEAN);

        assertEquals(List.of(
                new StatusChange(new ItemId("a"), ItemStatus.CLEAN, ItemStatus.IN_WASH, MONDAY),
                new StatusChange(new ItemId("a"), ItemStatus.IN_WASH, ItemStatus.CLEAN, TUESDAY)), history.all());
    }

    @Test
    void aRefusedChangeRecordsNothingAndDoesNotAskTheDay() {
        FakeCatalog catalog = new FakeCatalog(item("a", ItemStatus.IN_WASH));
        FakeStatusHistory history = new FakeStatusHistory();
        AtomicInteger asked = new AtomicInteger();
        Supplier<Day> today = () -> {
            asked.incrementAndGet();
            return MONDAY;
        };

        assertThrows(IllegalStatusChange.class,
                () -> new ChangeStatus(catalog, history, today).change(new ItemId("a"), ItemStatus.ON_TRIP));
        assertEquals(List.of(), history.all());
        assertEquals(0, asked.get());
        assertEquals(0, catalog.replaces);
    }

    @Test
    void anUnknownItemRecordsNothingAndDoesNotAskTheDay() {
        FakeCatalog catalog = new FakeCatalog(item("a", ItemStatus.CLEAN));
        FakeStatusHistory history = new FakeStatusHistory();
        AtomicInteger asked = new AtomicInteger();
        Supplier<Day> today = () -> {
            asked.incrementAndGet();
            return MONDAY;
        };

        assertThrows(UnknownItem.class,
                () -> new ChangeStatus(catalog, history, today).change(new ItemId("nope"), ItemStatus.IN_WASH));
        assertEquals(List.of(), history.all());
        assertEquals(0, asked.get());
    }

    @Test
    void theConstructorWithoutHistoryStillChangesTheStatus() {
        FakeCatalog catalog = new FakeCatalog(item("a", ItemStatus.CLEAN));

        Item changed = new ChangeStatus(catalog).change(new ItemId("a"), ItemStatus.IN_WASH);

        assertEquals(ItemStatus.IN_WASH, changed.status());
        assertEquals(List.of(item("a", ItemStatus.IN_WASH)), catalog.all());
    }
}
