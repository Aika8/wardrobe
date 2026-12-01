package wardrobe.app.history;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import wardrobe.domain.ItemId;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;

/**
 * Version 1's status history: memory only, starts empty. Seed items have no history, so their "since" stays unknown
 * rather than guessed (intent 01, invariant 5); persistence is out of scope for version 1.
 *
 * <p>Safe for concurrent requests: one lock guards a list, so the order of records is kept and {@link #all()} and
 * {@link #of(ItemId)} return immutable snapshots that later records do not change.
 */
@Component
public class InMemoryStatusHistory implements StatusHistory {

    private final Object lock = new Object();
    private final List<StatusChange> changes = new ArrayList<>();

    @Override
    public void record(StatusChange change) {
        Objects.requireNonNull(change, "change");
        synchronized (lock) {
            changes.add(change);
        }
    }

    @Override
    public List<StatusChange> all() {
        synchronized (lock) {
            return List.copyOf(changes);
        }
    }

    @Override
    public List<StatusChange> of(ItemId id) {
        Objects.requireNonNull(id, "id");
        synchronized (lock) {
            return changes.stream().filter(c -> c.item().equals(id)).toList();
        }
    }
}
