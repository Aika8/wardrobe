package wardrobe.app.wear;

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
import wardrobe.domain.wear.WearEvent;

class InMemoryWearLogTest {

    private static WearEvent event(String item, long day) {
        return new WearEvent(new Day(day), List.of(new ItemId(item)));
    }

    @Test
    void startsEmpty() {
        assertTrue(new InMemoryWearLog().all().isEmpty());
    }

    @Test
    void keepsTheOrderOfAddsFromOneThread() {
        InMemoryWearLog log = new InMemoryWearLog();
        WearEvent first = event("white-shirt", 20_000);
        WearEvent second = event("blue-jeans", 19_000);
        WearEvent third = event("white-shirt", 21_000);
        log.add(first);
        log.add(second);
        log.add(third);
        assertEquals(List.of(first, second, third), log.all());
    }

    @Test
    void snapshotDoesNotChangeAfterALaterAdd() {
        InMemoryWearLog log = new InMemoryWearLog();
        WearEvent first = event("white-shirt", 20_000);
        log.add(first);
        List<WearEvent> snapshot = log.all();
        log.add(event("blue-jeans", 20_001));
        assertEquals(List.of(first), snapshot);
        assertEquals(2, log.all().size());
    }

    @Test
    void snapshotIsImmutable() {
        InMemoryWearLog log = new InMemoryWearLog();
        log.add(event("white-shirt", 20_000));
        List<WearEvent> snapshot = log.all();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(event("blue-jeans", 20_001)));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.clear());
    }

    @Test
    void rejectsNull() {
        assertThrows(NullPointerException.class, () -> new InMemoryWearLog().add(null));
    }

    @Test
    void concurrentAddsLoseNoneAndKeepEachThreadsOrder() throws Exception {
        int threads = 8;
        int addsPerThread = 500;
        InMemoryWearLog log = new InMemoryWearLog();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> done = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                String item = "thread-" + t;
                done.add(pool.submit(() -> {
                    start.await();
                    for (int n = 0; n < addsPerThread; n++) {
                        log.add(event(item, n));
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

        List<WearEvent> all = log.all();
        assertEquals(threads * addsPerThread, all.size());
        for (int t = 0; t < threads; t++) {
            ItemId item = new ItemId("thread-" + t);
            List<Long> days = all.stream()
                    .filter(e -> e.items().equals(List.of(item)))
                    .map(e -> e.on().epochDay())
                    .toList();
            List<Long> expected = new ArrayList<>();
            for (long n = 0; n < addsPerThread; n++) {
                expected.add(n);
            }
            assertEquals(expected, days, "order of " + item);
        }
    }
}
