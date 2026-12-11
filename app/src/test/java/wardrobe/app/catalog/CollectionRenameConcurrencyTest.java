package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.DuplicateCollectionName;
import wardrobe.domain.collection.ItemCollection;

/** A rename racing a create or another rename to one name (ignoring case): one wins, the other is refused. */
class CollectionRenameConcurrencyTest {

    private static final int ROUNDS = 500;
    private static final String KEY = "дача";

    @Test
    void renameRacingCreateOfOneNameInAnotherCaseLeavesOneCollectionWithIt() throws Exception {
        race((book, ids) -> List.of(
                () -> book.rename(ids.get(0), "Дача"),
                () -> book.create("дача")));
    }

    @Test
    void twoRenamesToOneNameLeaveOneCollectionWithIt() throws Exception {
        race((book, ids) -> List.of(
                () -> book.rename(ids.get(0), "Дача"),
                () -> book.rename(ids.get(1), "Дача")));
    }

    /** Two calls of one round, given a fresh book and the ids of its seed collections. */
    private interface Round {
        List<Callable<ItemCollection>> calls(CollectionBook book, List<CollectionId> seedIds);
    }

    private static void race(Round round) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int r = 0; r < ROUNDS; r++) {
                InMemoryCollectionStore store = new InMemoryCollectionStore();
                CollectionBook book = new CollectionBook(store, new InMemoryItemCatalog());
                List<CollectionId> seedIds = store.all().stream().map(ItemCollection::id).toList();
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Object>> futures = round.calls(book, seedIds).stream()
                        .map(call -> pool.submit(started(call, start)))
                        .toList();
                start.countDown();
                List<Object> outcomes = List.of(
                        futures.get(0).get(10, TimeUnit.SECONDS), futures.get(1).get(10, TimeUnit.SECONDS));

                assertEquals(1, outcomes.stream().filter(ItemCollection.class::isInstance).count(),
                        "round " + r + ": " + outcomes);
                assertEquals(1, outcomes.stream().filter(DuplicateCollectionName.class::isInstance).count(),
                        "round " + r + ": " + outcomes);
                assertEquals(1, store.all().stream()
                                .filter(c -> c.name().toLowerCase(Locale.ROOT).equals(KEY))
                                .count(),
                        "round " + r + ": " + store.all());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    /** The call's result, or the {@link DuplicateCollectionName} it threw (409 over HTTP). */
    private static Callable<Object> started(Callable<ItemCollection> call, CountDownLatch start) {
        return () -> {
            start.await();
            try {
                return call.call();
            } catch (DuplicateCollectionName e) {
                return e;
            }
        };
    }
}
