package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemId;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.ItemCollection;

/**
 * Adding and removing items of one collection at once, or while it is renamed: no change is lost. The seed
 * collection «Лето» holds {@code striped-tee} and {@code green-dress}.
 */
class CollectionItemsConcurrencyTest {

    private static final int ROUNDS = 500;
    private static final ItemId SHIRT = new ItemId("white-shirt");
    private static final ItemId JEANS = new ItemId("blue-jeans");
    private static final ItemId TEE = new ItemId("striped-tee");
    private static final ItemId DRESS = new ItemId("green-dress");

    @Test
    void twoAddsOfDifferentItemsKeepBoth() throws Exception {
        race((book, id) -> List.of(() -> book.addItem(id, SHIRT), () -> book.addItem(id, JEANS)),
                (store, id) -> {
                    var items = store.find(id).orElseThrow().items();
                    return items.size() == 4 && items.containsAll(List.of(TEE, DRESS, SHIRT, JEANS));
                });
    }

    @Test
    void anAddRacingARemoveKeepsTheAddAndTheRemove() throws Exception {
        race((book, id) -> List.of(() -> book.addItem(id, SHIRT), () -> book.removeItem(id, TEE)),
                (store, id) -> {
                    var items = store.find(id).orElseThrow().items();
                    return items.size() == 2 && items.containsAll(List.of(DRESS, SHIRT));
                });
    }

    @Test
    void anAddRacingARenameKeepsTheItemAndTheNewName() throws Exception {
        race((book, id) -> List.of(() -> book.addItem(id, SHIRT), () -> book.rename(id, "Отпуск")),
                (store, id) -> {
                    var collection = store.find(id).orElseThrow();
                    return collection.name().equals("Отпуск") && collection.items().contains(SHIRT);
                });
    }

    /** Two calls of one round on the seed collection «Лето» of a fresh book. */
    private interface Round {
        List<Callable<ItemCollection>> calls(CollectionBook book, CollectionId summer);
    }

    /** What the store must hold after both calls of a round. */
    private interface Outcome {
        boolean holds(InMemoryCollectionStore store, CollectionId summer);
    }

    private static void race(Round round, Outcome outcome) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int r = 0; r < ROUNDS; r++) {
                InMemoryCollectionStore store = new InMemoryCollectionStore();
                CollectionBook book = new CollectionBook(store, new InMemoryItemCatalog());
                CollectionId summer = store.all().stream()
                        .filter(c -> c.name().equals("Лето"))
                        .findFirst().orElseThrow().id();
                CountDownLatch start = new CountDownLatch(1);
                List<Future<ItemCollection>> futures = round.calls(book, summer).stream()
                        .map(call -> pool.submit(started(call, start)))
                        .toList();
                start.countDown();
                for (var future : futures) {
                    future.get(10, TimeUnit.SECONDS);
                }
                assertEquals(true, outcome.holds(store, summer),
                        "round " + r + ": " + store.find(summer).orElseThrow());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static Callable<ItemCollection> started(Callable<ItemCollection> call, CountDownLatch start) {
        return () -> {
            start.await();
            return call.call();
        };
    }
}
