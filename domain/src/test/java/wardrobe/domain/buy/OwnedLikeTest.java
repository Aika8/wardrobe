package wardrobe.domain.buy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.buy.BuyItems.owned;

import java.util.List;
import java.util.Optional;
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

class OwnedLikeTest {

    private static final Item NAVY_TOP = owned("navy-top", ItemType.TOP, Colour.NAVY, Formality.CASUAL);

    @Test
    void theItemItselfIsNeverCounted() {
        assertEquals(Optional.of(List.of()), OwnedLike.of(NAVY_TOP.id(), List.of(NAVY_TOP)));
    }

    @Test
    void twoSimilarItemsAreFoundInCatalogueOrder() {
        Item black = owned("black-top", ItemType.TOP, Colour.BLACK, Formality.CASUAL);
        Item white = owned("white-top", ItemType.TOP, Colour.WHITE, Formality.CASUAL);
        Item grey = owned("grey-top", ItemType.TOP, Colour.GREY, Formality.CASUAL, ItemStatus.IN_WASH);
        List<Item> catalogue = List.of(black, NAVY_TOP, white, grey);

        assertEquals(Optional.of(List.of(black, grey)), OwnedLike.of(NAVY_TOP.id(), catalogue));
    }

    @Test
    void theAnswerIsSimilarsOwn() {
        Item black = owned("black-top", ItemType.TOP, Colour.BLACK, Formality.CASUAL);
        Item trousers = owned("navy-bottom", ItemType.BOTTOM, Colour.NAVY, Formality.CASUAL);
        List<Item> catalogue = List.of(NAVY_TOP, black, trousers);
        Candidate candidate = Candidate.of(NAVY_TOP).orElseThrow();

        assertEquals(Optional.of(Similar.to(candidate, List.of(black, trousers))),
                OwnedLike.of(NAVY_TOP.id(), catalogue));
    }

    @Test
    void noneWhenNothingIsLikeIt() {
        List<Item> catalogue = List.of(NAVY_TOP,
                owned("navy-bottom", ItemType.BOTTOM, Colour.NAVY, Formality.CASUAL),
                owned("red-top", ItemType.TOP, Colour.RED, Formality.CASUAL),
                owned("navy-business", ItemType.TOP, Colour.NAVY, Formality.BUSINESS));

        assertEquals(Optional.of(List.of()), OwnedLike.of(NAVY_TOP.id(), catalogue));
    }

    @Test
    void anUnknownColourGivesNoAnswer() {
        Item unknown = owned("unknown-top", ItemType.TOP, Colour.UNKNOWN, Formality.CASUAL);
        List<Item> catalogue = List.of(unknown, NAVY_TOP);

        assertEquals(Optional.empty(), OwnedLike.of(unknown.id(), catalogue));
    }

    @Test
    void anUnknownPatternOrFabricGivesNoAnswer() {
        Item unknownPattern = card("unknown-pattern", Pattern.UNKNOWN, Fabric.COTTON);
        Item unknownFabric = card("unknown-fabric", Pattern.PLAIN, Fabric.UNKNOWN);
        List<Item> catalogue = List.of(NAVY_TOP, unknownPattern, unknownFabric);

        assertEquals(Optional.empty(), OwnedLike.of(unknownPattern.id(), catalogue));
        assertEquals(Optional.empty(), OwnedLike.of(unknownFabric.id(), catalogue));
    }

    @Test
    void anUnknownIdThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> OwnedLike.of(new ItemId("nobody"), List.of(NAVY_TOP)));
    }

    @Test
    void theCandidateOfAnItemKeepsItsCard() {
        Candidate candidate = Candidate.of(NAVY_TOP).orElseThrow();

        assertEquals(Optional.of(NAVY_TOP.name()), candidate.name());
        assertEquals(NAVY_TOP.type(), candidate.type());
        assertEquals(NAVY_TOP.colour(), candidate.colour());
        assertEquals(NAVY_TOP.pattern(), candidate.pattern());
        assertEquals(NAVY_TOP.fabric(), candidate.fabric());
        assertEquals(NAVY_TOP.seasons(), candidate.seasons());
        assertEquals(NAVY_TOP.formality(), candidate.formality());
        assertTrue(Candidate.of(owned("u", ItemType.TOP, Colour.UNKNOWN, Formality.CASUAL)).isEmpty());
    }

    private static Item card(String id, Pattern pattern, Fabric fabric) {
        return new Item(new ItemId(id), "card " + id, ItemType.TOP, Colour.NAVY, pattern, fabric,
                Set.of(Season.SPRING), Formality.CASUAL, ItemStatus.CLEAN);
    }
}
