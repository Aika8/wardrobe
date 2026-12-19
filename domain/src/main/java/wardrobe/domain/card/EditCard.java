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
        return catalog.update(id, current -> stored(current,
                ConfirmCard.confirm(id, CardDraft.of(current), corrections)));
    }

    /**
     * A full replacement of the card (WR-122, {@code PUT /items/{id}/card}): the corrections are confirmed over an
     * empty draft, not over the stored card, so a field they leave unknown (an {@code UNKNOWN} colour included) is
     * refused by {@link ConfirmCard} with {@link IncompleteCard} and the catalogue is unchanged. Status and cut are
     * kept exactly as in {@link #edit}. Throws {@link UnknownItem} for an id the catalogue lacks.
     */
    public Item replace(ItemId id, Corrections corrections) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(corrections, "corrections");
        return catalog.update(id, current -> stored(current,
                ConfirmCard.confirm(id, CardDraft.unknown(), corrections)));
    }

    /** The confirmed card with the stored item's id, status and (while the type stays) cut. */
    private static Item stored(Item current, Item confirmed) {
        return new Item(current.id(), confirmed.name(), confirmed.type(), confirmed.colour(), confirmed.pattern(),
                confirmed.fabric(), confirmed.seasons(), confirmed.formality(), current.status(),
                current.cut().keptFor(confirmed.type()));
    }
}
