package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.outfit.Outfit;

class RankingTest {

    private static Item item(String id, ItemType type, Colour colour, Pattern pattern, Formality formality,
                             Season... seasons) {
        return new Item(new ItemId(id), "test " + id, type, colour, pattern, Fabric.COTTON, Set.of(seasons),
                formality, ItemStatus.CLEAN);
    }

    private static Item plain(String id, ItemType type, Colour colour) {
        return item(id, type, colour, Pattern.PLAIN, Formality.CASUAL, Season.SUMMER);
    }

    private static ScoreLine line(Outfit outfit, RankCriterion criterion) {
        return Ranking.score(outfit).lines().get(criterion.ordinal());
    }

    private static void assertLine(ScoreLine line, boolean earned) {
        assertEquals(earned, line.earned(), line.reason());
        assertEquals(earned ? line.criterion().points() : 0, line.points());
        assertFalse(line.reason().isBlank());
    }

    private static Outfit outfit(Item... items) {
        return new Outfit(Arrays.asList(items));
    }

    @Test
    void pointsAreAsDecided() {
        assertEquals(2, RankCriterion.SAME_FORMALITY.points());
        assertEquals(1, RankCriterion.AT_MOST_ONE_ACCENT.points());
        assertEquals(1, RankCriterion.COMMON_SEASON.points());
        assertEquals(1, RankCriterion.ONE_STATEMENT_PATTERN.points());
    }

