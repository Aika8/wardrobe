package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemId;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.UnknownCollection;

/**
 * Deleting the seed collection «Лето» while other threads add and remove its items: once {@code delete} returns,
 * the collection is never seen again — no racing add or remove brings it back — and every add or remove either
 * succeeds before the delete or throws {@link UnknownCollection}.
 */
class CollectionDeleteRaceTest {

    private static final int ROUNDS = 500;
    private static final int EDITORS = 3;
    private static final int CALLS_PER_EDITOR = 20;
    private static final ItemId SHIRT = new ItemId("white-shirt");
    private static final ItemId JEANS = new ItemId("blue-jeans");
    private static final ItemId TEE = new ItemId("striped-tee");

    @Test
    void aDeletedCollectionStaysDeletedWhileItsItemsAreAddedAndRemoved() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(EDITORS + 1);
        try {
            for (int r = 0; r < ROUNDS; r++) {
                round(pool, r);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void round(ExecutorService pool, int r) throws Exception {
        InMemoryCollectionStore store = new InMemoryCollectionStore();
        CollectionBook book = new CollectionBook(store, new InMemoryItemCatalog());
        CollectionId summer = store.all().stream()
                .filter(c -> c.name().equals("Лето"))
                .findFirst().orElseThrow().id();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch editorsDone = new CountDownLatch(EDITORS);
        AtomicBoolean deleted = new AtomicBoolean(false);

        List<Future<?>> futures = new ArrayList<>();
        for (int e = 0; e < EDITORS; e++) {
            int editor = e;
            futures.add(pool.submit(started(start, () -> {
                try {
                    edit(book, summer, editor, deleted, r);
                } finally {
                    editorsDone.countDown();
                }
                return null;
            })));
        }
        futures.add(pool.submit(started(start, () -> {
            book.delete(summer);
            deleted.set(true);
            do {
                assertTrue(store.find(summer).isEmpty(), "round " + r + ": the deleted collection came back");
            } while (!editorsDone.await(0, TimeUnit.MILLISECONDS));
            return null;
        })));

        start.countDown();
        for (var future : futures) {
            future.get(10, TimeUnit.SECONDS);
        }
        assertTrue(store.find(summer).isEmpty(), "round " + r + ": the deleted collection came back");
        assertTrue(store.all().stream().noneMatch(c -> c.id().equals(summer)),
                "round " + r + ": the deleted collection is listed");
    }

    /**
     * Adds and removes items of the collection. A call begun after the delete returned throws
     * {@link UnknownCollection}; so does every call after one that threw it. Any other failure fails the test.
     */
    private static void edit(CollectionBook book, CollectionId summer, int editor, AtomicBoolean deleted, int r) {
        boolean gone = false;
        for (int i = 0; i < CALLS_PER_EDITOR; i++) {
            boolean beganAfterDelete = deleted.get();
            boolean succeeded;
            try {
                switch ((editor + i) % 4) {
                    case 0 -> book.addItem(summer, SHIRT);
                    case 1 -> book.removeItem(summer, SHIRT);
                    case 2 -> book.addItem(summer, JEANS);
                    default -> book.removeItem(summer, TEE);
                }
                succeeded = true;
            } catch (UnknownCollection expected) {
                succeeded = false;
            }
            assertEquals(false, succeeded && beganAfterDelete,
                    "round " + r + ", editor " + editor + ", call " + i + ": succeeded after the delete returned");
            assertEquals(false, succeeded && gone,
                    "round " + r + ", editor " + editor + ", call " + i + ": succeeded after the collection was gone");
            gone = gone || !succeeded;
        }
    }

    private static Callable<Object> started(CountDownLatch start, Callable<Object> call) {
        return () -> {
            start.await();
            return call.call();
        };
    }
}
