package wardrobe.domain.card;

import java.util.Objects;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;

/**
 * Use case: fix the card fields of a stored item (a wrong colour, a better name) without archiving and re-adding
 * it. Completeness is decided by {@link ConfirmCard} alone, exactly as for a new card. An edit is not a status
 * change: the item keeps its id (even when the name changes) and its status, and the status table does not apply.
 * The card has no cut (ADR-0005): the item keeps its cut while it fits the type and loses it when the type changes.
 */
public final class EditCard {
    private final ItemCatalog catalog;

    public EditCard(ItemCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /**
     * The edited item, already stored. Throws {@link UnknownItem} for an id the catalogue lacks and
     * {@link IncompleteCard} when the corrections would leave a field unknown; the catalogue is then unchanged.
     */
    public Item edit(ItemId id, Corrections corrections) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(corrections, "corrections");
        // One atomic step of the catalogue: the status and the cut kept are the ones stored at the moment of writing.
        return catalog.update(id, current -> {
            Item confirmed = ConfirmCard.confirm(id, CardDraft.of(current), corrections);
            return new Item(id, confirmed.name(), confirmed.type(), confirmed.colour(), confirmed.pattern(),
                    confirmed.fabric(), confirmed.seasons(), confirmed.formality(), current.status(),
                    current.cut().keptFor(confirmed.type()));
        });
    }
}
