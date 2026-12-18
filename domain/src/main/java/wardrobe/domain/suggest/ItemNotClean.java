package wardrobe.domain.suggest;

import java.util.Objects;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;

/** An outfit was asked to be built around an item that is not clean (intent 01, invariant 1); REST maps it to 409. */
public final class ItemNotClean extends RuntimeException {

    private final ItemId id;
    private final ItemStatus status;

    public ItemNotClean(ItemId id, ItemStatus status) {
        super("item " + id + " is " + status + ", only a CLEAN item can be worn");
        this.id = id;
        this.status = status;
    }

    /**
     * The message a person reads: the item's name and where it is, in words, never its id or an enum name — e.g.
     * {@code Sky blue cotton shirt is in the wash; outfits are built only from clean items}.
     */
    public ItemNotClean(ItemId id, String name, ItemStatus status) {
        super(Objects.requireNonNull(name, "name") + " is " + where(Objects.requireNonNull(status, "status"))
                + "; outfits are built only from clean items");
        this.id = id;
        this.status = status;
    }

    /** The same words as {@code OutfitProblem.NotClean#message()} (see DECISIONS.md, AUTO-20261207-3). */
    private static String where(ItemStatus status) {
        return switch (status) {
            case IN_WASH -> "in the wash";
            case IN_REPAIR -> "in repair";
            case ON_TRIP -> "away on a trip";
            case CLEAN -> "not available"; // never thrown for a clean item
        };
    }

    public ItemId id() {
        return id;
    }

    public ItemStatus status() {
        return status;
    }
}
