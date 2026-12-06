package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.collection.CollectionCatalog.item;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.UnknownItem;

class CollectionBookTest {
    private final FakeCollectionStore store = new FakeCollectionStore();
    private final CollectionCatalog catalog = new CollectionCatalog(
            item("shirt", ItemStatus.CLEAN), item("skirt", ItemStatus.IN_WASH),
            item("coat", ItemStatus.IN_REPAIR), item("boots", ItemStatus.ON_TRIP));
    private final CollectionBook book = new CollectionBook(store, catalog);

    private static ItemId id(String value) {
        return new ItemId(value);
    }

    private static List<ItemId> ids(String... values) {
        return Arrays.stream(values).map(ItemId::new).toList();
    }

    private static List<ItemId> idsOf(CollectionView view) {
        return view.items().stream().map(Item::id).toList();
    }

    private ItemCollection stored(CollectionId id) {
        return store.find(id).orElseThrow();
    }

    @Test
    void createMakesAnEmptyCollectionWithASlugId() {
        var office = book.create("  Офис ");

        assertEquals(new CollectionId("ofis"), office.id());
        assertEquals("Офис", office.name());
        assertTrue(office.items().isEmpty());
        assertEquals(List.of(office), store.all());
    }

    @Test
    void createTakesTheNextFreeSlugWhenTheIdIsTaken() {
        book.create("Офис");
        var second = book.create("Офис!");

        assertEquals(new CollectionId("ofis-2"), second.id());
    }

    @Test
    void createRefusesANameAnotherCollectionHasIgnoringCase() {
        var office = book.create("Офис");

        var e = assertThrows(DuplicateCollectionName.class, () -> book.create(" ОФИС "));
        assertEquals(office.id(), e.holder());
        assertEquals(1, store.all().size());
    }

    @Test
    void createRefusesABadName() {
        assertThrows(IllegalArgumentException.class, () -> book.create(" "));
        assertThrows(IllegalArgumentException.class, () -> book.create("x".repeat(41)));
        assertTrue(store.all().isEmpty());
    }

    @Test
    void renameKeepsTheIdAndItems() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("shirt"));

        var renamed = book.rename(office.id(), " Работа ");

        assertEquals(office.id(), renamed.id());
        assertEquals("Работа", renamed.name());
        assertEquals(ids("shirt"), renamed.items());
        assertEquals(renamed, stored(office.id()));
    }

    @Test
    void renameRefusesTheNameOfAnotherCollection() {
        book.create("Офис");
        var trip = book.create("Поездка");

        assertThrows(DuplicateCollectionName.class, () -> book.rename(trip.id(), "офис"));
        assertEquals(trip, stored(trip.id()));
    }

    @Test
    void renameToItsOwnNameInAnotherCaseIsAllowed() {
        var office = book.create("Офис");
        assertEquals("ОФИС", book.rename(office.id(), "ОФИС").name());
    }

    @Test
    void addItemAppendsInTheOrderAdded() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("skirt"));
        book.addItem(office.id(), id("shirt"));

        assertEquals(ids("skirt", "shirt"), stored(office.id()).items());
    }

    @Test
    void addingAnItemAlreadyThereChangesNothing() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("shirt"));
        int saves = store.saves;

        var same = book.addItem(office.id(), id("shirt"));

        assertEquals(ids("shirt"), same.items());
        assertEquals(saves, store.saves);
    }

    @Test
    void addItemRefusesAnItemTheCatalogueDoesNotHave() {
        var office = book.create("Офис");

        var e = assertThrows(UnknownItem.class, () -> book.addItem(office.id(), id("ghost")));
        assertEquals(id("ghost"), e.id());
        assertTrue(stored(office.id()).items().isEmpty());
    }

    @Test
    void itemsOfAnyStatusMayBeInACollection() {
        var office = book.create("Офис");
        for (String item : List.of("shirt", "skirt", "coat", "boots")) {
            book.addItem(office.id(), id(item));
        }

        assertEquals(List.of(ItemStatus.CLEAN, ItemStatus.IN_WASH, ItemStatus.IN_REPAIR, ItemStatus.ON_TRIP),
                book.view(office.id()).items().stream().map(Item::status).toList());
    }

    @Test
    void anItemMayBeInManyCollections() {
        var office = book.create("Офис");
        var trip = book.create("Поездка");
        book.addItem(office.id(), id("shirt"));
        book.addItem(trip.id(), id("shirt"));

        assertEquals(ids("shirt"), idsOf(book.view(office.id())));
        assertEquals(ids("shirt"), idsOf(book.view(trip.id())));
    }

    @Test
    void thereIsNoLimitOnCollectionsOrItems() {
        var big = new CollectionCatalog(IntStream.range(0, 300)
                .mapToObj(n -> item("i" + n, ItemStatus.CLEAN)).toArray(Item[]::new));
        var many = new CollectionBook(store, big);
        IntStream.range(0, 200).forEach(n -> many.create("Подборка " + n));
        var first = store.all().get(0);
        IntStream.range(0, 300).forEach(n -> many.addItem(first.id(), id("i" + n)));

        assertEquals(200, store.all().size());
        assertEquals(300, many.view(first.id()).items().size());
    }

    @Test
    void removeItemKeepsTheOrderOfTheRest() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("shirt"));
        book.addItem(office.id(), id("skirt"));
        book.addItem(office.id(), id("coat"));

        var left = book.removeItem(office.id(), id("skirt"));

        assertEquals(ids("shirt", "coat"), left.items());
        assertEquals(left, stored(office.id()));
    }

    @Test
    void removingAnItemNotThereChangesNothing() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("shirt"));
        int saves = store.saves;

        var same = book.removeItem(office.id(), id("coat"));

        assertEquals(ids("shirt"), same.items());
        assertEquals(saves, store.saves);
    }

    @Test
    void deleteRemovesTheCollectionButNotItsItems() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("shirt"));

        book.delete(office.id());

        assertTrue(store.all().isEmpty());
        assertTrue(catalog.find(id("shirt")).isPresent());
    }

    @Test
    void viewResolvesItemsInCollectionOrderSkippingOnesTheCatalogueNoLongerHas() {
        var office = book.create("Офис");
        book.addItem(office.id(), id("coat"));
        book.addItem(office.id(), id("shirt"));
        book.addItem(office.id(), id("skirt"));
        catalog.remove("shirt");

        var view = book.view(office.id());

        assertEquals(ids("coat", "skirt"), idsOf(view));
        assertEquals(3, view.collection().items().size());
    }

    @Test
    void anUnknownCollectionIsRefusedEverywhere() {
        var ghost = new CollectionId("ghost");

        assertThrows(UnknownCollection.class, () -> book.rename(ghost, "Имя"));
        assertThrows(UnknownCollection.class, () -> book.addItem(ghost, id("shirt")));
        assertThrows(UnknownCollection.class, () -> book.removeItem(ghost, id("shirt")));
        assertThrows(UnknownCollection.class, () -> book.delete(ghost));
        var e = assertThrows(UnknownCollection.class, () -> book.view(ghost));
        assertEquals(ghost, e.id());
        assertEquals(0, store.saves);
        assertEquals(0, store.deletes);
        assertEquals(Optional.empty(), store.find(ghost));
    }
}
