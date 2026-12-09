package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import wardrobe.app.web.CollectionsController;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.DuplicateCollectionName;
import wardrobe.domain.collection.ItemCollection;

/** Many creates at once: none is written over, and a name taken in another case is refused, never doubled. */
class CollectionStoreConcurrencyTest {

    private static final int THREADS = 8;
    private static final int CREATES = 50;
    /** Non-letters only: every name below has the slug {@code dacha}, so the ids collide, the names do not. */
    private static final String MARKS = "!?.,";

    /** «Дача» plus five marks spelling {@code n} in base 4: distinct names (ignoring case too), one slug. */
    private static String name(int n) {
        StringBuilder name = new StringBuilder("Дача ");
        for (int digit = 0; digit < 5; digit++) {
            name.append(MARKS.charAt(n % 4));
            n /= 4;
        }
        return name.toString();
    }

    @Test
    void concurrentCreatesOfDistinctNamesWithOneSlugAreAllKept() throws Exception {
        InMemoryCollectionStore store = new InMemoryCollectionStore();
        int seeded = store.all().size();
        CollectionBook book = new CollectionBook(store, new InMemoryItemCatalog());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<List<ItemCollection>>> results = new ArrayList<>();
            for (int t = 0; t < THREADS; t++) {
                int thread = t;
                results.add(pool.submit(() -> {
                    start.await();
                    List<ItemCollection> created = new ArrayList<>();
                    for (int i = 0; i < CREATES; i++) {
                        created.add(book.create(name(thread * CREATES + i)));
                    }
                    return created;
                }));
            }
            start.countDown();
            Set<String> ids = new HashSet<>();
            for (var result : results) {
                for (var created : result.get(30, TimeUnit.SECONDS)) {
                    assertTrue(ids.add(created.id().value()), "id given twice: " + created.id());
                    assertEquals(created, store.find(created.id()).orElseThrow(), "written over: " + created.id());
                }
            }
            assertEquals(THREADS * CREATES, ids.size());
            assertEquals(seeded + THREADS * CREATES, store.all().size());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void concurrentCreatesOfOneNameInTwoCasesGiveOneCreatedAndOneDuplicate() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 200; round++) {
                InMemoryCollectionStore store = new InMemoryCollectionStore();
                int seeded = store.all().size();
                CollectionsController controller =
                        new CollectionsController(new CollectionBook(store, new InMemoryItemCatalog()), store);
                CountDownLatch start = new CountDownLatch(1);
                Future<Object> upper = pool.submit(create(controller, "Дача", start));
                Future<Object> lower = pool.submit(create(controller, "дача", start));
                start.countDown();
                List<Object> outcomes = List.of(upper.get(10, TimeUnit.SECONDS), lower.get(10, TimeUnit.SECONDS));

                assertEquals(1, outcomes.stream().filter(HttpStatus.CREATED::equals).count(), "round " + round);
                assertEquals(1, outcomes.stream().filter(DuplicateCollectionName.class::isInstance).count(),
                        "round " + round);
                assertEquals(seeded + 1, store.all().size(), "round " + round);
                assertFalse(store.all().stream().map(ItemCollection::id).distinct().count() < store.all().size());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    /** The HTTP status of a create, or the exception its handler would map (409 for a taken name). */
    private static Callable<Object> create(CollectionsController controller, String name, CountDownLatch start) {
        return () -> {
            start.await();
            try {
                return HttpStatus.valueOf(controller.create(new CollectionsController.CreateRequest(name))
                        .getStatusCode().value());
            } catch (DuplicateCollectionName e) {
                return e;
            }
        };
    }
}
