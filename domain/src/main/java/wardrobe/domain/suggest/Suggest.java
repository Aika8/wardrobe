package wardrobe.domain.suggest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.match.Combination;
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.occasion.OccasionCheck;
import wardrobe.domain.occasion.OccasionVerdict;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.rule.WholeRules;
import wardrobe.domain.outfit.rule.WholeVerdict;
import wardrobe.domain.weather.Outerwear;
import wardrobe.domain.weather.Weather;
import wardrobe.domain.weather.WeatherCheck;
import wardrobe.domain.weather.WeatherNeeds;
import wardrobe.domain.weather.WeatherVerdict;

/**
 * The one place that composes the suggestion pieces (WR-050): prefilter, {@link OutfitGenerator}, the whole-outfit,
 * occasion, weather and repeat checks, {@link Ranking} and {@link Diversify}. REST only calls it. The constants are
 * Aika's to tune (DECISIONS.md, WR-050).
 */
public final class Suggest {

    /** How many candidates the generator builds at most (spread over the main pieces when there is no anchor). */
    public static final int CANDIDATES = 500;
    /** How many of the first suggestions may share one main piece. */
    public static final int MAX_PER_MAIN = 2;
    /** How many days back a worn outfit is not suggested again, when the caller does not say. */
    public static final int DEFAULT_REPEAT_DAYS = 7;
    /** How many suggestions "today" gives. */
    public static final int TODAY_LIMIT = 3;

    /** The order of checks, as in {@code CheckName} of {@code api/openapi.yaml}; rejections are sorted by it. */
    static final List<String> CHECK_ORDER = List.of("PREFILTER", "ACCENTS", "COMPLETE", "ACCESSORIES", "OCCASION",
            "SEASON", "OUTERWEAR", "FABRIC", "SHOES", "REPEAT", "PAIRS");

    private final OutfitGenerator generator;

    public Suggest(CombinationRule pairs) {
        this.generator = new OutfitGenerator(Objects.requireNonNull(pairs, "pairs"));
    }

    public static Suggest standard() {
        return new Suggest(Combination.standard());
    }

    /**
     * Every check of an outfit, in this order: the whole-outfit rules, then the occasion (if given), then the four
     * weather checks (if given), then the repeat check (if given).
     */
    public static List<CheckLine> checks(Outfit outfit, Optional<Occasion> occasion, Optional<Weather> weather,
                                         Optional<RepeatContext> repeat) {
        Objects.requireNonNull(outfit, "outfit");
        List<Item> items = outfit.items();
        List<CheckLine> lines = new ArrayList<>();
        for (WholeVerdict v : WholeRules.judgeAll(items)) {
            lines.add(new CheckLine(v.check().name(), v.goes(), v.code().name(), v.items(), v.reason()));
        }
        occasion.ifPresent(o -> {
            OccasionVerdict v = OccasionCheck.judge(items, o);
            lines.add(new CheckLine("OCCASION", v.goes(), v.code().name(), v.items(), v.reason()));
        });
        weather.ifPresent(w -> {
            for (WeatherVerdict v : WeatherCheck.judge(items, w)) {
                lines.add(new CheckLine(v.check().name(), v.goes(), v.code().name(), v.items(), v.reason()));
            }
        });
        repeat.ifPresent(ctx -> {
            RepeatVerdict v = RepeatCheck.judge(outfit, ctx);
            lines.add(new CheckLine("REPEAT", v.goes(), v.code().name(), v.items(), v.reason()));
        });
        return List.copyOf(lines);
    }

