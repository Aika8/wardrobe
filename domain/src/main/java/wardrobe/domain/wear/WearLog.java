package wardrobe.domain.wear;

import java.util.List;

/** Port: what was worn when (ADR-0002). */
public interface WearLog {
    void add(WearEvent event);

    /** Every event, in the order added; a snapshot that later adds do not change. */
    List<WearEvent> all();
}