    @Test
    void sameFormalityEarnedIgnoringAccessories() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Formality.BUSINESS, Season.SUMMER),
                item("b", ItemType.BOTTOM, Colour.BLACK, Pattern.PLAIN, Formality.BUSINESS, Season.SUMMER),
                item("a", ItemType.ACCESSORY, Colour.BLACK, Pattern.PLAIN, Formality.SPORT, Season.SUMMER));
        ScoreLine l = line(o, RankCriterion.SAME_FORMALITY);
        assertLine(l, true);
        assertEquals("all are BUSINESS", l.reason());
    }

    @Test
    void sameFormalityNotEarnedWhenLevelsDiffer() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Formality.SMART_CASUAL, Season.SUMMER),
                item("b", ItemType.BOTTOM, Colour.BLACK, Pattern.PLAIN, Formality.CASUAL, Season.SUMMER));
        ScoreLine l = line(o, RankCriterion.SAME_FORMALITY);
        assertLine(l, false);
        assertEquals("formality ranges from CASUAL to SMART_CASUAL", l.reason());
    }

    @Test
    void sameFormalityNotEarnedWithOnlyAccessories() {
        assertLine(line(outfit(plain("a", ItemType.ACCESSORY, Colour.BLACK)), RankCriterion.SAME_FORMALITY), false);
    }

    @Test
    void oneAccentEarned() {
        Outfit o = outfit(plain("t", ItemType.TOP, Colour.RED), plain("b", ItemType.BOTTOM, Colour.BLACK),
                plain("s", ItemType.SHOES, Colour.RED));
        assertLine(line(o, RankCriterion.AT_MOST_ONE_ACCENT), true);
    }

    @Test
    void noAccentEarned() {
        Outfit o = outfit(plain("t", ItemType.TOP, Colour.WHITE), plain("b", ItemType.BOTTOM, Colour.NAVY));
        assertLine(line(o, RankCriterion.AT_MOST_ONE_ACCENT), true);
    }

    @Test
    void twoAccentsNotEarned() {
        Outfit o = outfit(plain("t", ItemType.TOP, Colour.RED), plain("b", ItemType.BOTTOM, Colour.GREEN));
        assertLine(line(o, RankCriterion.AT_MOST_ONE_ACCENT), false);
    }

    @Test
    void unknownColourNotEarned() {
        Outfit o = outfit(plain("t", ItemType.TOP, Colour.UNKNOWN), plain("b", ItemType.BOTTOM, Colour.BLACK));
        ScoreLine l = line(o, RankCriterion.AT_MOST_ONE_ACCENT);
        assertLine(l, false);
        assertTrue(l.reason().contains("t"));
    }

    @Test
    void commonSeasonEarned() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Formality.CASUAL, Season.SUMMER, Season.SPRING),
                item("b", ItemType.BOTTOM, Colour.BLACK, Pattern.PLAIN, Formality.CASUAL, Season.SPRING));
        ScoreLine l = line(o, RankCriterion.COMMON_SEASON);
        assertLine(l, true);
        assertTrue(l.reason().contains("spring"));
    }

    @Test
    void commonSeasonNotEarned() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Formality.CASUAL, Season.SUMMER, Season.SPRING),
                item("b", ItemType.BOTTOM, Colour.BLACK, Pattern.PLAIN, Formality.CASUAL, Season.WINTER));
        assertLine(line(o, RankCriterion.COMMON_SEASON), false);
    }

    @Test
    void oneStatementPatternEarned() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.STRIPED, Formality.CASUAL, Season.SUMMER),
                plain("b", ItemType.BOTTOM, Colour.BLACK));
        assertLine(line(o, RankCriterion.ONE_STATEMENT_PATTERN), true);
    }

    @Test
    void allPlainNotEarned() {
        Outfit o = outfit(plain("t", ItemType.TOP, Colour.WHITE), plain("b", ItemType.BOTTOM, Colour.BLACK));
        assertLine(line(o, RankCriterion.ONE_STATEMENT_PATTERN), false);
    }

    @Test
    void twoPatternsNotEarned() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.STRIPED, Formality.CASUAL, Season.SUMMER),
                item("b", ItemType.BOTTOM, Colour.BLACK, Pattern.CHECKED, Formality.CASUAL, Season.SUMMER));
        assertLine(line(o, RankCriterion.ONE_STATEMENT_PATTERN), false);
    }

    @Test
    void unknownPatternNotEarned() {
        Outfit o = outfit(
                item("t", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Formality.CASUAL, Season.SUMMER),
                item("b", ItemType.BOTTOM, Colour.BLACK, Pattern.UNKNOWN, Formality.CASUAL, Season.SUMMER));
        // Without the UNKNOWN check this would be "one patterned item" and earn the point.
        ScoreLine l = line(o, RankCriterion.ONE_STATEMENT_PATTERN);
        assertLine(l, false);
        assertEquals("the pattern of b is not known", l.reason());
    }

    @Test
    void scoreIsTheSumAndLinesAreInEnumOrder() {
        Outfit best = outfit(
                item("t", ItemType.TOP, Colour.RED, Pattern.FLORAL, Formality.CASUAL, Season.SUMMER),
                plain("b", ItemType.BOTTOM, Colour.BLACK));
        Ranked r = Ranking.score(best);
        assertEquals(5, r.score());
        assertEquals(List.of(RankCriterion.values()), r.lines().stream().map(ScoreLine::criterion).toList());
        assertEquals(r.score(), r.lines().stream().mapToInt(ScoreLine::points).sum());

        Outfit partly = outfit(
                item("t", ItemType.TOP, Colour.RED, Pattern.PLAIN, Formality.CASUAL, Season.SUMMER),
                item("b", ItemType.BOTTOM, Colour.GREEN, Pattern.PLAIN, Formality.BUSINESS, Season.SUMMER));
        assertEquals(1, Ranking.score(partly).score()); // only COMMON_SEASON
    }

    @Test
    void ranksByScoreAndKeepsInputOrderOfTies() {
        Outfit low = outfit(
                item("t1", ItemType.TOP, Colour.RED, Pattern.STRIPED, Formality.CASUAL, Season.SUMMER),
                item("b1", ItemType.BOTTOM, Colour.GREEN, Pattern.CHECKED, Formality.BUSINESS, Season.WINTER));
        Outfit tieA = outfit(plain("t2", ItemType.TOP, Colour.WHITE), plain("b2", ItemType.BOTTOM, Colour.BLACK));
        Outfit top = outfit(
                item("t3", ItemType.TOP, Colour.RED, Pattern.FLORAL, Formality.CASUAL, Season.SUMMER),
                plain("b3", ItemType.BOTTOM, Colour.BLACK));
        Outfit tieB = outfit(plain("t4", ItemType.TOP, Colour.GREY), plain("b4", ItemType.BOTTOM, Colour.NAVY));

        List<Ranked> ranked = Ranking.rank(List.of(low, tieA, top, tieB));
        assertEquals(List.of(top, tieA, tieB, low), ranked.stream().map(Ranked::outfit).toList());
        assertEquals(List.of(5, 4, 4, 0), ranked.stream().map(Ranked::score).toList());

        List<Ranked> swapped = Ranking.rank(List.of(tieB, tieA));
        assertEquals(List.of(tieB, tieA), swapped.stream().map(Ranked::outfit).toList());
    }

    @Test
    void neverDropsAnOutfit() {
        Outfit empty = outfit();
        Ranked r = Ranking.rank(List.of(empty)).get(0);
        assertEquals(0, r.score());
        r.lines().forEach(l -> assertLine(l, false));
    }

    @Test
    void emptyListGivesEmptyList() {
        assertEquals(List.of(), Ranking.rank(List.of()));
    }

    @Test
    void scoreLineRejectsWrongPointsOrBlankReason() {
        assertThrows(IllegalArgumentException.class,
                () -> new ScoreLine(RankCriterion.SAME_FORMALITY, true, 1, "x"));
        assertThrows(IllegalArgumentException.class,
                () -> new ScoreLine(RankCriterion.SAME_FORMALITY, false, 0, " "));
    }
}
