package wardrobe.domain.suggest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.OutfitCheck;

/**
 * Builds complete outfits from clean items, depth-first in a fixed order, so the same input always gives the same
 * outfits in the same order.
 *
 * <p>Shape: a body (TOP + BOTTOM, or a DRESS), one SHOES, at most one OUTERWEAR, at most one ACCESSORY. Slots are
 * filled body → shoes → outerwear ("none" first unless required) → accessory ("none" first), each in catalogue
 * order. A branch is cut as soon as a new item does not go with one already chosen; a full candidate is kept only when
 * {@link OutfitCheck} finds nothing wrong. Items inside an outfit are in {@link ItemType} order.
 */
public final class OutfitGenerator {

    private final CombinationRule pairs;

    public OutfitGenerator(CombinationRule pairs) {
        this.pairs = Objects.requireNonNull(pairs, "pairs");
    }

    /** Up to {@code request.limit()} outfits; an empty list when nothing goes. The input list is not changed. */
    public List<Outfit> generate(List<Item> items, GenerateRequest request) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(request, "request");
        Optional<Item> anchor = request.anchor().map(id -> items.stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("anchor " + id + " is not among the items")));
        anchor.ifPresent(a -> {
            if (!a.availableForOutfit()) {
                throw new ItemNotClean(a.id(), a.status());
            }
        });
        List<Item> clean = items.stream().filter(Item::availableForOutfit).toList();
        return new Search(clean, anchor.orElse(null), request).run();
    }

    private final class Search {
        private final List<Item> clean;
        private final Item anchor;
        private final GenerateRequest request;
        private final List<Item> chosen = new ArrayList<>();
        private final List<Outfit> found = new ArrayList<>();

        Search(List<Item> clean, Item anchor, GenerateRequest request) {
            this.clean = clean;
            this.anchor = anchor;
            this.request = request;
        }

        List<Outfit> run() {
            for (Item body : clean) {
                if (full()) {
                    break;
                }
                if (body.type() == ItemType.TOP && allowedFor(body, ItemType.TOP)) {
                    withItem(body, () -> {
                        for (Item bottom : slot(ItemType.BOTTOM)) {
                            if (full()) {
                                return;
                            }
                            withItem(bottom, this::shoes);
                        }
                    });
                } else if (body.type() == ItemType.DRESS && allowedFor(body, ItemType.DRESS)) {
                    withItem(body, this::shoes);
                }
            }
            return List.copyOf(found);
        }

        private void shoes() {
            for (Item shoes : slot(ItemType.SHOES)) {
                if (full()) {
                    return;
                }
                withItem(shoes, this::outerwear);
            }
        }

        private void outerwear() {
            if (!request.outerwearRequired() && !anchoredAt(ItemType.OUTERWEAR)) {
                accessory();
            }
            for (Item outer : slot(ItemType.OUTERWEAR)) {
                if (full()) {
                    return;
                }
                withItem(outer, this::accessory);
            }
        }

        private void accessory() {
            if (!anchoredAt(ItemType.ACCESSORY)) {
                keepIfFine();
            }
            for (Item accessory : slot(ItemType.ACCESSORY)) {
                if (full()) {
                    return;
                }
                withItem(accessory, this::keepIfFine);
            }
        }

        private void keepIfFine() {
            if (full()) {
                return;
            }
            List<Item> ordered = new ArrayList<>(chosen);
            ordered.sort(Comparator.comparing(Item::type));
            Outfit outfit = new Outfit(ordered);
            if (OutfitCheck.check(outfit, pairs).isEmpty()) {
                found.add(outfit);
            }
        }

        /** Adds the item when it goes with every item chosen so far, runs the rest, then takes it away again. */
        private void withItem(Item item, Runnable rest) {
            for (Item other : chosen) {
                if (!pairs.judge(other, item).goes()) {
                    return;
                }
            }
            chosen.add(item);
            rest.run();
            chosen.remove(chosen.size() - 1);
        }

        /** Clean items of a type in catalogue order; only the anchor when the anchor holds that slot. */
        private List<Item> slot(ItemType type) {
            if (anchoredAt(type)) {
                return List.of(anchor);
            }
            return clean.stream().filter(item -> item.type() == type).toList();
        }

        /** Whether a TOP or a DRESS may start a body, given where the anchor is. */
        private boolean allowedFor(Item body, ItemType type) {
            if (anchor == null) {
                return true;
            }
            return switch (anchor.type()) {
                case TOP, DRESS -> body == anchor;
                case BOTTOM -> type == ItemType.TOP;
                default -> true;
            };
        }

        private boolean anchoredAt(ItemType type) {
            return anchor != null && anchor.type() == type;
        }

        private boolean full() {
            return found.size() >= request.limit();
        }
    }
}
