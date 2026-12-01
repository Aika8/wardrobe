package wardrobe.domain.buy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.OutfitCheck;

/**
 * What a candidate would open (WR-080): the pairs it makes with clean owned items and the number of basic outfits it
 * would take part in. Only clean owned items take part (intent 01, invariant 1). This class decides nothing itself:
 * a pair or an outfit counts only when {@link OutfitCheck} finds no problem with the given rule.
 *
 * <p>Basic outfits are {TOP, BOTTOM, SHOES} and {DRESS, SHOES}. For OUTERWEAR and ACCESSORY {@link #outfits} is empty
 * (not part of a basic outfit in version 1, DECISIONS.md). Outfits are counted one at a time, never all held in memory
 * (invariant 9), so the count is exact; {@code OutfitGenerator} is not used, as it caps its output (DECISIONS.md).
 *
 * @param pairs          clean owned items that go with the candidate, with the rule's reason, in catalogue order
 * @param outfits        the number of distinct basic outfits with the candidate; empty for a type in none of them
 * @param outfitExamples the first {@value #EXAMPLES} of those outfits, items in slot order
 */
public record Opens(List<Pair> pairs, OptionalInt outfits, List<List<Item>> outfitExamples) {

    /** How many outfits are shown as examples. */
    public static final int EXAMPLES = 3;

    /** The basic outfits, slots in this order; outfits are enumerated shape by shape, in this order. */
    static final List<List<ItemType>> BASIC = List.of(
            List.of(ItemType.TOP, ItemType.BOTTOM, ItemType.SHOES),
            List.of(ItemType.DRESS, ItemType.SHOES));

    /** An owned item the candidate goes with, and why (the rule's verdict reason). */
    public record Pair(Item item, String reason) {
        public Pair {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(reason, "reason");
        }
    }

    public Opens {
        Objects.requireNonNull(outfits, "outfits");
        pairs = List.copyOf(pairs);
        outfitExamples = outfitExamples.stream().map(List::copyOf).toList();
    }

    /** What {@code candidate} would open among {@code owned} (catalogue order), judged by {@code rule}. */
    public static Opens with(Candidate candidate, List<Item> owned, CombinationRule rule) {
        Objects.requireNonNull(candidate, "candidate");
        Objects.requireNonNull(owned, "owned");
        Objects.requireNonNull(rule, "rule");
        Item cand = candidate.asItem();
        List<Item> clean = owned.stream().filter(Item::availableForOutfit).toList();

        List<Pair> pairs = new ArrayList<>();
        for (Item item : clean) {
            if (OutfitCheck.check(new Outfit(List.of(cand, item)), rule).isEmpty()) {
                pairs.add(new Pair(item, rule.judge(cand, item).reason()));
            }
        }

        List<List<ItemType>> shapes = BASIC.stream().filter(shape -> shape.contains(cand.type())).toList();
        if (shapes.isEmpty()) {
            return new Opens(pairs, OptionalInt.empty(), List.of());
        }
        Counter counter = new Counter(rule);
        for (List<ItemType> shape : shapes) {
            List<List<Item>> choices = new ArrayList<>();
            for (ItemType slot : shape) {
                choices.add(slot == cand.type()
                        ? List.of(cand)
                        : clean.stream().filter(item -> item.type() == slot).toList());
            }
            counter.walk(choices, new ArrayList<>());
        }
        return new Opens(pairs, OptionalInt.of(Math.toIntExact(counter.count)), counter.examples);
    }

    /** Walks the slots in nested loops (catalogue order inside each slot), keeping only a count and a few examples. */
    private static final class Counter {
        private final CombinationRule rule;
        private long count;
        private final List<List<Item>> examples = new ArrayList<>();

        Counter(CombinationRule rule) {
            this.rule = rule;
        }

        void walk(List<List<Item>> choices, List<Item> picked) {
            if (picked.size() == choices.size()) {
                if (OutfitCheck.check(new Outfit(picked), rule).isEmpty()) {
                    count++;
                    if (examples.size() < EXAMPLES) {
                        examples.add(List.copyOf(picked));
                    }
                }
                return;
            }
            for (Item item : choices.get(picked.size())) {
                picked.add(item);
                walk(choices, picked);
                picked.remove(picked.size() - 1);
            }
        }
    }
}
