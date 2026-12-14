package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static wardrobe.domain.suggest.SuggestItems.YES;
import static wardrobe.domain.suggest.SuggestItems.id;
import static wardrobe.domain.suggest.SuggestItems.ids;
import static wardrobe.domain.suggest.SuggestItems.item;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;

/** {@code missing} with the anchor in mind (AUTO-20261129-3). */
class SuggestMissingAnchorTest {

    private static SuggestRequest anchored(String anchor) {
        return new SuggestRequest(20, Optional.of(id(anchor)), Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void aBottomAnchorWithADressButNoTopIsMissingTheTop() {
        List<Item> catalogue = List.of(item("b", ItemType.BOTTOM), item("d", ItemType.DRESS),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("b"));

        assertEquals(List.of(), result.suggestions());
        assertEquals(List.of(ItemType.TOP), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aTopAnchorWithADressButNoBottomIsMissingTheBottom() {
        List<Item> catalogue = List.of(item("t", ItemType.TOP), item("d", ItemType.DRESS),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("t"));

        assertEquals(List.of(ItemType.BOTTOM), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aDressAnchorMissesNothingForTheBody() {
        List<Item> catalogue = List.of(item("d", ItemType.DRESS), item("t", ItemType.TOP));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("d"));

        assertEquals(List.of(ItemType.SHOES), result.missing());
    }

    @Test
    void aShoesAnchorKeepsTheBodyFree() {
        List<Item> catalogue = List.of(item("s", ItemType.SHOES), item("d", ItemType.DRESS));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("s"));

        assertEquals(List.of(), result.missing());
        assertEquals(List.of("d+s"), ids(result));
    }
}
