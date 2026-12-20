package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.app.history.InMemoryStatusHistory;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Day;
import wardrobe.domain.IllegalStatusChange;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;

/**
 * Many threads change the status of one item through the server's adapters ({@link InMemoryItemCatalog},
 * {@link InMemoryStatusHistory}) wired as {@link StatusConfig} wires them: the history must read as one chain in
 * the order the catalogue applied the changes — each change's {@code from} is the previous change's {@code to},
 * the first starts from the seeded status, and the last ends at the status the catalogue holds.
 *
 * <p>The history is wrapped in one that yields before recording, to widen the window between the catalogue step
 * and the record; with the record outside the catalogue's lock the chain breaks within a few rounds.
 */
class StatusHistoryOrderTest {

    static final ItemId ITEM = new ItemId("striped-tee");
    static final int THREADS = 8;
    static final int CHANGES_PER_THREAD = 500;

    /** The server's history, yielding the thread before each record. */
    static final class YieldingHistory implements StatusHistory {
        final InMemoryStatusHistory inner = new InMemoryStatusHistory();

        @Override
        public void record(StatusChange change) {
            Thread.yield();
            inner.record(change);
        }

        @Override
        public List<StatusChange> all() {
            return inner.all();
        }
    }

    @Test
    void concurrentChangesOfOneItemAreRecordedAsOneChain() throws Exception {
        InMemoryItemCatalog catalog = new InMemoryItemCatalog();
        ItemStatus seeded = catalog.find(ITEM).orElseThrow().status();
        YieldingHistory history = new YieldingHistory();
        ChangeStatus changeStatus = new ChangeStatus(catalog, history, () -> Day.of(2026, 12, 1));

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> accepted = new ArrayList<>();
        try {
            for (int t = 0; t < THREADS; t++) {
                accepted.add(pool.submit(() -> {
                    start.await();
                    int done = 0;
                    ItemStatus[] all = ItemStatus.values();
                    for (int i = 0; i < CHANGES_PER_THREAD; i++) {
                        ItemStatus target = all[ThreadLocalRandom.current().nextInt(all.length)];
                        try {
                            changeStatus.change(ITEM, target);
                            done++;
                        } catch (IllegalStatusChange refused) {
                            // another thread moved the item first; a refused change records nothing
                        }
                    }
                    return done;
                }));
            }
            start.countDown();
            int total = 0;
            for (Future<Integer> f : accepted) {
                total += f.get(60, TimeUnit.SECONDS);
            }

            List<StatusChange> changes = history.inner.of(ITEM);
            assertEquals(total, changes.size(), "one record per accepted change");
            assertTrue(total > 0, "some changes were accepted");
            ItemStatus previous = seeded;
            for (int i = 0; i < changes.size(); i++) {
                StatusChange change = changes.get(i);
                assertEquals(previous, change.from(), "change " + i + " does not start where "
                        + (i == 0 ? "the seed" : "change " + (i - 1)) + " ended: " + changes.subList(Math.max(0, i - 2), Math.min(changes.size(), i + 2)));
                assertTrue(change.from().canBecome(change.to()), "change " + i + " is not allowed: " + change);
                previous = change.to();
            }
            assertEquals(previous, catalog.find(ITEM).orElseThrow().status(),
                    "the last recorded status is the one the catalogue holds");
        } finally {
            pool.shutdownNow();
        }
    }
}
