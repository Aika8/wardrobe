package wardrobe.domain.suggest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import wardrobe.domain.Colour;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.rule.AccentRule;

/**
 * Orders outfits that already go (the rules decide that) by the points of {@link RankCriterion}. It never rejects
 * an outfit. An outfit with no items earns no criterion (DECISIONS.md, WR-047).
 */
public final class Ranking {

    private Ranking() {
    }

    /** The outfits with their scores, highest score first; outfits of equal score keep their input order. */
    public static List<Ranked> rank(List<Outfit> outfits) {
        List<Ranked> ranked = new ArrayList<>(outfits.stream().map(Ranking::score).toList());
        ranked.sort(Comparator.comparingInt(Ranked::score).reversed()); // List.sort is stable
        return List.copyOf(ranked);
    }

    /** One outfit's score, one line per criterion in enum order. */
    public static Ranked score(Outfit outfit) {
        List<Item> items = outfit.items();
        List<ScoreLine> lines = new ArrayList<>();
        for (RankCriterion criterion : RankCriterion.values()) {
            lines.add(items.isEmpty()
                    ? ScoreLine.of(criterion, false, "no items")
                    : switch (criterion) {
                        case SAME_FORMALITY -> sameFormality(items);
                        case AT_MOST_ONE_ACCENT -> atMostOneAccent(items);
                        case COMMON_SEASON -> commonSeason(items);
                        case ONE_STATEMENT_PATTERN -> oneStatementPattern(items);
                    });
        }
        return new Ranked(outfit, lines.stream().mapToInt(ScoreLine::points).sum(), lines);
    }

    private static ScoreLine sameFormality(List<Item> items) {
        List<Formality> levels = items.stream()
                .filter(item -> item.type() != ItemType.ACCESSORY)
                .map(Item::formality)
                .toList();
        RankCriterion c = RankCriterion.SAME_FORMALITY;
        if (levels.isEmpty()) {
            return ScoreLine.of(c, false, "only accessories");
        }
        Formality min = levels.stream().min(Comparator.naturalOrder()).orElseThrow();
        Formality max = levels.stream().max(Comparator.naturalOrder()).orElseThrow();
        return min == max
                ? ScoreLine.of(c, true, "all are " + min)
                : ScoreLine.of(c, false, "formality ranges from " + min + " to " + max);
    }

    private static ScoreLine atMostOneAccent(List<Item> items) {
        RankCriterion c = RankCriterion.AT_MOST_ONE_ACCENT;
        List<String> unknown = items.stream()
                .filter(item -> item.colour() == Colour.UNKNOWN)
                .map(item -> item.id().value())
                .toList();
        if (!unknown.isEmpty()) {
            return ScoreLine.of(c, false, "the colour of " + String.join(", ", unknown) + " is not known");
        }
        List<Colour> accents = AccentRule.accents(items);
        if (accents.isEmpty()) {
            return ScoreLine.of(c, true, "all colours are neutral");
        }
        String words = accents.stream().map(Ranking::word).collect(Collectors.joining(", "));
        return accents.size() == 1
                ? ScoreLine.of(c, true, "one accent colour: " + words)
                : ScoreLine.of(c, false, accents.size() + " accent colours: " + words);
    }

    private static ScoreLine commonSeason(List<Item> items) {
        Set<Season> shared = EnumSet.allOf(Season.class);
        for (Item item : items) {
            shared.retainAll(item.seasons());
        }
        RankCriterion c = RankCriterion.COMMON_SEASON;
        return shared.isEmpty()
                ? ScoreLine.of(c, false, "no season is shared by every item")
                : ScoreLine.of(c, true, "every item is worn in " + shared.stream().map(Ranking::word)
                        .collect(Collectors.joining(", ")));
    }

    private static ScoreLine oneStatementPattern(List<Item> items) {
        RankCriterion c = RankCriterion.ONE_STATEMENT_PATTERN;
        List<String> unknown = items.stream()
                .filter(item -> item.pattern() == Pattern.UNKNOWN)
                .map(item -> item.id().value())
                .toList();
        if (!unknown.isEmpty()) {
            return ScoreLine.of(c, false, "the pattern of " + String.join(", ", unknown) + " is not known");
        }
        List<Item> patterned = items.stream().filter(item -> item.pattern() != Pattern.PLAIN).toList();
        if (patterned.size() == 1) {
            Item one = patterned.get(0);
            return ScoreLine.of(c, true, "one patterned item: " + one.id().value() + " (" + word(one.pattern()) + ")");
        }
        return patterned.isEmpty()
                ? ScoreLine.of(c, false, "all items are plain")
                : ScoreLine.of(c, false, patterned.size() + " patterned items: " + patterned.stream()
                        .map(item -> item.id().value()).collect(Collectors.joining(", ")));
    }

    private static String word(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
