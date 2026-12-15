package wardrobe.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * A status change the table in {@link ItemStatus#next()} does not allow (intent 01, invariant 2). The message says
 * what is possible instead, read from that same table: staying in the same status is "already", any other refused
 * change lists where the item can go from its current status, in the enum's order.
 */
public final class IllegalStatusChange extends RuntimeException {
    public IllegalStatusChange(ItemId id, ItemStatus from, ItemStatus to) {
        super(message(id, from, to));
    }

    private static String message(ItemId id, ItemStatus from, ItemStatus to) {
        if (from == to) {
            return "item " + id + " is already " + from;
        }
        return "item " + id + " cannot go from " + from + " to " + to
                + "; from " + from + " it can go to " + names(from.next());
    }

    /** "A", "A or B", "A, B or C" — the set is an EnumSet, so iteration is the enum's order. */
    private static String names(Iterable<ItemStatus> statuses) {
        List<String> names = new ArrayList<>();
        for (ItemStatus s : statuses) {
            names.add(s.name());
        }
        int last = names.size() - 1;
        if (last <= 0) {
            return String.join("", names);
        }
        return String.join(", ", names.subList(0, last)) + " or " + names.get(last);
    }
}