    /**
     * Suggestions from the catalogue for the request.
     *
     * @throws IllegalArgumentException when the anchor is not in the catalogue
     * @throws ItemNotClean when the anchor is not clean
     */
    public SuggestResult suggest(List<Item> catalogue, SuggestRequest r) {
        Objects.requireNonNull(catalogue, "catalogue");
        Objects.requireNonNull(r, "r");
        Optional<Item> anchor = r.anchor().map(id -> catalogue.stream()
                .filter(item -> item.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("anchor " + id + " is not in the catalogue")));
        anchor.ifPresent(a -> {
            if (!a.availableForOutfit()) {
                throw new ItemNotClean(a.id(), a.name(), a.status());
            }
        });
        Optional<WeatherNeeds> needs = r.weather().map(WeatherNeeds::of);

        List<Item> pool = new ArrayList<>();
        Map<String, Integer> prefiltered = new LinkedHashMap<>();
        Optional<String> anchorOut = Optional.empty();
        for (Item item : catalogue) {
            Optional<String> code = prefilterCode(item, r.occasion(), needs);
            if (code.isEmpty()) {
                pool.add(item);
                continue;
            }
            prefiltered.merge(code.get(), 1, Integer::sum);
            if (anchor.isPresent() && anchor.get() == item) {
                anchorOut = code;
            }
        }
        if (anchorOut.isPresent()) {
            return new SuggestResult(List.of(), 0, List.of(new Rejection("PREFILTER", anchorOut.get(), 1)),
                    List.of());
        }
        Map<Key, Integer> rejected = new HashMap<>();
        prefiltered.forEach((code, n) -> rejected.put(new Key("PREFILTER", code), n));

        boolean outerwearRequired = needs.map(n -> n.outerwear() == Outerwear.REQUIRED).orElse(false);
        List<ItemType> missing = missing(pool, anchor.map(Item::type), outerwearRequired);

        List<Outfit> candidates = generate(pool, anchor, outerwearRequired);
        if (candidates.isEmpty() && missing.isEmpty()) {
            rejected.merge(new Key("PAIRS", "NO_OUTFIT"), 1, Integer::sum);
        }

        List<Outfit> passed = new ArrayList<>();
        Map<Outfit, List<CheckLine>> checksOf = new HashMap<>();
        for (Outfit candidate : candidates) {
            List<CheckLine> lines = checks(candidate, r.occasion(), r.weather(), r.repeat());
            Optional<CheckLine> failing = lines.stream().filter(line -> !line.goes()).findFirst();
            if (failing.isPresent()) {
                rejected.merge(new Key(failing.get().check(), failing.get().code()), 1, Integer::sum);
            } else {
                passed.add(candidate);
                checksOf.put(candidate, lines);
            }
        }

        List<Ranked> picked = Diversify.pick(withoutAccessoryTwins(Ranking.rank(passed)), ranked -> ranked.outfit().items(), r.limit(),
                MAX_PER_MAIN);
        List<Suggestion> suggestions = picked.stream()
                .map(ranked -> new Suggestion(ranked.outfit(), ranked.score(), ranked.lines(),
                        checksOf.get(ranked.outfit())))
                .toList();
        return new SuggestResult(suggestions, candidates.size(), sorted(rejected), missing);
    }

    /**
     * The ranked list without accessory-only twins: a candidate is dropped when an earlier (higher-ranked) one has
     * the same clothes ({@link RepeatCheck#clothes}) and differs only in accessories. An outfit of accessories only
     * is always kept. Order is kept. DECISIONS.md, AUTO-20261205-2.
     */
    static List<Ranked> withoutAccessoryTwins(List<Ranked> ranked) {
        Set<Set<ItemId>> seen = new HashSet<>();
        List<Ranked> kept = new ArrayList<>();
        for (Ranked candidate : ranked) {
            Set<ItemId> clothes = RepeatCheck.clothes(candidate.outfit().items());
            if (clothes.isEmpty() || seen.add(clothes)) {
                kept.add(candidate);
            }
        }
        return kept;
    }

