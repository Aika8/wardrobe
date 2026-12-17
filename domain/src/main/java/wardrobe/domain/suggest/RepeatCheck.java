package wardrobe.domain.suggest;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.suggest.RepeatVerdict.Code;
import wardrobe.domain.wear.WearEvent;

/**
 * Says whether a candidate outfit repeats one worn in the last {@code windowDays} days. Outfits are compared as sets
 * of non-accessory item ids: the same scarf with other clothes is not a repeat, and order does not matter. A wear
 * counts when {@code 0 ≤ wear.on().daysUntil(today) < windowDays}; future wears are ignored. Item status is not
 * judged here.
 */
public final class RepeatCheck {

    private RepeatCheck() {
    }

    public static RepeatVerdict judge(Outfit candidate, RepeatContext ctx) {
        Objects.requireNonNull(candidate, "candidate");
        Objects.requireNonNull(ctx, "ctx");
        Set<ItemId> wanted = clothes(candidate.items());
        if (wanted.isEmpty()) {
            return fresh("only accessories, nothing to repeat");
        }
        if (ctx.windowDays() == 0) {
            return fresh("repeat check is off (window of 0 days)");
        }
        Map<ItemId, ItemType> types = new HashMap<>();
        for (Item item : ctx.catalogue()) {
            types.put(item.id(), item.type());
        }
        WearEvent newest = null;
        boolean anyInWindow = false;
        for (WearEvent wear : ctx.wears()) {
            long ago = wear.on().daysUntil(ctx.today());
            if (ago < 0 || ago >= ctx.windowDays()) {
                continue;
            }
            anyInWindow = true;
            if (worn(wear, types).equals(wanted) && (newest == null || wear.on().compareTo(newest.on()) > 0)) {
                newest = wear;
            }
        }
        if (newest == null) {
            return fresh(anyInWindow
                    ? "not worn together in the last " + days(ctx.windowDays())
                    : "nothing worn in the last " + days(ctx.windowDays()));
        }
        long ago = newest.on().daysUntil(ctx.today());
        return new RepeatVerdict(false, Code.REPEATS_OUTFIT, List.copyOf(wanted),
                "worn together on " + newest.on() + ", " + (ago == 0 ? "today" : days(ago) + " ago"));
    }

    /**
     * The non-accessory item ids, in order: the one definition of «the same clothes» (repeats here, accessory-only
     * twins in {@link Suggest}).
     */
    static Set<ItemId> clothes(List<Item> items) {
        Set<ItemId> ids = new LinkedHashSet<>();
        for (Item item : items) {
            if (item.type() != ItemType.ACCESSORY) {
                ids.add(item.id());
            }
        }
        return ids;
    }

    /** The wear's non-accessory ids found in the catalogue; unknown ids are ignored. */
    private static Set<ItemId> worn(WearEvent wear, Map<ItemId, ItemType> types) {
        Set<ItemId> ids = new LinkedHashSet<>();
        for (ItemId id : wear.items()) {
            ItemType type = types.get(id);
            if (type != null && type != ItemType.ACCESSORY) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static String days(long n) {
        return n + (n == 1 ? " day" : " days");
    }

    private static RepeatVerdict fresh(String reason) {
        return new RepeatVerdict(true, Code.FRESH, List.of(), reason);
    }
}
