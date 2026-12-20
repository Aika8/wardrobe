package wardrobe.domain.collection;

import java.util.HashSet;
import java.util.List;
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

    /**
     * The collection under a new name; its id stays. Renaming to its own name in another case is allowed. The name
     * check and the replace are one step of the store ({@link CollectionStore#rename}): when another create or rename
     * took the name first this throws {@link DuplicateCollectionName}.
     */
    public ItemCollection rename(CollectionId id, String name) {
        get(id);
        String trimmed = ItemCollection.checkedName(name);
        return store.rename(id, trimmed).orElseThrow(() -> new UnknownCollection(id));
    }

    /**
     * Adds an item of the catalogue at the end; throws {@link UnknownItem} when the catalogue has no such item. The
     * add is one step of the store ({@link CollectionStore#update}), so a racing add, remove or rename is kept, and a
     * collection deleted before that step stays deleted ({@link UnknownCollection}).
     */
    public ItemCollection addItem(CollectionId id, ItemId item) {
        get(id);
        if (catalog.find(item).isEmpty()) {
            throw new UnknownItem(item);
        }
        return store.update(id, c -> c.with(item)).orElseThrow(() -> new UnknownCollection(id));
    }

    /**
     * Removes an item; nothing changes when it is not there. Like {@link #addItem}, one step of the store
     * ({@link CollectionStore#update}).
     */
    public ItemCollection removeItem(CollectionId id, ItemId item) {
        return store.update(id, c -> c.without(item)).orElseThrow(() -> new UnknownCollection(id));
    }

    public void delete(CollectionId id) {
        get(id);
        store.delete(id);
    }

    /**
     * Every collection with its items, in the store's order, each built like {@link #view(ItemCollection)} from one
     * {@link CollectionStore#all()} snapshot. It does not read the store again per collection, so a collection
     * deleted while the list is built is still listed as the snapshot had it, and the list never throws
     * {@link UnknownCollection}.
     */
    public List<CollectionView> all() {
        return store.all().stream().map(this::view).toList();
    }

    /** The collection with its items from the catalogue, skipping ids the catalogue no longer has. */
    public CollectionView view(CollectionId id) {
        return view(get(id));
    }

    /**
     * This collection — e.g. the one a change returned — with its items from the catalogue, skipping ids the
     * catalogue no longer has. It does not read the store again, so a collection deleted after the change is still
     * shown as the change left it.
     */
    public CollectionView view(ItemCollection collection) {
        Objects.requireNonNull(collection, "collection");
        var items = collection.items().stream()
                .map(catalog::find)
                .flatMap(Optional::stream)
                .toList();
        return new CollectionView(collection, items);
    }

    private ItemCollection get(CollectionId id) {
        return store.find(id).orElseThrow(() -> new UnknownCollection(id));
    }
}
