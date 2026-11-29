package wardrobe.domain.history;

import java.util.List;
import wardrobe.domain.ItemId;

/** Port: every status change of every item (ADR-0002). */
public interface StatusHistory {
    void record(StatusChange change);

    /** Every change, in the order recorded; a snapshot that later records do not change. */
    List<StatusChange> all();

    /** The changes of one item, in the order recorded. */
    default List<StatusChange> of(ItemId id) {
        return all().stream().filter(c -> c.item().equals(id)).toList();
    }
}
