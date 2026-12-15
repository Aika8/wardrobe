package wardrobe.domain.outfit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import wardrobe.domain.match.ReasonCode;
import wardrobe.domain.outfit.WhyLine.Rule;

/**
 * An item listed twice does not give a ✓ line its code or reason when the outfit has a real pair (AUTO-20261214-5).
 * Items are invented (no brands, no real things).
 */
class ExplainSelfPairTest {

    static Item item(String id, ItemType type, Colour colour, Pattern pattern) {
        return new Item(new ItemId(id), "test " + id, type, colour, pattern, Fabric.WOOL, Set.of(Season.AUTUMN),
                Formality.BUSINESS, ItemStatus.CLEAN);
    }

    static final Item DRESS = item("d", ItemType.DRESS, Colour.BLACK, Pattern.PLAIN);
    static final Item BAG = item("g", ItemType.ACCESSORY, Colour.BLACK, Pattern.PLAIN);

    static List<WhyLine> explain(Item... items) {
        return Explain.outfit(new Outfit(List.of(items)));
    }

    static WhyLine line(List<WhyLine> lines, Rule rule) {
        return lines.stream().filter(l -> l.rule() == rule).findFirst().orElseThrow();
    }

    static List<ItemId> ids(String... ids) {
        return Arrays.stream(ids).map(ItemId::new).toList();
    }

    @Test
    void aDuplicateDoesNotOpenTheColourLine() {
        WhyLine colour = line(explain(DRESS, BAG, BAG), Rule.COLOUR);
        assertTrue(colour.goes());
        assertEquals(ReasonCode.NEUTRAL, colour.code());
        assertEquals(ids("d", "g", "g"), colour.items());
        assertEquals("BLACK is neutral and goes with any colour", colour.reason());
    }

    @Test
    void aDuplicateDoesNotOpenThePatternLine() {
        WhyLine pattern = line(explain(DRESS, BAG, BAG), Rule.PATTERN);
        assertTrue(pattern.goes());
        assertEquals(ReasonCode.ONE_PATTERN, pattern.code());
        assertEquals(ids("d", "g", "g"), pattern.items());
        assertEquals("a plain item goes with any pattern", pattern.reason());
    }

    @Test
    void theDuplicateFirstGivesTheSameLinesAsTheDuplicateLast() {
        assertEquals(
                explain(DRESS, BAG, BAG).stream().map(l -> l.code() + " " + l.reason()).toList(),
                explain(BAG, BAG, DRESS).stream().map(l -> l.code() + " " + l.reason()).toList());
    }

    @Test
    void anItemOnlyWithItselfKeepsSameItem() {
        List<WhyLine> lines = explain(BAG, BAG);
        for (Rule rule : List.of(Rule.COLOUR, Rule.PATTERN)) {
            WhyLine l = line(lines, rule);
            assertTrue(l.goes(), l.toString());
            assertEquals(ReasonCode.SAME_ITEM, l.code(), l.toString());
            assertEquals("an item goes with itself", l.reason(), l.toString());
            assertEquals(ids("g", "g"), l.items());
        }
        lines.forEach(l -> assertFalse(l.reason().isBlank(), l.toString()));
    }

    @Test
    void distinctItemsGiveTheUsualLines() {
        List<WhyLine> lines = explain(DRESS, BAG);
        assertEquals(ReasonCode.NEUTRAL, line(lines, Rule.COLOUR).code());
        assertEquals("BLACK is neutral and goes with any colour", line(lines, Rule.COLOUR).reason());
        assertEquals(ReasonCode.ONE_PATTERN, line(lines, Rule.PATTERN).code());
        assertEquals(ReasonCode.CLOSE_ENOUGH, line(lines, Rule.FORMALITY).code());
        assertEquals(ReasonCode.SHARED_SEASON, line(lines, Rule.SEASON).code());
    }

    @Test
    void aFailingPairNextToADuplicateIsStillNamed() {
        Item red = item("r", ItemType.TOP, Colour.RED, Pattern.PLAIN);
        Item green = item("n", ItemType.BOTTOM, Colour.GREEN, Pattern.PLAIN);
        WhyLine colour = line(explain(red, red, green), Rule.COLOUR);
        assertFalse(colour.goes());
        assertEquals(ids("r", "n"), colour.items());
        assertFalse(colour.reason().isBlank());
    }
}
