package wardrobe.app.catalog;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import wardrobe.domain.ItemId;
import wardrobe.domain.Slugs;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.CollectionStore;
import wardrobe.domain.collection.ItemCollection;

/**
 * Version 1's collections («подборки»): in memory, seeded with three invented collections over the default seed
 * items of {@link InMemoryItemCatalog} (no real brands). Replaced by real storage together with the catalogue — that
 * is an ADR, not a quiet change.
 *
 * <p>Safe for concurrent requests like {@link InMemoryItemCatalog}: one lock guards an insertion-ordered map, so the
 * seed order and then creation order are kept (a rename keeps the place) and {@link #all()} returns a snapshot.
 * {@link #insert} checks and adds, {@link #rename} finds, checks and replaces, and {@link #update} finds, changes and
 * replaces, under that lock (the lock is reentrant, so the port's defaults run inside it).
 *
 * <p>Not a component: {@code CollectionConfig} creates it.
 */
public class InMemoryCollectionStore implements CollectionStore {

    /** The seed: name → item ids, in this order. Ids are made from the names by {@link Slugs}, as a create would. */
    static final Map<String, List<String>> SEED = seed();

    private final Object lock = new Object();
    private final Map<CollectionId, ItemCollection> collections = new LinkedHashMap<>();

    /** A store holding the three seed collections. */
    public InMemoryCollectionStore() {
        Set<String> taken = new HashSet<>();
        for (var entry : SEED.entrySet()) {
            String id = Slugs.next(entry.getKey(), taken);
            taken.add(id);
            var items = entry.getValue().stream().map(ItemId::new).toList();
            var collection = new ItemCollection(new CollectionId(id), entry.getKey(), items);
            collections.put(collection.id(), collection);
        }
    }

    @Override
    public List<ItemCollection> all() {
        synchronized (lock) {
            return List.copyOf(collections.values());
        }
    }

    @Override
    public Optional<ItemCollection> find(CollectionId id) {
        synchronized (lock) {
            return Optional.ofNullable(collections.get(id));
        }
    }

    @Override
    public void save(ItemCollection collection) {
        synchronized (lock) {
            collections.put(collection.id(), collection);
        }
    }

    /** The name and id checks and the add happen under the one lock, so two concurrent creates cannot both pass. */
    @Override
    public boolean insert(ItemCollection collection) {
        synchronized (lock) {
            return CollectionStore.super.insert(collection);
        }
    }

    /** The find, the name check and the replace happen under the one lock, so a racing create or rename cannot pass. */
    @Override
    public Optional<ItemCollection> rename(CollectionId id, String name) {
        synchronized (lock) {
            return CollectionStore.super.rename(id, name);
        }
    }

    /**
     * The find, the change and the replace happen under the one lock, so a racing add, remove or rename is kept and a
     * racing {@link #delete} (same lock) is never undone by a replace.
     */
    @Override
    public Optional<ItemCollection> update(CollectionId id, UnaryOperator<ItemCollection> change) {
        synchronized (lock) {
            return CollectionStore.super.update(id, change);
        }
    }

    @Override
    public void delete(CollectionId id) {
        synchronized (lock) {
            collections.remove(id);
        }
    }

    private static Map<String, List<String>> seed() {
        Map<String, List<String>> seed = new LinkedHashMap<>();
        seed.put("Офис", List.of("white-shirt", "navy-trousers", "beige-coat"));
        seed.put("Выходные", List.of("blue-jeans", "striped-tee", "white-sneakers"));
        seed.put("Лето", List.of("striped-tee", "green-dress"));
        return Collections.unmodifiableMap(seed);
    }
}
