package wardrobe.domain.outfit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.outfit.OutfitProblem.TwoOfAKind;

/** The same item listed twice is a problem for every type, accessories included (AUTO-20261127-2). */
class OutfitCheckRepeatedItemTest {

    @Test
    void oneAccessoryListedTwiceIsAProblem() {
        Item bag = OutfitCheckTest.item("bag", ItemType.ACCESSORY);
        List<OutfitProblem> problems = OutfitCheckTest.check(OutfitCheckTest.ALL_GO, bag,
                OutfitCheckTest.item("t", ItemType.TOP), bag);
        assertEquals(List.of(new TwoOfAKind(ItemType.ACCESSORY, bag, bag)), problems);
        assertTrue(problems.get(0).message().contains("test bag is listed twice"), problems.get(0).message());
    }

    @Test
    void twoDifferentAccessoriesAreNotAProblem() {
        assertEquals(List.of(), OutfitCheckTest.check(OutfitCheckTest.ALL_GO,
                OutfitCheckTest.item("bag", ItemType.ACCESSORY), OutfitCheckTest.item("belt", ItemType.ACCESSORY)));
    }
}
