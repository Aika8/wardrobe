package wardrobe.domain.card;

import java.util.HashSet;
import java.util.Set;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.Slugs;

/**
 * Adds a confirmed card to the catalogue as a new {@link wardrobe.domain.ItemStatus#CLEAN} item with a fresh,
 * readable id ({@link Slugs}). What makes a card complete is decided only by {@link ConfirmCard}; an incomplete card
 * throws its {@link IncompleteCard} and nothing is added.
 */
public final class AddItem {
    /** Retries after another request took the computed id between computing it and adding the item. */
    static final int RETRIES = 3;

    private final ItemCatalog catalog;

    public AddItem(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    /** The added item; throws {@link IncompleteCard} or, after {@value #RETRIES} retries, {@link DuplicateItem}. */
    public Item add(CardDraft draft, Corrections corrections) {
        String name = corrections.name()
                .or(() -> draft.name().map(String::trim).filter(n -> !n.isEmpty()))
                .orElse(Slugs.FALLBACK);
        Set<String> refused = new HashSet<>();
        for (int attempt = 0; ; attempt++) {
            Set<String> taken = takenIds();
            taken.addAll(refused);
            ItemId id = new ItemId(Slugs.next(name, taken));
            Item item = ConfirmCard.confirm(id, draft, corrections);
            try {
                catalog.add(item);
                return item;
            } catch (DuplicateItem e) {
                if (attempt >= RETRIES) {
                    throw e;
                }
                refused.add(id.value());
            }
        }
    }

    private Set<String> takenIds() {
        Set<String> taken = new HashSet<>();
        catalog.all().forEach(i -> taken.add(i.id().value()));
        catalog.archived().forEach(i -> taken.add(i.id().value()));
        return taken;
    }
}
