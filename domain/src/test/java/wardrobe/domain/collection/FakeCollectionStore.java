package wardrobe.domain.collection;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** An in-memory list behind the port, in insertion order; counts the writes. */
final class FakeCollectionStore implements CollectionStore {
    private final List<ItemCollection> collections = new ArrayList<>();
    int saves;
    int deletes;

    @Override
    public List<ItemCollection> all() {
        return List.copyOf(collections);
    }

    @Override
    public Optional<ItemCollection> find(CollectionId id) {
        return collections.stream().filter(c -> c.id().equals(id)).findFirst();
    }

    @Override
    public void save(ItemCollection collection) {
        saves++;
        for (int i = 0; i < collections.size(); i++) {
            if (collections.get(i).id().equals(collection.id())) {
                collections.set(i, collection);
                return;
            }
        }
        collections.add(collection);
    }

    @Override
    public void delete(CollectionId id) {
        deletes++;
        collections.removeIf(c -> c.id().equals(id));
    }
}
