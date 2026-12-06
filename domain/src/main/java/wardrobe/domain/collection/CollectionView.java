package wardrobe.domain.collection;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.Item;

/**
 * A collection with its items read from the catalogue, in collection order. Ids the catalogue no longer has are
 * left out, so {@code items().size()} always counts real items.
 */
public record CollectionView(ItemCollection collection, List<Item> items) {
    public CollectionView {
        Objects.requireNonNull(collection, "collection");
        items = List.copyOf(items);
    }
}
