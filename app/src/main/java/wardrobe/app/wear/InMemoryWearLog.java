package wardrobe.app.wear;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Component;
import wardrobe.domain.wear.WearEvent;
import wardrobe.domain.wear.WearLog;

/**
 * Version 1's wear log: memory only, starts empty (no seed); persistence is out of scope for version 1 (intent 01).
 *
 * <p>Safe for concurrent requests: one lock guards a list, so the order of adds is kept and {@link #all()} returns
 * an immutable snapshot that later adds do not change.
 */
@Component
public class InMemoryWearLog implements WearLog {

    private final Object lock = new Object();
    private final List<WearEvent> events = new ArrayList<>();

    @Override
    public void add(WearEvent event) {
        Objects.requireNonNull(event, "event");
        synchronized (lock) {
            events.add(event);
        }
    }

    @Override
    public List<WearEvent> all() {
        synchronized (lock) {
            return List.copyOf(events);
        }
    }
}
