package wardrobe.domain.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/**
 * An accessory's formality is judged like any item's (intent 01, invariant 4): a casual scarf with office trousers
 * is a clash on purpose. See DECISIONS.md, AUTO-20261211-8.
 */
class FormalityAccessoryTest {

    final FormalityRule rule = new FormalityRule();

    static Item scarf(Formality formality) {
        return new Item(new ItemId("scarf"), "test checked wool scarf", ItemType.ACCESSORY, Colour.GREY, Pattern.CHECKED,
                Fabric.WOOL, Set.of(Season.WINTER), formality, ItemStatus.CLEAN);
    }

    static Item officeTrousers() {
        return new Item(new ItemId("trousers"), "test grey wool trousers", ItemType.BOTTOM, Colour.GREY, Pattern.PLAIN,
                Fabric.WOOL, Set.of(Season.WINTER), Formality.BUSINESS, ItemStatus.CLEAN);
    }

    @Test
    void aCasualScarfWithBusinessTrousersIsAFormalityClashBothWaysRound() {
        Item scarf = scarf(Formality.CASUAL);
        Item trousers = officeTrousers();
        for (Verdict v : new Verdict[] {rule.judge(scarf, trousers), rule.judge(trousers, scarf)}) {
            assertFalse(v.goes(), v.reason());
            assertEquals(ReasonCode.STEPS_APART, v.code(), v.reason());
        }
    }

    @Test
    void aSmartCasualScarfWithBusinessTrousersGoes() {
        Item scarf = scarf(Formality.SMART_CASUAL);
        Item trousers = officeTrousers();
        for (Verdict v : new Verdict[] {rule.judge(scarf, trousers), rule.judge(trousers, scarf)}) {
            assertTrue(v.goes(), v.reason());
            assertEquals(ReasonCode.CLOSE_ENOUGH, v.code(), v.reason());
        }
    }
}
