package wardrobe.app.web;

import java.util.List;

/**
 * JSON shape of one collection with its items, as in {@code api/openapi.yaml} (schema {@code Collection});
 * {@link Summary} is the list's shape (schema {@code CollectionSummary}). Both are made from the domain's
 * {@link wardrobe.domain.collection.CollectionView}, so the items are the ones the catalogue still has.
 */
public record CollectionView(String id, String name, List<ItemView> items) {

    /** How many items a summary shows for the 2×2 collage of {@code CollectionCard}. */
    static final int PREVIEW = 4;

    public CollectionView {
        items = List.copyOf(items);
    }

    static CollectionView of(wardrobe.domain.collection.CollectionView view) {
        var collection = view.collection();
        return new CollectionView(collection.id().value(), collection.name(),
                view.items().stream().map(ItemView::of).toList());
    }

    /** A collection in the list: its size and its first {@value #PREVIEW} items. */
    public record Summary(String id, String name, int count, List<ItemView> preview) {
        public Summary {
            preview = List.copyOf(preview);
        }

        static Summary of(wardrobe.domain.collection.CollectionView view) {
            var collection = view.collection();
            var items = view.items();
            return new Summary(collection.id().value(), collection.name(), items.size(),
                    items.stream().limit(PREVIEW).map(ItemView::of).toList());
        }
    }
}
