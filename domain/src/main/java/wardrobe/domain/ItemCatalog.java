package wardrobe.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.UnaryOperator;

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
     * One read-modify-write of the stored item with this id: {@code change} gets the item as it is now and returns
     * the item to store in its place (same id, same position in {@link #all()}); the stored result is returned.
     * Throws {@link UnknownItem} when no item has that id. When {@code change} throws, the exception passes through
     * and the item is unchanged.
     *
     * <p>A catalogue shared between threads must run the whole step under its lock, so a change made in between
     * by another caller is never written over. This default is plain {@link #find} then {@link #replace} — enough
     * for a catalogue used by one thread (test fakes), not atomic.
     */
    default Item update(ItemId id, UnaryOperator<Item> change) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(change, "change");
        Item current = find(id).orElseThrow(() -> new UnknownItem(id));
        Item changed = Objects.requireNonNull(change.apply(current), "changed item");
        if (!changed.id().equals(id)) {
            throw new IllegalArgumentException("an update may not change the id " + id + " to " + changed.id());
        }
        replace(changed);
        return changed;
    }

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
