package wardrobe.domain.outfit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.match.ReasonCode;
import wardrobe.domain.match.SeasonRule;
import wardrobe.domain.outfit.WhyLine.Rule;

/** The SEASON tick of three or more items names the seasons all of them share. Items are invented. */
class ExplainSeasonReasonTest {

    static Item item(String id, Season... seasons) {
        return ExplainTest.item(id, Colour.BLACK, Pattern.PLAIN, Formality.CASUAL, Set.of(seasons), ItemStatus.CLEAN);
    }

    static WhyLine season(Item... items) {
        return ExplainTest.line(ExplainTest.explain(items), Rule.SEASON);
    }

    @Test
    void fourItemsNameTheOneSeasonTheyAllShare() {
        Item trousers = item("trousers", Season.WINTER, Season.SPRING, Season.AUTUMN);
        Item tee = item("tee", Season.SPRING, Season.SUMMER, Season.AUTUMN);
        Item loafers = item("loafers", Season.SPRING, Season.SUMMER, Season.AUTUMN);
        Item coat = item("coat", Season.WINTER, Season.AUTUMN);
        WhyLine line = season(trousers, tee, loafers, coat);
        assertTrue(line.goes());
        assertEquals(ReasonCode.SHARED_SEASON, line.code());
        assertEquals("all are worn in AUTUMN", line.reason());
        assertEquals(List.of(trousers.id(), tee.id(), loafers.id(), coat.id()), line.items());
    }

    @Test
    void severalSharedSeasonsAreJoinedInEnumOrder() {
        WhyLine line = season(item("a", Season.AUTUMN, Season.WINTER), item("b", Season.WINTER, Season.AUTUMN),
                item("c", Season.AUTUMN, Season.SUMMER, Season.WINTER));
        assertEquals("all are worn in WINTER and AUTUMN", line.reason());
    }

    @Test
    void twoItemsKeepThePairReason() {
        WhyLine line = season(item("a", Season.WINTER, Season.AUTUMN), item("b", Season.SPRING, Season.AUTUMN));
        assertTrue(line.goes());
        assertEquals("both are worn in AUTUMN", line.reason());
    }

    @Test
    void threeItemsSharingOnlyPairwiseKeepTheJoinedPairReasons() {
        WhyLine line = season(item("light-coat", Season.SPRING, Season.AUTUMN),
                item("linen-dress", Season.SUMMER, Season.AUTUMN), item("sandals", Season.SPRING, Season.SUMMER));
        assertTrue(line.goes());
        assertEquals(ReasonCode.SHARED_SEASON, line.code());
        assertEquals("both are worn in AUTUMN; both are worn in SPRING; both are worn in SUMMER", line.reason());
    }

    @Test
    void sharedByAllIsTheIntersection() {
        assertEquals(EnumSet.noneOf(Season.class), SeasonRule.sharedByAll(List.of()));
        assertEquals(EnumSet.of(Season.SUMMER), SeasonRule.sharedByAll(List.of(item("a", Season.SUMMER))));
        assertEquals(EnumSet.noneOf(Season.class),
                SeasonRule.sharedByAll(List.of(item("a", Season.SUMMER), item("b", Season.WINTER))));
        assertEquals(EnumSet.of(Season.SPRING, Season.AUTUMN), SeasonRule.sharedByAll(
                List.of(item("a", Season.SPRING, Season.AUTUMN, Season.WINTER), item("b", Season.SPRING, Season.AUTUMN))));
    }

    @Test
    void otherLinesDoNotChange() {
        List<WhyLine> lines = ExplainTest.explain(item("a", Season.AUTUMN), item("b", Season.AUTUMN),
                item("c", Season.AUTUMN));
        ExplainTest.assertShape(lines);
        lines.stream().filter(l -> l.rule() != Rule.SEASON)
                .forEach(l -> assertTrue(!l.reason().startsWith("all are worn"), l.toString()));
        assertEquals(List.of(new ItemId("a"), new ItemId("b"), new ItemId("c")),
                ExplainTest.line(lines, Rule.SEASON).items());
    }
}
