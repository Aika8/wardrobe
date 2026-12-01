package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.RandomItems;
import wardrobe.domain.match.Combination;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.outfit.OutfitCheck;
import wardrobe.domain.weather.Weather;

/**
 * Properties of {@link Suggest} over random invented wardrobes (WR-060; intent 01, invariants 8 and 9): seeds 1…20,
 * 80 items each, every occasion (and none) and four weathers (and none), with and without an anchor. Collects the
 * first failures and fails once with all of them, naming the seed and the case.
 */
class SuggestPropertiesTest {

    static final int FIRST_SEED = 1;
    static final int LAST_SEED = 20;
    static final int ITEMS = 80;
    static final int BIG = 2_000;
    static final int MAX_FAILURES = 5;

    static final List<Optional<Weather>> WEATHERS = List.of(
            Optional.empty(),
            Optional.of(new Weather(-10, false, true)),
            Optional.of(new Weather(5, true, false)),
            Optional.of(new Weather(15, false, false)),
            Optional.of(new Weather(30, false, false)));

    private final Suggest suggest = Suggest.standard();
    private final List<String> failures = new ArrayList<>();
    private int failureCount;
    private int requests;
    private int nonEmpty;

    @Test
    void propertiesHoldOverRandomWardrobes() {
        for (long seed = FIRST_SEED; seed <= LAST_SEED; seed++) {
            List<Item> catalogue = RandomItems.catalogue(seed, ITEMS);
            int limit = seed % 2 == 0 ? SuggestRequest.MAX_LIMIT : Suggest.TODAY_LIMIT;
            List<Optional<ItemId>> anchors = new ArrayList<>();
            anchors.add(Optional.empty());
            firstClean(catalogue, ItemType.TOP).ifPresent(id -> anchors.add(Optional.of(id)));
            firstClean(catalogue, ItemType.DRESS).ifPresent(id -> anchors.add(Optional.of(id)));
            firstClean(catalogue, ItemType.SHOES).ifPresent(id -> anchors.add(Optional.of(id)));
            for (Optional<Occasion> occasion : occasions()) {
                for (Optional<Weather> weather : WEATHERS) {
                    for (Optional<ItemId> anchor : anchors) {
                        SuggestRequest r = new SuggestRequest(limit, anchor, occasion, weather, Optional.empty());
                        checkOne(seed, catalogue, r);
                    }
                }
            }
        }
        if (failureCount > 0) {
            fail(failureCount + " property failures; first " + failures.size() + ":\n" + String.join("\n", failures));
        }
        assertTrue(nonEmpty > requests / 10,
                "too few non-empty answers to say anything: " + nonEmpty + " of " + requests);
    }

    @Test
    void twoThousandItemsAreAnsweredWithinTenSeconds() {
        List<Item> catalogue = RandomItems.catalogue(LAST_SEED + 1, BIG);
        SuggestRequest r = new SuggestRequest(SuggestRequest.MAX_LIMIT, Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty());
        SuggestResult result = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> suggest.suggest(catalogue, r));
        assertFalse(result.suggestions().isEmpty(), "2 000 random items should give at least one outfit");
        assertTrue(result.suggestions().size() <= SuggestRequest.MAX_LIMIT);
    }

    private void checkOne(long seed, List<Item> catalogue, SuggestRequest r) {
        requests++;
        SuggestResult result = suggest.suggest(catalogue, r);
        String where = "seed " + seed + " / " + r;
        List<Suggestion> suggestions = result.suggestions();
        if (!suggestions.isEmpty()) {
            nonEmpty++;
        }

        require(suggestions.size() <= r.limit(), where, "more than limit: " + suggestions.size());

        Set<Item> known = new HashSet<>(catalogue);
        for (Suggestion s : suggestions) {
            String outfit = ids(s);
            for (Item item : s.outfit().items()) {
                require(known.contains(item), where, outfit + ": " + item.id().value() + " is not from the catalogue");
                require(item.availableForOutfit(), where, outfit + ": " + item.id().value() + " is " + item.status());
            }
            var problems = OutfitCheck.check(s.outfit(), Combination.standard());
            require(problems.isEmpty(), where, outfit + ": OutfitCheck says " + problems);
            require(!s.checks().isEmpty(), where, outfit + ": no check lines");
            require(s.checks().stream().allMatch(CheckLine::goes), where, outfit + ": a check says no " + s.checks());
            r.anchor().ifPresent(a -> require(
                    s.outfit().items().stream().anyMatch(item -> item.id().equals(a)), where,
                    outfit + ": the anchor " + a.value() + " is missing"));
            Ranked ranked = Ranking.score(s.outfit());
            require(ranked.score() == s.score(), where,
                    outfit + ": score " + s.score() + " but Ranking says " + ranked.score());
        }

        if (suggestions.isEmpty()) {
            require(!result.rejections().isEmpty() || !result.missing().isEmpty(), where,
                    "an empty answer says neither a rejection nor a missing type");
        }

        int firstRun = firstRunLength(suggestions);
        for (int i = 1; i < firstRun; i++) {
            require(suggestions.get(i - 1).score() >= suggestions.get(i).score(), where,
                    "score rises inside the first run at " + i + ": " + suggestions.get(i - 1).score() + " → "
                            + suggestions.get(i).score());
        }

        SuggestResult again = suggest.suggest(catalogue, r);
        require(result.equals(again), where, "the same request twice gave different answers");
    }

    /**
     * How many suggestions Diversify took on its first walk: up to the first one whose main piece had already been
     * taken {@link Suggest#MAX_PER_MAIN} times (that one can only come from the fill).
     */
    private static int firstRunLength(List<Suggestion> suggestions) {
        Map<ItemId, Integer> perMain = new HashMap<>();
        for (int i = 0; i < suggestions.size(); i++) {
            Optional<ItemId> main = Diversify.mainPiece(suggestions.get(i).outfit().items());
            if (main.isEmpty()) {
                continue;
            }
            int count = perMain.getOrDefault(main.get(), 0);
            if (count >= Suggest.MAX_PER_MAIN) {
                return i;
            }
            perMain.put(main.get(), count + 1);
        }
        return suggestions.size();
    }

    private void require(boolean holds, String where, String what) {
        if (holds) {
            return;
        }
        failureCount++;
        if (failures.size() < MAX_FAILURES) {
            failures.add(where + "\n  " + what);
        }
    }

    private static List<Optional<Occasion>> occasions() {
        List<Optional<Occasion>> all = new ArrayList<>();
        all.add(Optional.empty());
        for (Occasion o : Occasion.values()) {
            all.add(Optional.of(o));
        }
        return all;
    }

    private static Optional<ItemId> firstClean(List<Item> catalogue, ItemType type) {
        return catalogue.stream()
                .filter(item -> item.type() == type && item.availableForOutfit())
                .map(Item::id)
                .findFirst();
    }

    private static String ids(Suggestion s) {
        return s.outfit().items().stream().map(item -> item.id().value()).toList().toString();
    }
}
