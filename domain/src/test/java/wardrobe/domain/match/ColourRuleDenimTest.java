package wardrobe.domain.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.match.ColourItems.item;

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

/** Blue denim goes with any known colour (DECISIONS.md, AUTO-20261205-1). Invented items, no real brands. */
class ColourRuleDenimTest {

    final ColourRule rule = new ColourRule();

    static Item denim(String id, Colour colour) {
        return new Item(new ItemId(id), "test " + id, ItemType.BOTTOM, colour, Pattern.PLAIN, Fabric.DENIM,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN);
    }

    @Test
    void blueDenimGoesWithGreenRedAndPurpleInBothOrders() {
        Item jeans = denim("jeans", Colour.BLUE);
        for (Colour c : new Colour[] {Colour.GREEN, Colour.RED, Colour.PURPLE}) {
            Item top = item("top", c);
            for (Verdict v : new Verdict[] {rule.judge(jeans, top), rule.judge(top, jeans)}) {
                assertTrue(v.goes(), c.name());
                assertEquals(ReasonCode.NEUTRAL, v.code(), c.name());
                assertEquals("blue denim goes with any colour", v.reason(), c.name());
            }
        }
    }

    @Test
    void blueCottonWithGreenStillDoesNotGo() {
        Verdict v = rule.judge(item("shirt", Colour.BLUE), item("top", Colour.GREEN));
        assertFalse(v.goes());
        assertEquals(ReasonCode.NOT_FRIENDS, v.code());
    }

    @Test
    void blueDenimWithAnUnknownColourStaysUnknown() {
        Item jeans = denim("jeans", Colour.BLUE);
        Item top = item("top", Colour.UNKNOWN);
        for (Verdict v : new Verdict[] {rule.judge(jeans, top), rule.judge(top, jeans)}) {
            assertFalse(v.goes());
            assertEquals(ReasonCode.UNKNOWN_COLOUR, v.code());
        }
    }

    @Test
    void earlierAnswersStillWinOverDenim() {
        Item jeans = denim("jeans", Colour.BLUE);

        Verdict yellow = rule.judge(jeans, item("top", Colour.YELLOW));
        assertTrue(yellow.goes());
        assertEquals(ReasonCode.FRIENDS, yellow.code());

        Verdict white = rule.judge(jeans, item("top", Colour.WHITE));
        assertTrue(white.goes());
        assertEquals(ReasonCode.NEUTRAL, white.code());
        assertEquals("WHITE is neutral and goes with any colour", white.reason());

        Verdict blue = rule.judge(jeans, item("top", Colour.BLUE));
        assertEquals(ReasonCode.SAME_COLOUR, blue.code());

        assertEquals(ReasonCode.SAME_ITEM, rule.judge(jeans, jeans).code());
    }

    @Test
    void denimOfAnotherColourIsNotNeutral() {
        Verdict v = rule.judge(denim("jeans", Colour.RED), item("top", Colour.GREEN));
        assertFalse(v.goes());
        assertEquals(ReasonCode.NOT_FRIENDS, v.code());
    }
}
