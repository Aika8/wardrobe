package wardrobe.domain;

/** The catalogue already has an item with this id, active or archived; nothing was added. */
public final class DuplicateItem extends RuntimeException {
    private final ItemId id;

    public DuplicateItem(ItemId id) {
        super("item " + id + " already exists");
        this.id = id;
    }

    public ItemId id() {
        return id;
    }
}
