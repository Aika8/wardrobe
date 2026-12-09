package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/** WR-116: the in-memory catalogue adds at the end, refuses a taken id and loses nothing under concurrent adds. */
class AddCatalogTest {

    private static Item item(String id) {
        return new Item(new ItemId(id), id, ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN);
    }

    private static List<String> ids(List<Item> items) {
        return items.stream().map(i -> i.id().value()).toList();
    }

    private static InMemoryItemCatalog ab() {
        return new InMemoryItemCatalog(List.of(item("a"), item("b")));
    }

    @Test
    void anItemIsAddedAtTheEnd() {
        InMemoryItemCatalog catalog = ab();

        catalog.add(item("c"));

        assertEquals(List.of("a", "b", "c"), ids(catalog.all()));
        assertEquals(item("c"), catalog.find(new ItemId("c")).orElseThrow());
    }

    @Test
    void anActiveIdIsRefused() {
        InMemoryItemCatalog catalog = ab();

        DuplicateItem e = assertThrows(DuplicateItem.class, () -> catalog.add(item("a")));

        assertEquals(new ItemId("a"), e.id());
        assertEquals(List.of("a", "b"), ids(catalog.all()));
    }

    @Test
    void anArchivedIdIsRefused() {
        InMemoryItemCatalog catalog = ab();
        catalog.archive(new ItemId("b"));

        assertThrows(DuplicateItem.class, () -> catalog.add(item("b")));

        assertEquals(List.of("a"), ids(catalog.all()));
        assertEquals(List.of("b"), ids(catalog.archived()));
    }

    @Test
    void concurrentAddsLoseNothing() throws Exception {
        InMemoryItemCatalog catalog = new InMemoryItemCatalog(List.of());
        int threads = 8;
        int perThread = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int t = 0; t < threads; t++) {
                int thread = t;
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        catalog.add(item("t" + thread + "-" + i));
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        List<String> all = ids(catalog.all());
        assertEquals(threads * perThread, all.size());
        assertEquals(threads * perThread, new HashSet<>(all).size());
    }
}
