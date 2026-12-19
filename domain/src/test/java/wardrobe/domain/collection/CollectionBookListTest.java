package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.collection.CollectionCatalog.item;

import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;

class CollectionBookListTest {
    private final FakeCollectionStore store = new FakeCollectionStore();
    private final CollectionCatalog catalog = new CollectionCatalog(
            item("shirt", ItemStatus.CLEAN), item("skirt", ItemStatus.IN_WASH));
    private final CollectionBook book = new CollectionBook(store, catalog);

    private static List<String> names(List<CollectionView> views) {
        return views.stream().map(v -> v.collection().name()).toList();
    }

    @Test
    void allIsEmptyWithoutCollections() {
        assertTrue(book.all().isEmpty());
    }

    @Test
    void allListsEveryCollectionInTheStoresOrder() {
        book.create("Офис");
        book.create("Дача");
        book.create("Вечер");

        assertEquals(List.of("Офис", "Дача", "Вечер"), names(book.all()));
        assertEquals(store.all(), book.all().stream().map(CollectionView::collection).toList());
    }

    @Test
    void allGivesEachCollectionTheViewItsOwnViewGives() {
        var office = book.create("Офис").id();
        var empty = book.create("Пусто").id();
        book.addItem(office, new ItemId("skirt"));
        book.addItem(office, new ItemId("shirt"));

        assertEquals(List.of(book.view(office), book.view(empty)), book.all());
        assertEquals(List.of(new ItemId("skirt"), new ItemId("shirt")),
                book.all().get(0).items().stream().map(Item::id).toList());
    }

    @Test
    void allSkipsItemsTheCatalogueNoLongerHas() {
        var office = ItemCollection.empty(new CollectionId("ofis"), "Офис")
                .with(new ItemId("gone")).with(new ItemId("shirt"));
        store.save(office);

        var views = book.all();

        assertEquals(1, views.size());
        assertEquals(office, views.get(0).collection());
        assertEquals(List.of(new ItemId("shirt")), views.get(0).items().stream().map(Item::id).toList());
    }

    @Test
    void allLeavesOutADeletedCollection() {
        var office = book.create("Офис").id();
        book.create("Дача");
        book.delete(office);

        assertEquals(List.of("Дача"), names(book.all()));
    }
}
