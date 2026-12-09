package wardrobe.domain;

import java.util.List;
import java.util.Optional;

/** Port: where the items are kept (ADR-0002). Version 1 has one in-memory adapter in {@code app}. */
public interface ItemCatalog {
    /** All items, in a stable order. */
    List<Item> all();

    /** The item with this id, or empty when the catalogue has none. */
    Optional<Item> find(ItemId id);

    /**
     * Puts {@code item} in place of the stored item with the same id, keeping its position in {@link #all()}.
     * Throws {@link UnknownItem} when no item has that id; the catalogue is then unchanged.
     */
    void replace(Item item);

    /**
     * Adds {@code item} at the end of {@link #all()}. Throws {@link DuplicateItem} when an item with its id is
     * already there, active or archived; the catalogue is then unchanged. A catalogue that cannot change throws
     * {@link UnsupportedOperationException}.
     */
    default void add(Item item) {
        throw new UnsupportedOperationException("read-only catalogue");
    }

    /**
     * Moves the active item with this id to the archive, keeping its status: it leaves {@link #all()} and
     * {@link #find(ItemId)} but is never deleted. Allowed in any status. Throws {@link UnknownItem} when no active
     * item has that id. A catalogue that cannot change throws {@link UnsupportedOperationException}.
     */
    default Item archive(ItemId id) {
        throw new UnsupportedOperationException("read-only catalogue");
    }

    /**
     * Brings the archived item with this id back to the end of {@link #all()}, with the status it had. Throws
     * {@link UnknownItem} when no archived item has that id. A catalogue that cannot change throws
     * {@link UnsupportedOperationException}.
     */
    default Item restore(ItemId id) {
        throw new UnsupportedOperationException("read-only catalogue");
    }

    /** Archived items, in the order they were archived. */
    default List<Item> archived() {
        throw new UnsupportedOperationException("read-only catalogue");
    }
}
