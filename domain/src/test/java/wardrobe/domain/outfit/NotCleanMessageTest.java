package wardrobe.domain.outfit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Locale;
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
import wardrobe.domain.match.Verdict;
import wardrobe.domain.outfit.OutfitProblem.NotClean;

/** {@link NotClean#message()} says where the item is, not that it is dirty. Items are invented. */
class NotCleanMessageTest {

    static Item item(String name, ItemStatus status) {
        return new Item(new ItemId("c1"), name, ItemType.OUTERWEAR, Colour.BEIGE, Pattern.PLAIN, Fabric.WOOL,
                Set.of(Season.AUTUMN), Formality.CASUAL, status);
    }

    @Test
    void eachStatusSaysWhereTheItemIs() {
        assertEquals("Long coat is in the wash", new NotClean(item("Long coat", ItemStatus.IN_WASH)).message());
        assertEquals("Long coat is in repair", new NotClean(item("Long coat", ItemStatus.IN_REPAIR)).message());
        assertEquals("Long coat is away on a trip", new NotClean(item("Long coat", ItemStatus.ON_TRIP)).message());
    }

    @Test
    void cleanCannotHappenButStillReadsPlainly() {
        assertEquals("Long coat is not available", new NotClean(item("Long coat", ItemStatus.CLEAN)).message());
    }

    @Test
    void noStatusSaysNotCleanOrShowsAnEnumName() {
        for (ItemStatus status : ItemStatus.values()) {
            String text = new NotClean(item("Long coat", status)).message();
            assertFalse(text.toLowerCase(Locale.ROOT).contains("not clean"), text);
            for (ItemStatus any : ItemStatus.values()) {
                assertFalse(text.contains(any.name()), text);
            }
        }
    }

    @Test
    void theOutfitCheckProblemCarriesTheSameText() {
        Item coat = item("Long coat", ItemStatus.IN_REPAIR);
        List<OutfitProblem> problems = OutfitCheck.check(new Outfit(List.of(coat)), (a, b) -> Verdict.yes("goes"));
        assertEquals(List.of("Long coat is in repair"), problems.stream().map(OutfitProblem::message).toList());
    }
}
