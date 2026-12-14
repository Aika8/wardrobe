package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.suggest.SuggestItems.NO;
import static wardrobe.domain.suggest.SuggestItems.YES;
import static wardrobe.domain.suggest.SuggestItems.id;
import static wardrobe.domain.suggest.SuggestItems.ids;
import static wardrobe.domain.suggest.SuggestItems.item;
import static wardrobe.domain.suggest.SuggestItems.withColour;
import static wardrobe.domain.suggest.SuggestItems.withFabric;
import static wardrobe.domain.suggest.SuggestItems.withFormality;
import static wardrobe.domain.suggest.SuggestItems.withPattern;
import static wardrobe.domain.suggest.SuggestItems.withSeasons;
import static wardrobe.domain.suggest.SuggestItems.withStatus;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Day;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.weather.Weather;
import wardrobe.domain.wear.WearEvent;

class SuggestTest {

    private static final Day TODAY = Day.of(2026, 11, 30);
    private static final Weather HOT = new Weather(30, false, false);
    private static final Weather RAIN = new Weather(15, true, false);

    private static SuggestRequest request(int limit) {
        return new SuggestRequest(limit, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static SuggestRequest anchored(String anchor) {
        return new SuggestRequest(20, Optional.of(id(anchor)), Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static SuggestRequest forOccasion(Occasion occasion) {
        return new SuggestRequest(20, Optional.empty(), Optional.of(occasion), Optional.empty(), Optional.empty());
    }

    private static SuggestRequest forWeather(Weather weather) {
        return new SuggestRequest(20, Optional.empty(), Optional.empty(), Optional.of(weather), Optional.empty());
    }

    private static void assertAllChecksSayYes(SuggestResult result) {
        for (Suggestion s : result.suggestions()) {
            assertFalse(s.checks().isEmpty(), ids(s.outfit()));
            assertTrue(s.checks().stream().allMatch(CheckLine::goes), ids(s.outfit()) + ": " + s.checks());
        }
    }

    @Test
    void constantsAreTheTasks() {
        assertEquals(500, Suggest.CANDIDATES);
        assertEquals(2, Suggest.MAX_PER_MAIN);
        assertEquals(7, Suggest.DEFAULT_REPEAT_DAYS);
        assertEquals(3, Suggest.TODAY_LIMIT);
    }

    @Test
    void aSmallCatalogueGivesTheExpectedBestOutfitFirst() {
        Item plainTop = item("top-white", ItemType.TOP);
        Item stripedTop = withPattern(withColour(item("top-red", ItemType.TOP), Colour.RED), Pattern.STRIPED);
        Item jeans = withFabric(withColour(item("jeans", ItemType.BOTTOM), Colour.NAVY), Fabric.DENIM);
        Item shoes = withColour(item("shoes", ItemType.SHOES), Colour.BLACK);
        List<Item> catalogue = List.of(plainTop, stripedTop, jeans, shoes);

        SuggestResult result = Suggest.standard().suggest(catalogue, request(5));

        // the striped red top earns one accent and one statement pattern on top of what the plain one earns
        assertEquals(List.of("top-red+jeans+shoes", "top-white+jeans+shoes"), ids(result));
        assertEquals(5, result.suggestions().get(0).score());
        assertEquals(4, result.suggestions().get(1).score());
        assertEquals(RankCriterion.values().length, result.suggestions().get(0).scoreLines().size());
        assertEquals(2, result.candidatesTried());
        assertEquals(List.of(), result.rejections());
        assertEquals(List.of(), result.missing());
        assertAllChecksSayYes(result);
    }

    @Test
    void anOccasionFiltersByFormality() {
        Item tee = item("tee", ItemType.TOP);
        Item shirt = withFormality(item("shirt", ItemType.TOP), Formality.BUSINESS);
        Item trousers = withFormality(item("trousers", ItemType.BOTTOM), Formality.BUSINESS);
        Item shoes = withFormality(item("shoes", ItemType.SHOES), Formality.SMART_CASUAL);
        Item dirty = withStatus(withFormality(item("blouse", ItemType.TOP), Formality.BUSINESS), ItemStatus.IN_WASH);

        SuggestResult result = new Suggest(YES).suggest(List.of(tee, shirt, trousers, shoes, dirty),
                forOccasion(Occasion.OFFICE));

        assertEquals(List.of("shirt+trousers+shoes"), ids(result));
        assertEquals(List.of(new Rejection("PREFILTER", "NOT_CLEAN", 1),
                new Rejection("PREFILTER", "WRONG_FORMALITY", 1)), result.rejections());
        List<String> checks = result.suggestions().get(0).checks().stream().map(CheckLine::check).toList();
        assertEquals(List.of("ACCENTS", "COMPLETE", "ACCESSORIES", "OCCASION"), checks);
        assertAllChecksSayYes(result);
    }

    @Test
    void weatherFiltersBySeasonAndUnwantedOuterwear() {
        Item tee = item("tee", ItemType.TOP);
        Item sweater = withSeasons(item("sweater", ItemType.TOP), Season.WINTER);
        Item shorts = item("shorts", ItemType.BOTTOM);
        Item sandals = item("sandals", ItemType.SHOES);
        Item jacket = item("jacket", ItemType.OUTERWEAR);
        Item coat = withSeasons(item("coat", ItemType.OUTERWEAR), Season.WINTER);

        SuggestResult result = new Suggest(YES).suggest(List.of(tee, sweater, shorts, sandals, jacket, coat),
                forWeather(HOT));

        assertEquals(List.of("tee+shorts+sandals"), ids(result));
        // coat: the season is checked before outerwear, first reason wins
        assertEquals(List.of(new Rejection("PREFILTER", "WRONG_SEASON", 2),
                new Rejection("PREFILTER", "OUTERWEAR_NOT_WANTED", 1)), result.rejections());
        List<String> checks = result.suggestions().get(0).checks().stream().map(CheckLine::check).toList();
        assertEquals(List.of("ACCENTS", "COMPLETE", "ACCESSORIES", "SEASON", "OUTERWEAR", "FABRIC", "SHOES"), checks);
        assertAllChecksSayYes(result);
    }

    @Test
    void anOutfitWornLatelyIsSkipped() {
        List<Item> catalogue = List.of(item("t1", ItemType.TOP), item("t2", ItemType.TOP),
                item("b", ItemType.BOTTOM), item("s", ItemType.SHOES));
        WearEvent yesterday = new WearEvent(TODAY.plusDays(-1), List.of(id("t1"), id("b"), id("s")));
        RepeatContext repeat = new RepeatContext(catalogue, List.of(yesterday), TODAY, Suggest.DEFAULT_REPEAT_DAYS);
        SuggestRequest r = new SuggestRequest(20, Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.of(repeat));

        SuggestResult result = new Suggest(YES).suggest(catalogue, r);

        assertEquals(List.of("t2+b+s"), ids(result));
        assertEquals(2, result.candidatesTried());
        assertEquals(List.of(new Rejection("REPEAT", "REPEATS_OUTFIT", 1)), result.rejections());
        CheckLine last = result.suggestions().get(0).checks().get(result.suggestions().get(0).checks().size() - 1);
        assertEquals("REPEAT", last.check());
        assertEquals("FRESH", last.code());
        assertAllChecksSayYes(result);
    }

    @Test
    void checksComeInTheFixedOrder() {
        Item top = item("t", ItemType.TOP);
        Item bottom = item("b", ItemType.BOTTOM);
        Item shoes = item("s", ItemType.SHOES);
        Outfit outfit = new Outfit(List.of(top, bottom, shoes));
        RepeatContext repeat = new RepeatContext(List.of(top, bottom, shoes), List.of(), TODAY, 7);

        List<CheckLine> lines = Suggest.checks(outfit, Optional.of(Occasion.WEEKEND), Optional.of(HOT),
                Optional.of(repeat));

        assertEquals(List.of("ACCENTS", "COMPLETE", "ACCESSORIES", "OCCASION", "SEASON", "OUTERWEAR", "FABRIC",
                "SHOES", "REPEAT"), lines.stream().map(CheckLine::check).toList());
        assertEquals("FITS_OCCASION", lines.get(3).code());
        assertEquals(List.of("ACCENTS", "COMPLETE", "ACCESSORIES"),
                Suggest.checks(outfit, Optional.empty(), Optional.empty(), Optional.empty()).stream()
                        .map(CheckLine::check).toList());
    }

    @Test
    void anAnchorIsInEverySuggestion() {
        List<Item> catalogue = List.of(item("t1", ItemType.TOP), item("t2", ItemType.TOP),
                item("b1", ItemType.BOTTOM), item("b2", ItemType.BOTTOM), item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("b2"));

        assertEquals(List.of("t1+b2+s", "t2+b2+s"), ids(result));
        assertEquals(2, result.candidatesTried());
        assertAllChecksSayYes(result);
    }

    @Test
    void anAnchorNotInTheCatalogueIsRefused() {
        List<Item> catalogue = List.of(item("t", ItemType.TOP));

        assertThrows(IllegalArgumentException.class, () -> new Suggest(YES).suggest(catalogue, anchored("nope")));
    }

    @Test
    void anAnchorNotCleanIsRefused() {
        List<Item> catalogue = List.of(withStatus(item("t", ItemType.TOP), ItemStatus.IN_REPAIR),
                item("b", ItemType.BOTTOM), item("s", ItemType.SHOES));

        ItemNotClean e = assertThrows(ItemNotClean.class, () -> new Suggest(YES).suggest(catalogue, anchored("t")));
        assertEquals(id("t"), e.id());
        assertEquals(ItemStatus.IN_REPAIR, e.status());
    }

    @Test
    void anAnchorFilteredOutGivesOnlyThatRejection() {
        Item tee = item("tee", ItemType.TOP);
        Item hoodie = item("hoodie", ItemType.TOP);
        Item dirty = withStatus(item("dirty", ItemType.TOP), ItemStatus.IN_WASH);
        List<Item> catalogue = List.of(tee, hoodie, dirty, item("b", ItemType.BOTTOM), item("s", ItemType.SHOES));
        SuggestRequest r = new SuggestRequest(20, Optional.of(id("tee")), Optional.of(Occasion.EVENING),
                Optional.empty(), Optional.empty());

        SuggestResult result = new Suggest(YES).suggest(catalogue, r);

        assertEquals(List.of(), result.suggestions());
        assertEquals(0, result.candidatesTried());
        assertEquals(List.of(new Rejection("PREFILTER", "WRONG_FORMALITY", 1)), result.rejections());
        assertEquals(List.of(), result.missing());
    }

    @Test
    void missingShoes() {
        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("t", ItemType.TOP), item("b", ItemType.BOTTOM)), request(3));

        assertEquals(List.of(ItemType.SHOES), result.missing());
        assertEquals(List.of(), result.suggestions());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void missingOuterwearWhenTheWeatherAsksForIt() {
        List<Item> catalogue = List.of(item("t", ItemType.TOP), item("b", ItemType.BOTTOM),
                item("s", ItemType.SHOES));

        assertEquals(List.of(ItemType.OUTERWEAR), new Suggest(YES).suggest(catalogue, forWeather(RAIN)).missing());
        assertEquals(List.of(), new Suggest(YES).suggest(catalogue, request(3)).missing());
    }

    @Test
    void missingBottomAndDressWhenThereAreOnlyTops() {
        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("t", ItemType.TOP), item("s", ItemType.SHOES)), request(3));

        assertEquals(List.of(ItemType.BOTTOM, ItemType.DRESS), result.missing());
    }

    @Test
    void missingTopAndDressWhenThereAreOnlyBottoms() {
        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("b", ItemType.BOTTOM), item("s", ItemType.SHOES)), request(3));

