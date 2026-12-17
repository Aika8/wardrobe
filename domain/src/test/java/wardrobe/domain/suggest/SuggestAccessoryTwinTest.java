package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.suggest.SuggestItems.ids;
import static wardrobe.domain.suggest.SuggestItems.item;
import static wardrobe.domain.suggest.SuggestItems.withColour;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.outfit.Outfit;

/** AUTO-20261205-2: a suggestion list never spends a slot on «the same clothes, plus or minus an accessory». */
class SuggestAccessoryTwinTest {

    private static final Item SHIRT = item("shirt", ItemType.TOP);
    private static final Item TROUSERS = withColour(item("trousers", ItemType.BOTTOM), Colour.NAVY);
    private static final Item SHOES = withColour(item("shoes", ItemType.SHOES), Colour.BLACK);
    private static final Item BELT = withColour(item("belt", ItemType.ACCESSORY), Colour.BROWN);

    private static SuggestRequest request(int limit) {
        return new SuggestRequest(limit, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static Set<ItemId> clothes(Suggestion s) {
        return RepeatCheck.clothes(s.outfit().items());
    }

    @Test
    void theSameClothesWithAndWithoutABeltAreOfferedOnce() {
        SuggestResult result = Suggest.standard().suggest(List.of(SHIRT, TROUSERS, SHOES, BELT), request(3));

        List<String> got = ids(result);
        assertFalse(got.contains("shirt+trousers+shoes") && got.contains("shirt+trousers+shoes+belt"), got.toString());
        assertEquals(1, got.size(), got.toString());

        // the one kept is the one that ranks higher of the two twins
        List<Ranked> twins = Ranking.rank(List.of(
                new Outfit(List.of(SHIRT, TROUSERS, SHOES)), new Outfit(List.of(SHIRT, TROUSERS, SHOES, BELT))));
        assertEquals(ids(twins.get(0).outfit()), got.get(0));
    }

    @Test
    void withASecondTopTheSecondSlotHasOtherClothes() {
        Item blouse = withColour(item("blouse", ItemType.TOP), Colour.BLUE);
        SuggestResult result = Suggest.standard().suggest(List.of(SHIRT, blouse, TROUSERS, SHOES, BELT),
                request(3));

        List<Suggestion> s = result.suggestions();
        assertTrue(s.size() >= 2, ids(result).toString());
        assertNotEquals(clothes(s.get(0)), clothes(s.get(1)), ids(result).toString());
        long distinct = s.stream().map(SuggestAccessoryTwinTest::clothes).distinct().count();
        assertEquals(s.size(), distinct, ids(result).toString());
    }

    @Test
    void outfitsThatDifferOnlyInShoesAreBothOffered() {
        Item boots = withColour(item("boots", ItemType.SHOES), Colour.BROWN);
        SuggestResult result = Suggest.standard().suggest(List.of(SHIRT, TROUSERS, SHOES, boots), request(3));

        List<Set<ItemId>> got = result.suggestions().stream().map(SuggestAccessoryTwinTest::clothes).toList();
        assertTrue(got.contains(Set.of(SHIRT.id(), TROUSERS.id(), SHOES.id())), ids(result).toString());
        assertTrue(got.contains(Set.of(SHIRT.id(), TROUSERS.id(), boots.id())), ids(result).toString());
    }

    @Test
    void theFilterKeepsOrderTheFirstTwinAndAccessoryOnlyOutfits() {
        Ranked plain = new Ranked(new Outfit(List.of(SHIRT, TROUSERS, SHOES)), 0, List.of());
        Item scarf = item("scarf", ItemType.ACCESSORY);
        Ranked onlyBelt = new Ranked(new Outfit(List.of(BELT)), 0, List.of());
        Ranked belted = new Ranked(new Outfit(List.of(SHIRT, TROUSERS, SHOES, BELT)), 0, List.of());
        Ranked onlyScarf = new Ranked(new Outfit(List.of(scarf)), 0, List.of());
        Ranked onlyBeltAgain = new Ranked(new Outfit(List.of(BELT, scarf)), 0, List.of());

        assertEquals(List.of(plain, onlyBelt, onlyScarf, onlyBeltAgain),
                Suggest.withoutAccessoryTwins(List.of(plain, onlyBelt, belted, onlyScarf, onlyBeltAgain)));
        // whichever twin comes first in the ranking is the one kept
        assertEquals(List.of(belted, onlyScarf), Suggest.withoutAccessoryTwins(List.of(belted, onlyScarf, plain)));
    }
}
