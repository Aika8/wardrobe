package wardrobe.app.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Day;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.history.StatusChange;

class InMemoryStatusHistoryTest {

    private static StatusChange change(String item, ItemStatus from, ItemStatus to, long day) {
        return new StatusChange(new ItemId(item), from, to, new Day(day));
    }

    @Test
    void startsEmpty() {
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        assertTrue(history.all().isEmpty());
        assertTrue(history.of(new ItemId("white-shirt")).isEmpty());
    }

    @Test
    void keepsTheOrderOfRecords() {
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        StatusChange first = change("white-shirt", ItemStatus.CLEAN, ItemStatus.IN_WASH, 20_002);
        StatusChange second = change("blue-jeans", ItemStatus.CLEAN, ItemStatus.ON_TRIP, 20_000);
        StatusChange third = change("white-shirt", ItemStatus.IN_WASH, ItemStatus.CLEAN, 20_001);
        history.record(first);
        history.record(second);
        history.record(third);
        assertEquals(List.of(first, second, third), history.all());
    }

    @Test
    void ofKeepsOnlyThatItemInRecordOrder() {
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        StatusChange shirtOut = change("white-shirt", ItemStatus.CLEAN, ItemStatus.IN_WASH, 20_002);
        StatusChange jeans = change("blue-jeans", ItemStatus.CLEAN, ItemStatus.IN_REPAIR, 20_000);
        StatusChange shirtBack = change("white-shirt", ItemStatus.IN_WASH, ItemStatus.CLEAN, 20_001);
        history.record(shirtOut);
        history.record(jeans);
        history.record(shirtBack);
        assertEquals(List.of(shirtOut, shirtBack), history.of(new ItemId("white-shirt")));
        assertEquals(List.of(jeans), history.of(new ItemId("blue-jeans")));
        assertTrue(history.of(new ItemId("red-scarf")).isEmpty());
    }

    @Test
    void snapshotsDoNotChangeAfterALaterRecord() {
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        StatusChange first = change("white-shirt", ItemStatus.CLEAN, ItemStatus.IN_WASH, 20_000);
        history.record(first);
        List<StatusChange> all = history.all();
        List<StatusChange> ofShirt = history.of(new ItemId("white-shirt"));
        history.record(change("white-shirt", ItemStatus.IN_WASH, ItemStatus.CLEAN, 20_001));
        assertEquals(List.of(first), all);
        assertEquals(List.of(first), ofShirt);
        assertEquals(2, history.all().size());
        assertEquals(2, history.of(new ItemId("white-shirt")).size());
    }

    @Test
    void snapshotsAreImmutable() {
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        history.record(change("white-shirt", ItemStatus.CLEAN, ItemStatus.IN_WASH, 20_000));
        StatusChange other = change("blue-jeans", ItemStatus.CLEAN, ItemStatus.IN_WASH, 20_001);
        List<StatusChange> all = history.all();
        List<StatusChange> ofShirt = history.of(new ItemId("white-shirt"));
        assertThrows(UnsupportedOperationException.class, () -> all.add(other));
        assertThrows(UnsupportedOperationException.class, () -> all.clear());
        assertThrows(UnsupportedOperationException.class, () -> ofShirt.add(other));
    }

    @Test
    void rejectsNull() {
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        assertThrows(NullPointerException.class, () -> history.record(null));
        assertThrows(NullPointerException.class, () -> history.of(null));
    }

    @Test
    void concurrentRecordsLoseNoneAndKeepEachThreadsOrder() throws Exception {
        int threads = 8;
        int recordsPerThread = 500;
        InMemoryStatusHistory history = new InMemoryStatusHistory();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> done = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                String item = "thread-" + t;
                done.add(pool.submit(() -> {
                    start.await();
                    for (int n = 0; n < recordsPerThread; n++) {
                        ItemStatus from = n % 2 == 0 ? ItemStatus.CLEAN : ItemStatus.IN_WASH;
                        ItemStatus to = n % 2 == 0 ? ItemStatus.IN_WASH : ItemStatus.CLEAN;
                        history.record(change(item, from, to, n));
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : done) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(threads * recordsPerThread, history.all().size());
        List<Long> expected = new ArrayList<>();
        for (long n = 0; n < recordsPerThread; n++) {
            expected.add(n);
        }
        for (int t = 0; t < threads; t++) {
            ItemId item = new ItemId("thread-" + t);
            List<Long> days = history.of(item).stream().map(c -> c.on().epochDay()).toList();
            assertEquals(expected, days, "order of " + item);
        }
    }
}