    /** Why an item is left out of the pool, the first reason winning; empty when it stays. */
    private static Optional<String> prefilterCode(Item item, Optional<Occasion> occasion,
                                                  Optional<WeatherNeeds> needs) {
        if (!item.availableForOutfit()) {
            return Optional.of("NOT_CLEAN");
        }
        if (occasion.isPresent() && !occasion.get().allows(item.formality())) {
            return Optional.of("WRONG_FORMALITY");
        }
        if (needs.isPresent() && !needs.get().allowsSeason(item)) {
            return Optional.of(WeatherVerdict.Code.WRONG_SEASON.name());
        }
        if (needs.isPresent() && needs.get().outerwear() == Outerwear.NOT_WANTED
                && item.type() == ItemType.OUTERWEAR) {
            return Optional.of(WeatherVerdict.Code.OUTERWEAR_NOT_WANTED.name());
        }
        return Optional.empty();
    }

    /**
     * The item types an outfit needs that the pool lacks, in {@link ItemType} order. An anchor of type TOP or BOTTOM
     * fixes the body as top + bottom, so a dress cannot complete it and only the other half counts; an anchor of type
     * DRESS is the body; any other anchor, or none, leaves the body free (a dress, or a top and a bottom).
     * DECISIONS.md, AUTO-20261129-3.
     */
    private static List<ItemType> missing(List<Item> pool, Optional<ItemType> anchorType, boolean outerwearRequired) {
        boolean top = has(pool, ItemType.TOP);
        boolean bottom = has(pool, ItemType.BOTTOM);
        boolean dress = has(pool, ItemType.DRESS);
        ItemType anchor = anchorType.orElse(null);
        boolean separates = anchor == ItemType.TOP || anchor == ItemType.BOTTOM;
        boolean body = anchor == ItemType.DRESS || (!separates && dress) || (top && bottom);
        List<ItemType> missing = new ArrayList<>();
        for (ItemType type : ItemType.values()) {
            boolean lacks = switch (type) {
                case TOP -> !body && !top;
                case BOTTOM -> !body && !bottom;
                case DRESS -> !body && !separates;
                case OUTERWEAR -> outerwearRequired && !has(pool, ItemType.OUTERWEAR);
                case SHOES -> !has(pool, ItemType.SHOES);
                case ACCESSORY -> false;
            };
            if (lacks) {
                missing.add(type);
            }
        }
        return List.copyOf(missing);
    }

    private static boolean has(List<Item> pool, ItemType type) {
        return pool.stream().anyMatch(item -> item.type() == type);
    }

    /**
     * With an anchor, one run of the generator; without, one run per clean TOP or DRESS of the pool as anchor, each
     * with a share of {@link #CANDIDATES}, concatenated in catalogue order.
     */
    private List<Outfit> generate(List<Item> pool, Optional<Item> anchor, boolean outerwearRequired) {
        if (anchor.isPresent()) {
            return generator.generate(pool,
                    new GenerateRequest(CANDIDATES, Optional.of(anchor.get().id()), outerwearRequired));
        }
        List<Item> mains = pool.stream()
                .filter(Item::availableForOutfit)
                .filter(item -> item.type() == ItemType.TOP || item.type() == ItemType.DRESS)
                .toList();
        if (mains.isEmpty()) {
            return List.of();
        }
        int each = Math.max(MAX_PER_MAIN, CANDIDATES / mains.size());
        List<Outfit> all = new ArrayList<>();
        for (Item main : mains) {
            all.addAll(generator.generate(pool,
                    new GenerateRequest(each, Optional.of(main.id()), outerwearRequired)));
        }
        return List.copyOf(all);
    }

    private static List<Rejection> sorted(Map<Key, Integer> counts) {
        return counts.entrySet().stream()
                .sorted(Comparator.<Map.Entry<Key, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparingInt(e -> checkIndex(e.getKey().check()))
                        .thenComparing(e -> e.getKey().code()))
                .map(e -> new Rejection(e.getKey().check(), e.getKey().code(), e.getValue()))
                .toList();
    }

    private static int checkIndex(String check) {
        int i = CHECK_ORDER.indexOf(check);
        return i < 0 ? CHECK_ORDER.size() : i;
    }

    private record Key(String check, String code) {
    }
}
