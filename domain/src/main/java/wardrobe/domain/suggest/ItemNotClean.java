package wardrobe.domain.suggest;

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

    public ItemId id() {
        return id;
    }

    public ItemStatus status() {
        return status;
    }
}
