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

    /** Removes the collection with this id; nothing happens when there is none. */
    void delete(CollectionId id);
}
