package wardrobe.domain.wear;

import java.util.List;
import java.util.Objects;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.UnknownItem;

/**
 * Use case: record that these items were worn together on a day. What makes an event well-formed (not empty, no id
 * twice) is decided by {@link WearEvent}; this class adds the checks that need the outside world (today, the
 * catalogue) and appends. Every refusal happens before the append, so a refused log leaves the wear log unchanged.
 * The items' statuses are neither checked nor changed (see DECISIONS.md, WR-071).
 */
public final class LogWear {
    private final ItemCatalog catalog;
    private final WearLog log;

    public LogWear(ItemCatalog catalog, WearLog log) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.log = Objects.requireNonNull(log, "log");
    }

    /**
     * The stored event. Throws {@link WearRefused} when {@code on} is after {@code today} or the items do not make a
     * {@link WearEvent}, and {@link UnknownItem} for the first id (in input order) the catalogue lacks.
     */
    public WearEvent log(Day on, List<ItemId> items, Day today) {
        Objects.requireNonNull(on, "on");
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(today, "today");
        if (on.compareTo(today) > 0) {
            throw new WearRefused("cannot log wearing on " + on + ", it is after today " + today);
        }
        WearEvent event;
        try {
            event = new WearEvent(on, items);
        } catch (IllegalArgumentException e) {
            throw new WearRefused(e.getMessage(), e);
        }
        for (ItemId id : event.items()) {
            if (catalog.find(id).isEmpty()) {
                throw new UnknownItem(id);
            }
        }
        log.add(event);
        return event;
    }
}
