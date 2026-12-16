package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static wardrobe.domain.suggest.SuggestItems.YES;
import static wardrobe.domain.suggest.SuggestItems.item;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemType;

/**
 * {@link SuggestResult#missing()} names alternatives, not a shopping list: TOP or BOTTOM next to DRESS means
 * «верх и низ или платье». A body is either a dress or a top and a bottom, so neither half is missing when the
 * other way is there. DECISIONS.md, AUTO-20261203-5.
 */
class SuggestMissingAlternativesTest {
    private static SuggestRequest request() {
        return new SuggestRequest(3, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void aLoneBottomListsTheTopAndTheDressAsAlternatives() {
        SuggestResult result = new Suggest(YES).suggest(List.of(item("b", ItemType.BOTTOM)), request());

        assertEquals(List.of(ItemType.TOP, ItemType.DRESS, ItemType.SHOES), result.missing());
    }

    @Test
    void aDressWithShoesLacksNothingThoughThereIsNoTopOrBottom() {
        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("d", ItemType.DRESS), item("s", ItemType.SHOES)), request());

        assertEquals(List.of(), result.missing());
    }

    @Test
    void aTopAndABottomWithShoesLackNothingThoughThereIsNoDress() {
        SuggestResult result = new Suggest(YES).suggest(
                List.of(item("t", ItemType.TOP), item("b", ItemType.BOTTOM), item("s", ItemType.SHOES)), request());

        assertEquals(List.of(), result.missing());
    }
}
