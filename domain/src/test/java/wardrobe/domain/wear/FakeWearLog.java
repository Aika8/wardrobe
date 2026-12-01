package wardrobe.domain.wear;

import java.util.ArrayList;
import java.util.List;

/** A plain list behind the port, for use-case tests. */
final class FakeWearLog implements WearLog {
    private final List<WearEvent> events = new ArrayList<>();

    @Override
    public void add(WearEvent event) {
        events.add(event);
    }

    @Override
    public List<WearEvent> all() {
        return List.copyOf(events);
    }
}
