package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.UnknownItem;

class ArchiveCatalogTest {

    static Item item(String id, ItemStatus status) {
        return new Item(new ItemId(id), id, ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, status);
    }

    static List<String> ids(List<Item> items) {
        return items.stream().map(i -> i.id().value()).toList();
    }

    static InMemoryItemCatalog abc() {
        return new InMemoryItemCatalog(List.of(
                item("a", ItemStatus.CLEAN), item("b", ItemStatus.IN_WASH), item("c", ItemStatus.ON_TRIP)));
    }

    @Test
    void archivedItemLeavesAllAndFind() {
        InMemoryItemCatalog catalog = abc();
        Item archived = catalog.archive(new ItemId("b"));

        assertEquals(item("b", ItemStatus.IN_WASH), archived);
        assertEquals(List.of("a", "c"), ids(catalog.all()));
        assertEquals(Optional.empty(), catalog.find(new ItemId("b")));
        assertEquals(List.of(archived), catalog.archived());
    }

    @Test
    void restoreBringsItemBackAtTheEndWithItsStatus() {
        InMemoryItemCatalog catalog = abc();
        catalog.archive(new ItemId("a"));
        Item restored = catalog.restore(new ItemId("a"));

        assertEquals(item("a", ItemStatus.CLEAN), restored);
        assertEquals(List.of("b", "c", "a"), ids(catalog.all()));
        assertEquals(Optional.of(restored), catalog.find(new ItemId("a")));
        assertTrue(catalog.archived().isEmpty());
    }

    @Test
    void archivingIsAllowedInAnyStatusAndKeepsIt() {
        InMemoryItemCatalog catalog = abc();
        catalog.archive(new ItemId("c")); // on a trip
        assertEquals(ItemStatus.ON_TRIP, catalog.archived().getFirst().status());
        assertEquals(ItemStatus.ON_TRIP, catalog.restore(new ItemId("c")).status());
    }

    @Test
    void archivedListKeepsArchivingOrder() {
        InMemoryItemCatalog catalog = abc();
        catalog.archive(new ItemId("c"));
        catalog.archive(new ItemId("a"));
        catalog.archive(new ItemId("b"));
        assertEquals(List.of("c", "a", "b"), ids(catalog.archived()));
        assertTrue(catalog.all().isEmpty());
    }

    @Test
    void nothingIsDeleted() {
        InMemoryItemCatalog catalog = abc();
        catalog.archive(new ItemId("a"));
        catalog.archive(new ItemId("c"));
        catalog.restore(new ItemId("a"));
        assertEquals(3, catalog.all().size() + catalog.archived().size());
        assertEquals(List.of("b", "a"), ids(catalog.all()));
        assertEquals(List.of("c"), ids(catalog.archived()));
    }

    @Test
    void archiveOfUnknownOrAlreadyArchivedItemThrows() {
        InMemoryItemCatalog catalog = abc();
        assertEquals(new ItemId("nope"), assertThrows(UnknownItem.class,
                () -> catalog.archive(new ItemId("nope"))).id());
        catalog.archive(new ItemId("a"));
        assertThrows(UnknownItem.class, () -> catalog.archive(new ItemId("a")));
        assertEquals(List.of("b", "c"), ids(catalog.all()));
        assertEquals(List.of("a"), ids(catalog.archived()));
    }

    @Test
    void restoreOfActiveOrUnknownItemThrows() {
        InMemoryItemCatalog catalog = abc();
        assertThrows(UnknownItem.class, () -> catalog.restore(new ItemId("a")));
        assertThrows(UnknownItem.class, () -> catalog.restore(new ItemId("nope")));
        assertEquals(List.of("a", "b", "c"), ids(catalog.all()));
        assertTrue(catalog.archived().isEmpty());
    }

    @Test
    void replaceOfArchivedItemThrows() {
        InMemoryItemCatalog catalog = abc();
        catalog.archive(new ItemId("b"));
        assertThrows(UnknownItem.class, () -> catalog.replace(item("b", ItemStatus.CLEAN)));
        assertEquals(List.of(item("b", ItemStatus.IN_WASH)), catalog.archived());
    }

    @Test
    void seedWithoutArchivingIsUnchanged() {
        InMemoryItemCatalog catalog = new InMemoryItemCatalog();
        assertEquals(InMemoryItemCatalog.SEED, catalog.all());
        assertTrue(catalog.archived().isEmpty());
    }

    @Test
    void readOnlyCatalogueRefusesArchiving() {
        ItemCatalog readOnly = new ItemCatalog() {
            @Override
            public List<Item> all() {
                return List.of();
            }

            @Override
            public Optional<Item> find(ItemId id) {
                return Optional.empty();
            }

            @Override
            public void replace(Item item) {
                throw new UnknownItem(item.id());
            }
        };
        assertEquals("read-only catalogue", assertThrows(UnsupportedOperationException.class,
                () -> readOnly.archive(new ItemId("a"))).getMessage());
        assertThrows(UnsupportedOperationException.class, () -> readOnly.restore(new ItemId("a")));
        assertThrows(UnsupportedOperationException.class, readOnly::archived);
    }
}
