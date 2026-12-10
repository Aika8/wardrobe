package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.IllegalStatusChange;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.card.Corrections;
import wardrobe.domain.card.EditCard;

/** One item, many writers: a status change and a card edit never write over each other. */
class AtomicUpdateTest {

    private static final ItemId ID = new ItemId("shirt");

    private static InMemoryItemCatalog oneItem() {
        return new InMemoryItemCatalog(List.of(new Item(ID, "Shirt", ItemType.TOP, Colour.WHITE, Pattern.PLAIN,
                Fabric.COTTON, Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN)));
    }

    @Test
    void aStatusChangeDuringAnEditIsNotWrittenOver() throws Exception {
        InMemoryItemCatalog catalog = oneItem();
        ChangeStatus status = new ChangeStatus(catalog);
        CountDownLatch insideEdit = new CountDownLatch(1);
        ExecutorService other = Executors.newSingleThreadExecutor();
        try {
            AtomicReference<Future<Item>> washing = new AtomicReference<>();
            catalog.update(ID, current -> {
                // Another caller moves the item to the wash while this edit holds what it read.
                washing.set(other.submit(() -> {
                    insideEdit.countDown();
                    return status.change(ID, ItemStatus.IN_WASH);
                }));
                await(insideEdit);
                pause(100); // gives the other caller every chance to write in between
                return new Item(ID, current.name(), current.type(), Colour.GREY, current.pattern(),
                        current.fabric(), current.seasons(), current.formality(), current.status());
            });
            washing.get().get(5, TimeUnit.SECONDS);
        } finally {
            other.shutdownNow();
        }

        Item stored = catalog.find(ID).orElseThrow();
        assertEquals(Colour.GREY, stored.colour(), "the edit's colour was lost");
        assertEquals(ItemStatus.IN_WASH, stored.status(), "the status change was lost");
    }

    @Test
    void manyStatusChangesAndEditsInterleavedLoseNothing() throws Exception {
        InMemoryItemCatalog catalog = oneItem();
        ChangeStatus status = new ChangeStatus(catalog);
        EditCard edit = new EditCard(catalog);
        Colour[] colours = Arrays.stream(Colour.values())
                .filter(c -> c != Colour.UNKNOWN).toArray(Colour[]::new);
        int rounds = 2_000;
        int editors = 3;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(1 + editors);
        try {
            List<Future<?>> work = new ArrayList<>();
            // The only status writer: CLEAN -> IN_WASH -> CLEAN ... ; a status written over by an edit makes the
            // next step an illegal change (CLEAN -> CLEAN or IN_WASH -> IN_WASH), and the check below sees it.
            work.add(pool.submit(() -> {
                await(start);
                ItemStatus expected = ItemStatus.CLEAN;
                for (int i = 0; i < rounds; i++) {
                    ItemStatus target = expected == ItemStatus.CLEAN ? ItemStatus.IN_WASH : ItemStatus.CLEAN;
                    Item changed = status.change(ID, target);
                    assertEquals(target, changed.status());
                    expected = target;
                }
                return null;
            }));
            // Editors change the colour; each edit must be stored with the colour it asked for.
            for (int e = 0; e < editors; e++) {
                int offset = e;
                work.add(pool.submit(() -> {
                    await(start);
                    for (int i = 0; i < rounds; i++) {
                        Colour colour = colours[(i + offset) % colours.length];
                        Item edited = edit.edit(ID, Corrections.none().withColour(colour));
                        assertEquals(colour, edited.colour());
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : work) {
                f.get(60, TimeUnit.SECONDS); // rethrows a lost-status IllegalStatusChange or a failed assertion
            }
        } finally {
            pool.shutdownNow();
        }

        // 2 000 toggles from CLEAN end on CLEAN.
        assertEquals(ItemStatus.CLEAN, catalog.find(ID).orElseThrow().status());
    }

    @Test
    void aColourFixIsNotWrittenOverByAStatusChange() throws Exception {
        InMemoryItemCatalog catalog = oneItem();
        ChangeStatus status = new ChangeStatus(catalog);
        EditCard edit = new EditCard(catalog);
        Colour[] colours = Arrays.stream(Colour.values())
                .filter(c -> c != Colour.UNKNOWN).toArray(Colour[]::new);
        int rounds = 2_000;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            List<Future<?>> work = new ArrayList<>();
            // The only colour writer: after each of its edits, the stored colour stays its own until its next edit.
            work.add(pool.submit(() -> {
                await(start);
                Colour last = Colour.WHITE;
                for (int i = 0; i < rounds; i++) {
                    assertEquals(last, catalog.find(ID).orElseThrow().colour(), "a colour fix was lost");
                    last = colours[i % colours.length];
                    edit.edit(ID, Corrections.none().withColour(last));
                }
                return null;
            }));
            // Two status writers racing each other; an illegal move between them is expected and ignored.
            for (int s = 0; s < 2; s++) {
                work.add(pool.submit(() -> {
                    await(start);
                    for (int i = 0; i < rounds; i++) {
                        try {
                            status.change(ID, i % 2 == 0 ? ItemStatus.IN_WASH : ItemStatus.CLEAN);
                        } catch (IllegalStatusChange expected) {
                            // the other status writer got there first
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : work) {
                f.get(60, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void updateStoresTheResultInPlace() {
        InMemoryItemCatalog catalog = new InMemoryItemCatalog(List.of(
                ArchiveCatalogTest.item("a", ItemStatus.CLEAN), ArchiveCatalogTest.item("shirt", ItemStatus.CLEAN),
                ArchiveCatalogTest.item("c", ItemStatus.CLEAN)));

        Item washed = catalog.update(ID, current -> current.withStatus(ItemStatus.IN_WASH));

        assertEquals(ItemStatus.IN_WASH, washed.status());
        assertEquals(Optional.of(washed), catalog.find(ID));
        assertEquals(List.of("a", "shirt", "c"), ArchiveCatalogTest.ids(catalog.all()));
    }

    @Test
    void aChangeThatThrowsLeavesTheItemUnchanged() {
        InMemoryItemCatalog catalog = oneItem();
        Item before = catalog.find(ID).orElseThrow();

        assertThrows(IllegalStateException.class, () -> catalog.update(ID, current -> {
            throw new IllegalStateException("no");
        }));

        assertSame(before, catalog.find(ID).orElseThrow());
    }

    @Test
    void anUnknownOrArchivedIdThrowsUnknownItemWithoutCallingTheChange() {
        InMemoryItemCatalog catalog = oneItem();
        boolean[] called = {false};

        assertThrows(UnknownItem.class, () -> catalog.update(new ItemId("nope"), current -> {
            called[0] = true;
            return current;
        }));
        catalog.archive(ID);
        assertThrows(UnknownItem.class, () -> catalog.update(ID, current -> {
            called[0] = true;
            return current;
        }));

        assertFalse(called[0]);
        assertTrue(catalog.all().isEmpty());
    }

    @Test
    void aChangeMayNotSwapTheId() {
        InMemoryItemCatalog catalog = oneItem();
        Item before = catalog.find(ID).orElseThrow();

        assertThrows(IllegalArgumentException.class,
                () -> catalog.update(ID, current -> ArchiveCatalogTest.item("other", ItemStatus.CLEAN)));

        assertSame(before, catalog.find(ID).orElseThrow());
        assertEquals(List.of("shirt"), ArchiveCatalogTest.ids(catalog.all()));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(5, TimeUnit.SECONDS), "timed out");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
