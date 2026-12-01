package wardrobe.domain;

import java.util.ArrayList;
import java.util.List;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;

/** A plain list behind the history port, for use-case tests. */
final class FakeStatusHistory implements StatusHistory {
    private final List<StatusChange> changes = new ArrayList<>();

    @Override
    public void record(StatusChange change) {
        changes.add(change);
    }

    @Override
    public List<StatusChange> all() {
        return List.copyOf(changes);
    }
}
