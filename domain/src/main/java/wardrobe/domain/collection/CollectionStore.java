package wardrobe.domain.collection;

import java.util.List;
import java.util.Optional;

/** Port: where the collections are kept. */
public interface CollectionStore {
    /** All collections, in a stable order. */
    List<ItemCollection> all();

    /** The collection with this id, or empty when there is none. */
    Optional<ItemCollection> find(CollectionId id);

    /** Inserts {@code collection}, or replaces the stored one with the same id. */
    void save(ItemCollection collection);

    /**
     * Adds a new {@code collection} at the end, only when nothing stored has its name (ignoring case,
     * {@link ItemCollection#nameKey}) or its id. Throws {@link DuplicateCollectionName} when the name is taken (this
     * wins when both are); returns {@code false} when only the id is taken. Either way the store is unchanged.
     *
     * <p>The default checks and then {@link #save}s, so it is atomic only for one caller at a time (enough for
     * one-thread fakes); a store used by concurrent requests overrides it to check and add under one lock.
     */
    default boolean insert(ItemCollection collection) {
        String key = ItemCollection.nameKey(collection.name());
        boolean idTaken = false;
        for (var other : all()) {
            if (ItemCollection.nameKey(other.name()).equals(key)) {
                throw new DuplicateCollectionName(collection.name(), other.id());
            }
            idTaken |= other.id().equals(collection.id());
        }
        if (idTaken) {
            return false;
        }
        save(collection);
        return true;
    }

    /**
     * Gives the stored collection with this id the name {@code name} (its id and items stay), only when no other
     * stored collection has that name ignoring case ({@link ItemCollection#nameKey}); its own name in another case is
     * allowed. Returns the renamed collection, or empty when nothing has this id. Throws
     * {@link DuplicateCollectionName} when another collection has the name; then the store is unchanged.
     *
     * <p>The default finds, checks and then {@link #save}s, so like {@link #insert} it is atomic only for one caller
     * at a time; a store used by concurrent requests overrides it to do all of it under the lock of {@link #insert}.
     */
    default Optional<ItemCollection> rename(CollectionId id, String name) {
        var found = find(id);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        String key = ItemCollection.nameKey(name);
        for (var other : all()) {
            if (!other.id().equals(id) && ItemCollection.nameKey(other.name()).equals(key)) {
                throw new DuplicateCollectionName(name, other.id());
            }
        }
        var renamed = found.get().renamed(name);
        if (!renamed.equals(found.get())) {
            save(renamed);
        }
        return Optional.of(renamed);
    }

    /** Removes the collection with this id; nothing happens when there is none. */
    void delete(CollectionId id);
}
