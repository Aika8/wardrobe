package wardrobe.domain.collection;

import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.Slugs;
import wardrobe.domain.UnknownItem;

/**
 * Use case: Aika's collections («подборки») — create, rename, add and remove items, delete, view. Names are unique
 * ignoring case; adding an item already there or removing one that is not changes nothing.
 */
public final class CollectionBook {
    private final CollectionStore store;
    private final ItemCatalog catalog;

    public CollectionBook(CollectionStore store, ItemCatalog catalog) {
        this.store = Objects.requireNonNull(store, "store");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /**
     * A new empty collection; its id is the slug of the name ({@link Slugs}), unique among the stored ids. The name
     * check and the insert are one step of the store ({@link CollectionStore#insert}): when another create took the
     * name first this throws {@link DuplicateCollectionName}; when it took only the computed id, the id is computed
     * again without it. Each retry follows another collection's insert, so the loop ends.
     */
    public ItemCollection create(String name) {
        String trimmed = ItemCollection.checkedName(name);
        Set<String> refused = new HashSet<>();
        while (true) {
            var taken = store.all().stream().map(c -> c.id().value()).collect(Collectors.toSet());
            taken.addAll(refused);
            var collection = ItemCollection.empty(new CollectionId(Slugs.next(trimmed, taken)), trimmed);
            if (store.insert(collection)) {
                return collection;
            }
            refused.add(collection.id().value());
        }
    }

    /** The collection under a new name; its id stays. Renaming to its own name in another case is allowed. */
    public ItemCollection rename(CollectionId id, String name) {
        var collection = get(id);
        String trimmed = ItemCollection.checkedName(name);
        refuseTakenName(trimmed, id);
        var renamed = collection.renamed(trimmed);
        if (!renamed.equals(collection)) {
            store.save(renamed);
        }
        return renamed;
    }

    /** Adds an item of the catalogue at the end; throws {@link UnknownItem} when the catalogue has no such item. */
    public ItemCollection addItem(CollectionId id, ItemId item) {
        var collection = get(id);
        if (catalog.find(item).isEmpty()) {
            throw new UnknownItem(item);
        }
        var added = collection.with(item);
        if (added != collection) {
            store.save(added);
        }
        return added;
    }

    /** Removes an item; nothing changes when it is not there. */
    public ItemCollection removeItem(CollectionId id, ItemId item) {
        var collection = get(id);
        var removed = collection.without(item);
        if (removed != collection) {
            store.save(removed);
        }
        return removed;
    }

    public void delete(CollectionId id) {
        get(id);
        store.delete(id);
    }

    /** The collection with its items from the catalogue, skipping ids the catalogue no longer has. */
    public CollectionView view(CollectionId id) {
        var collection = get(id);
        var items = collection.items().stream()
                .map(catalog::find)
                .flatMap(Optional::stream)
                .toList();
        return new CollectionView(collection, items);
    }

    private ItemCollection get(CollectionId id) {
        return store.find(id).orElseThrow(() -> new UnknownCollection(id));
    }

    private void refuseTakenName(String name, CollectionId self) {
        String key = ItemCollection.nameKey(name);
        for (var other : store.all()) {
            if (!other.id().equals(self) && ItemCollection.nameKey(other.name()).equals(key)) {
                throw new DuplicateCollectionName(name, other.id());
            }
        }
    }
}
