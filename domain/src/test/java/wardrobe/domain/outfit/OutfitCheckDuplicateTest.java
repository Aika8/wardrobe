package wardrobe.domain.outfit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import wardrobe.domain.match.CombinationRule;
import wardrobe.domain.match.Verdict;
import wardrobe.domain.outfit.OutfitProblem.TwoOfAKind;

/** The same item listed twice in an outfit (AUTO-20261127-2). Items are invented (no brands, no real things). */
class OutfitCheckDuplicateTest {

    private static final CombinationRule ALL_GO = (a, b) -> Verdict.yes("goes");

    private static Item item(String id, ItemType type) {
        return new Item(new ItemId(id), "test " + id, type, Colour.BLACK, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.CLEAN);
    }

    private static List<OutfitProblem> check(Item... items) {
        return OutfitCheck.check(new Outfit(List.of(items)), ALL_GO);
    }

    @Test
    void theSameAccessoryListedTwiceIsOneTwoOfAKind() {
        Item scarf = item("scarf", ItemType.ACCESSORY);

        List<OutfitProblem> problems = check(scarf, scarf);

        assertEquals(1, problems.size(), problems.toString());
        TwoOfAKind twice = assertInstanceOf(TwoOfAKind.class, problems.get(0));
        assertEquals(ItemType.ACCESSORY, twice.type());
        assertSame(scarf, twice.a());
        assertSame(scarf, twice.b());
        assertTrue(twice.message().contains("listed twice"), twice.message());
    }

    @Test
    void twoDifferentAccessoriesAreFine() {
        assertEquals(List.of(), check(item("scarf", ItemType.ACCESSORY), item("belt", ItemType.ACCESSORY)));
    }

    @Test
    void theSameTopListedTwiceIsStillOneTwoOfAKind() {
        Item top = item("top", ItemType.TOP);

        List<OutfitProblem> problems = check(top, top);

        assertEquals(List.of(new TwoOfAKind(ItemType.TOP, top, top)), problems);
        assertTrue(problems.get(0).message().contains("listed twice"), problems.get(0).message());
    }
}
