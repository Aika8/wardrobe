package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.collection.CollectionBook;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.CollectionStore;
import wardrobe.domain.collection.ItemCollection;
import wardrobe.domain.trip.TripMoves;

/**
 * How an archived item looks to the features built on the catalogue (DECISIONS.md WR-107, WR-108), with the real
 * {@link InMemoryItemCatalog} and its seed: collections skip it but keep it, status changes and trips do not know it,
 * and after restore everything is as before.
 */
class ArchiveConsumersTest {

    private static final ItemId SHIRT = new ItemId("white-shirt");
    private static final ItemId TROUSERS = new ItemId("navy-trousers");
    private static final ItemId TEE = new ItemId("striped-tee");
    private static final ItemId SNEAKERS = new ItemId("white-sneakers");

    private final InMemoryItemCatalog catalog = new InMemoryItemCatalog();
    private final CollectionStore store = new MapCollectionStore();
    private final CollectionBook book = new CollectionBook(store, catalog);
    private final ChangeStatus changeStatus = new ChangeStatus(catalog);
    private final TripMoves trips = new TripMoves(catalog, changeStatus);

    /** A one-thread store: insertion-ordered, as the domain's fake is (that one is not visible from {@code app}). */
    private static final class MapCollectionStore implements CollectionStore {
        private final Map<CollectionId, ItemCollection> map = new LinkedHashMap<>();

        @Override
        public List<ItemCollection> all() {
            return List.copyOf(map.values());
        }

        @Override
        public Optional<ItemCollection> find(CollectionId id) {
            return Optional.ofNullable(map.get(id));
        }

        @Override
        public void save(ItemCollection collection) {
            map.put(collection.id(), collection);
        }

        @Override
        public void delete(CollectionId id) {
            map.remove(id);
        }
    }

    private static List<ItemId> ids(List<Item> items) {
        return items.stream().map(Item::id).toList();
    }

    private CollectionId collectionOf(ItemId... items) {
        CollectionId id = book.create("Office").id();
        for (ItemId item : items) {
            book.addItem(id, item);
        }
        return id;
    }

    @Test
    void anArchivedItemIsSkippedByTheViewButKeptInTheStoredCollection() {
        CollectionId id = collectionOf(SHIRT, TROUSERS, SNEAKERS);

        catalog.archive(TROUSERS);

        assertEquals(List.of(SHIRT, SNEAKERS), ids(book.view(id).items()));
        assertEquals(List.of(SHIRT, TROUSERS, SNEAKERS), store.find(id).orElseThrow().items());
    }

    @Test
    void afterRestoreTheItemIsShownAgainInItsOldPlace() {
        CollectionId id = collectionOf(SHIRT, TROUSERS, SNEAKERS);
        catalog.archive(TROUSERS);

        catalog.restore(TROUSERS);

        assertEquals(List.of(SHIRT, TROUSERS, SNEAKERS), ids(book.view(id).items()));
    }

    @Test
    void anArchivedItemCannotBeAddedToACollection() {
        CollectionId id = collectionOf(SHIRT);
        catalog.archive(TROUSERS);

        assertThrows(UnknownItem.class, () -> book.addItem(id, TROUSERS));

        assertEquals(List.of(SHIRT), store.find(id).orElseThrow().items());
    }

    @Test
    void anArchivedItemCanBeRemovedFromACollection() {
        CollectionId id = collectionOf(SHIRT, TROUSERS);
        catalog.archive(TROUSERS);

        ItemCollection changed = book.removeItem(id, TROUSERS);

        assertEquals(List.of(SHIRT), changed.items());
        assertEquals(List.of(SHIRT), store.find(id).orElseThrow().items());
        catalog.restore(TROUSERS);
        assertEquals(List.of(SHIRT), ids(book.view(id).items()));
    }

    @Test
    void anArchivedItemsStatusCannotChangeAndIsKeptThroughRestore() {
        catalog.archive(SHIRT);

        assertThrows(UnknownItem.class, () -> changeStatus.change(SHIRT, ItemStatus.IN_WASH));

        assertEquals(ItemStatus.CLEAN, catalog.restore(SHIRT).status());
        assertEquals(ItemStatus.CLEAN, catalog.find(SHIRT).orElseThrow().status());
    }

    @Test
    void anItemArchivedOnATripBlocksTheWholeComeBackUntilRestored() {
        trips.depart(List.of(SHIRT, TEE));
        catalog.archive(SHIRT);
        Map<ItemId, ItemStatus> returns = new LinkedHashMap<>();
        returns.put(SHIRT, ItemStatus.CLEAN);
        returns.put(TEE, ItemStatus.IN_WASH);

        assertThrows(UnknownItem.class, () -> trips.comeBack(returns));

        assertEquals(ItemStatus.ON_TRIP, catalog.find(TEE).orElseThrow().status());
        assertEquals(ItemStatus.ON_TRIP, catalog.archived().stream()
                .filter(i -> i.id().equals(SHIRT)).findFirst().orElseThrow().status());

        assertEquals(ItemStatus.ON_TRIP, catalog.restore(SHIRT).status());
        List<Item> back = trips.comeBack(returns);

        assertEquals(List.of(SHIRT, TEE), ids(back));
        List<ItemStatus> statuses = new ArrayList<>();
        for (ItemId id : List.of(SHIRT, TEE)) {
            statuses.add(catalog.find(id).orElseThrow().status());
        }
        assertEquals(List.of(ItemStatus.CLEAN, ItemStatus.IN_WASH), statuses);
    }
}
