package wardrobe.domain.buy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.buy.GapItems.SEED;
import static wardrobe.domain.buy.GapItems.describe;
import static wardrobe.domain.buy.GapItems.item;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;

class GapsTest {

    @Test
    void theSeedLacksSmartShoesAndBusinessShoes() {
        List<Gap> gaps = Gaps.find(SEED);

        assertEquals(List.of("SHOES/SMART_CASUAL (Green dress)", "SHOES/BUSINESS (White shirt)"), describe(gaps));
        assertEquals("no SHOES that go with BUSINESS (e.g. White shirt)", gaps.get(1).message());
    }

    @Test
    void businessShoesCloseBothGaps() {
        List<Item> owned = new ArrayList<>(SEED);
        owned.add(item("black-shoes", ItemType.SHOES, Formality.BUSINESS));

        assertTrue(Gaps.find(owned).isEmpty());
    }

    @Test
    void anEmptyWardrobeHasNoGaps() {
        assertTrue(Gaps.find(List.of()).isEmpty());
    }

    @Test
    void aSingleTopLacksABottomAndShoes() {
        Item top = item("top", ItemType.TOP, Formality.CASUAL);

        assertEquals(List.of("BOTTOM/CASUAL (test top)", "SHOES/CASUAL (test top)"), describe(Gaps.find(List.of(top))));
    }

    @Test
    void oneGapPerSlotAndFormalityKeepsTheFirstExample() {
        Item first = item("first", ItemType.DRESS, Formality.FORMAL);
        Item second = item("second", ItemType.DRESS, Formality.FORMAL);

        List<Gap> gaps = Gaps.find(List.of(first, second));

        assertEquals(1, gaps.size());
        assertEquals(first, gaps.get(0).example());
    }

    @Test
    void outerwearAndAccessoriesNeitherNeedNorCauseGaps() {
        Item coat = item("coat", ItemType.OUTERWEAR, Formality.FORMAL);
        Item scarf = item("scarf", ItemType.ACCESSORY, Formality.SPORT);

        assertTrue(Gaps.find(List.of(coat, scarf)).isEmpty());
    }

    @Test
    void aSingleBottomLacksATopAndShoes() {
        Item bottom = item("bottom", ItemType.BOTTOM, Formality.CASUAL);

        assertEquals(List.of("TOP/CASUAL (test bottom)", "SHOES/CASUAL (test bottom)"),
                describe(Gaps.find(List.of(bottom))));
    }

    @Test
    void gapsAreOrderedByFormalityThenSlot() {
        Item bottom = item("bottom", ItemType.BOTTOM, Formality.CASUAL);
        Item top = item("top", ItemType.TOP, Formality.BUSINESS);

        assertEquals(List.of("TOP/CASUAL (test bottom)", "SHOES/CASUAL (test bottom)", "BOTTOM/BUSINESS (test top)",
                "SHOES/BUSINESS (test top)"), describe(Gaps.find(List.of(top, bottom))));
    }
}
