package wardrobe.domain.trip;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.UnknownItem;

/**
 * Use case (WR-079): items go on a trip together and come back together — all of them or none. Every item is
 * checked first; only when all can move is each one changed through {@link ChangeStatus}, so the status table
 * ({@link ItemStatus#next()}) and the history stay in their one place.
 *
 * <p>Version 1 is one person on one phone: the check-then-change is <b>not atomic</b> against concurrent requests.
 * A status changed by another request between the check and the change makes {@link ChangeStatus} throw part-way,
 * and the items changed before it stay changed (see {@code DECISIONS.md}, WR-079).
 */
public final class TripMoves {
    private final ItemCatalog catalog;
    private final ChangeStatus changeStatus;

    public TripMoves(ItemCatalog catalog, ChangeStatus changeStatus) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.changeStatus = Objects.requireNonNull(changeStatus, "changeStatus");
    }

    /**
     * Sends every item to {@link ItemStatus#ON_TRIP}, returning them in input order. An empty list or an id twice →
     * {@link IllegalArgumentException}; an unknown id → {@link UnknownItem} (the first in input order); an item whose
     * status cannot become ON_TRIP → {@link TripRefused} naming every such item. In each of these cases nothing moves.
     */
    public List<Item> depart(List<ItemId> ids) {
        Objects.requireNonNull(ids, "ids");
        if (ids.isEmpty()) {
            throw new IllegalArgumentException("no items to take on a trip");
        }
        Set<ItemId> seen = new HashSet<>();
        for (ItemId id : ids) {
            Objects.requireNonNull(id, "id");
            if (!seen.add(id)) {
                throw new IllegalArgumentException("item " + id + " is listed twice");
            }
        }
        List<Item> items = findAll(ids);
        List<String> problems = new ArrayList<>();
        for (Item item : items) {
            if (!item.status().canBecome(ItemStatus.ON_TRIP)) {
                problems.add(item.name() + " is " + item.status() + ": only clean items go on a trip");
            }
        }
        if (!problems.isEmpty()) {
            throw new TripRefused(problems);
        }
        return ids.stream().map(id -> changeStatus.change(id, ItemStatus.ON_TRIP)).toList();
    }

    /**
     * Brings items back from the trip, each to its own target, returning them in the map's iteration order (pass a
     * {@link java.util.LinkedHashMap} to keep input order). An empty map, or a target ON_TRIP itself cannot become
     * (anything but CLEAN or IN_WASH) → {@link IllegalArgumentException}; an unknown id → {@link UnknownItem} (the
     * first in order); an item not ON_TRIP now → {@link TripRefused} naming every such item. In each of these cases
     * nothing moves.
     */
    public List<Item> comeBack(Map<ItemId, ItemStatus> returns) {
        Objects.requireNonNull(returns, "returns");
        if (returns.isEmpty()) {
            throw new IllegalArgumentException("no items to bring back");
        }
        for (Map.Entry<ItemId, ItemStatus> e : returns.entrySet()) {
            Objects.requireNonNull(e.getKey(), "id");
            Objects.requireNonNull(e.getValue(), "target");
            if (!ItemStatus.ON_TRIP.canBecome(e.getValue())) {
                throw new IllegalArgumentException("item " + e.getKey() + " cannot come back from a trip as "
                        + e.getValue() + ": only " + ItemStatus.ON_TRIP.next());
            }
        }
        List<ItemId> ids = List.copyOf(returns.keySet());
        List<Item> items = findAll(ids);
        List<String> problems = new ArrayList<>();
        for (Item item : items) {
            if (item.status() != ItemStatus.ON_TRIP) {
                problems.add(item.name() + " is " + item.status() + ": only items on a trip come back");
            }
        }
        if (!problems.isEmpty()) {
            throw new TripRefused(problems);
        }
        return ids.stream().map(id -> changeStatus.change(id, returns.get(id))).toList();
    }

    private List<Item> findAll(List<ItemId> ids) {
        return ids.stream().map(id -> catalog.find(id).orElseThrow(() -> new UnknownItem(id))).toList();
    }
}
