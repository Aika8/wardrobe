package wardrobe.domain;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;

/**
 * Use case: move one item to another status. Whether the change is allowed is decided by
 * {@link Item#withStatus(ItemStatus)} (the table in {@link ItemStatus#next()}); this class only finds the item and
 * stores the result in one atomic step of the catalogue ({@link ItemCatalog#update}), then records the change in
 * the {@link StatusHistory}, so an illegal change leaves the catalogue and the history as they were.
 */
public final class ChangeStatus {
    /** History for the constructor without one: records nothing. */
    private static final StatusHistory NO_HISTORY = new StatusHistory() {
        @Override
        public void record(StatusChange change) {
        }

        @Override
        public List<StatusChange> all() {
            return List.of();
        }
    };

    private final ItemCatalog catalog;
    private final StatusHistory history;
    private final Supplier<Day> today;

    /** Changes statuses without recording them. */
    public ChangeStatus(ItemCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.history = NO_HISTORY;
        this.today = () -> {
            throw new IllegalStateException("no history, no day needed");
        };
    }

    /** Changes statuses and records each successful change on the day {@code today} gives at that moment. */
    public ChangeStatus(ItemCatalog catalog, StatusHistory history, Supplier<Day> today) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.history = Objects.requireNonNull(history, "history");
        this.today = Objects.requireNonNull(today, "today");
    }

    /**
     * The item in its new status, already stored and recorded. Throws {@link UnknownItem} for an id the catalogue
     * lacks and {@link IllegalStatusChange} for a change the status table does not allow; then nothing is recorded.
     */
    public Item change(ItemId id, ItemStatus target) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(target, "target");
        ItemStatus[] from = new ItemStatus[1];
        Item changed = catalog.update(id, current -> {
            from[0] = current.status();
            return current.withStatus(target);
        });
        if (history != NO_HISTORY) {
            history.record(new StatusChange(id, from[0], changed.status(), today.get()));
        }
        return changed;
    }
}
