package wardrobe.domain.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.collection.CollectionCatalog.item;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;

/**
 * AUTO-20261210-7: a collection deleted between the list's read of the store and the building of its entries must not
 * turn the whole list into {@link UnknownCollection} (GET /collections has no 404).
 */
class CollectionBookListRaceTest {
    private static final ItemCollection OFFICE =
            new ItemCollection(new CollectionId("ofis"), "Офис", List.of(new ItemId("shirt")));
    private static final ItemCollection SUMMER =
            new ItemCollection(new CollectionId("leto"), "Лето", List.of(new ItemId("skirt"), new ItemId("gone")));

    /** {@code all()} still lists «Лето», but {@code find} no longer has it: it was deleted between the two reads. */
    private static final class DeletedBetweenReadsStore implements CollectionStore {
        @Override
        public List<ItemCollection> all() {
            return List.of(OFFICE, SUMMER);
        }

        @Override
        public Optional<ItemCollection> find(CollectionId id) {
            return OFFICE.id().equals(id) ? Optional.of(OFFICE) : Optional.empty();
        }

        @Override
        public void save(ItemCollection collection) {
            throw new UnsupportedOperationException("the list must not write");
        }

        @Override
        public void delete(CollectionId id) {
            throw new UnsupportedOperationException("the list must not write");
        }
    }

    private final CollectionBook book = new CollectionBook(new DeletedBetweenReadsStore(),
            new CollectionCatalog(item("shirt", ItemStatus.CLEAN), item("skirt", ItemStatus.IN_WASH)));

    @Test
    void listsEveryCollectionOfTheSnapshotWithoutThrowing() {
        var views = book.all();

        assertEquals(List.of(OFFICE, SUMMER), views.stream().map(CollectionView::collection).toList());
        assertEquals(List.of(new ItemId("shirt")), idsOf(views.get(0)));
        assertEquals(List.of(new ItemId("skirt")), idsOf(views.get(1)), "ids the catalogue lacks are skipped");
    }

    @Test
    void theStubReallyDisagrees() {
        assertThrows(UnknownCollection.class, () -> book.view(SUMMER.id()));
    }

    private static List<ItemId> idsOf(CollectionView view) {
        return view.items().stream().map(Item::id).toList();
    }
}