        assertEquals(List.of(ItemType.TOP, ItemType.DRESS), result.missing());
    }

    @Test
    void missingEverythingFromAnEmptyCatalogue() {
        SuggestResult result = new Suggest(YES).suggest(List.of(), request(3));

        assertEquals(List.of(ItemType.TOP, ItemType.BOTTOM, ItemType.DRESS, ItemType.SHOES), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aDressIsABody() {
        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("d", ItemType.DRESS), item("s", ItemType.SHOES)), request(3));

        assertEquals(List.of(), result.missing());
        assertEquals(List.of("d+s"), ids(result));
    }

    @Test
    void anItemLeftOutOfThePoolCountsAsMissing() {
        Item dirtyShoes = withStatus(item("s", ItemType.SHOES), ItemStatus.IN_WASH);

        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("t", ItemType.TOP), item("b", ItemType.BOTTOM), dirtyShoes), request(3));

        assertEquals(List.of(ItemType.SHOES), result.missing());
        assertEquals(List.of(new Rejection("PREFILTER", "NOT_CLEAN", 1)), result.rejections());
    }

    @Test
    void rejectionsAreCountedByTheFirstFailingLineAndSorted() {
        Item white = item("t-white", ItemType.TOP);
        Item unknown = withColour(item("t-unknown", ItemType.TOP), Colour.UNKNOWN);
        Item linen = withFabric(item("t-linen", ItemType.TOP), Fabric.LINEN);
        Item wool = withFabric(item("t-wool", ItemType.TOP), Fabric.WOOL);
        Item woolUnknown = withColour(withFabric(item("t-wool-unknown", ItemType.TOP), Fabric.WOOL), Colour.UNKNOWN);
        Item dirty1 = withStatus(item("x1", ItemType.TOP), ItemStatus.IN_WASH);
        Item dirty2 = withStatus(item("x2", ItemType.BOTTOM), ItemStatus.IN_REPAIR);
        List<Item> catalogue = List.of(white, unknown, linen, wool, woolUnknown, dirty1, dirty2,
                item("b", ItemType.BOTTOM), item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, forWeather(HOT));

        assertEquals(List.of("t-white+b+s", "t-linen+b+s"), ids(result));
        assertEquals(5, result.candidatesTried());
        // t-wool-unknown fails ACCENTS before FABRIC: only its first failing line counts
        assertEquals(List.of(new Rejection("PREFILTER", "NOT_CLEAN", 2),
                new Rejection("ACCENTS", "UNKNOWN_COLOUR", 2),
                new Rejection("FABRIC", "TOO_HEAVY_FOR_HEAT", 1)), result.rejections());
        assertAllChecksSayYes(result);
    }

    @Test
    void noCandidateWithNothingMissingIsPairsNoOutfit() {
        List<Item> catalogue = List.of(item("t", ItemType.TOP), item("b", ItemType.BOTTOM),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(NO).suggest(catalogue, request(3));

        assertEquals(List.of(), result.suggestions());
        assertEquals(0, result.candidatesTried());
        assertEquals(List.of(), result.missing());
        assertEquals(List.of(new Rejection("PAIRS", "NO_OUTFIT", 1)), result.rejections());
    }

    @Test
    void threeTopsThatEachCompleteAnOutfitGiveThreeMainPieces() {
        List<Item> catalogue = List.of(item("t1", ItemType.TOP), item("t2", ItemType.TOP), item("t3", ItemType.TOP),
                item("b", ItemType.BOTTOM), item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, request(3));

        assertEquals(3, result.suggestions().size());
        Set<ItemId> mains = new HashSet<>();
        for (Suggestion s : result.suggestions()) {
            mains.add(Diversify.mainPiece(s.outfit().items()).orElseThrow());
        }
        assertEquals(Set.of(id("t1"), id("t2"), id("t3")), mains);
        assertAllChecksSayYes(result);
    }

    @Test
    void manyOutfitsPerTopStillShowNoMoreThanTwoOfOneMainFirst() {
        List<Item> catalogue = List.of(item("t1", ItemType.TOP), item("t2", ItemType.TOP),
                item("b1", ItemType.BOTTOM), item("b2", ItemType.BOTTOM), item("b3", ItemType.BOTTOM),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, request(4));

        assertEquals(List.of("t1+b1+s", "t1+b2+s", "t2+b1+s", "t2+b2+s"), ids(result));
        assertEquals(6, result.candidatesTried());
    }

    @Test
    void theSameInputGivesTheSameAnswer() {
        List<Item> catalogue = List.of(
                withColour(item("t1", ItemType.TOP), Colour.RED), item("t2", ItemType.TOP),
                withPattern(item("t3", ItemType.TOP), Pattern.CHECKED), item("d", ItemType.DRESS),
                withColour(item("b1", ItemType.BOTTOM), Colour.NAVY), item("b2", ItemType.BOTTOM),
                item("s1", ItemType.SHOES), withColour(item("s2", ItemType.SHOES), Colour.BLACK),
                item("a", ItemType.ACCESSORY), item("o", ItemType.OUTERWEAR));
        SuggestRequest r = new SuggestRequest(10, Optional.empty(), Optional.of(Occasion.WEEKEND),
                Optional.of(new Weather(20, false, false)), Optional.empty());

        SuggestResult first = Suggest.standard().suggest(catalogue, r);
        SuggestResult second = Suggest.standard().suggest(catalogue, r);

        assertEquals(first, second);
        assertFalse(first.suggestions().isEmpty());
        assertAllChecksSayYes(first);
    }

    @Test
    void aRequestOutOfRangeIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> request(0));
        assertThrows(IllegalArgumentException.class, () -> request(SuggestRequest.MAX_LIMIT + 1));
    }

    @Test
    void aBottomAnchorWithADressButNoTopIsMissingTheTop() {
        List<Item> catalogue = List.of(item("b", ItemType.BOTTOM), item("d", ItemType.DRESS),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("b"));

        assertEquals(List.of(), result.suggestions());
        assertEquals(List.of(ItemType.TOP), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aTopAnchorWithADressButNoBottomIsMissingTheBottom() {
        List<Item> catalogue = List.of(item("t", ItemType.TOP), item("d", ItemType.DRESS),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("t"));

        assertEquals(List.of(ItemType.BOTTOM), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aDressAnchorMissesNothingForTheBody() {
        List<Item> catalogue = List.of(item("d", ItemType.DRESS), item("t", ItemType.TOP));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("d"));

        assertEquals(List.of(ItemType.SHOES), result.missing());
    }

    @Test
    void aShoesAnchorKeepsTheBodyFree() {
        List<Item> catalogue = List.of(item("s", ItemType.SHOES), item("d", ItemType.DRESS));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("s"));

        assertEquals(List.of(), result.missing());
        assertEquals(List.of("d+s"), ids(result));
    }
}
