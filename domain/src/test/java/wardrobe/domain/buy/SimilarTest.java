package wardrobe.domain.buy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.buy.BuyItems.candidate;
import static wardrobe.domain.buy.BuyItems.owned;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

class SimilarTest {

    private static final Candidate NAVY_TOP = candidate(ItemType.TOP, Colour.NAVY, Formality.CASUAL);

    @Test
    void sameTypeFamilyAndFormalityIsSimilar() {
        Item grey = owned("grey", ItemType.TOP, Colour.GREY, Formality.CASUAL);
        assertEquals(List.of(grey), Similar.to(NAVY_TOP, List.of(grey)));
    }

    @Test
    void anotherTypeIsNotSimilar() {
        assertTrue(Similar.to(NAVY_TOP, List.of(owned("b", ItemType.BOTTOM, Colour.NAVY, Formality.CASUAL)))
                .isEmpty());
    }

    @Test
    void anotherFamilyIsNotSimilar() {
        assertTrue(Similar.to(NAVY_TOP, List.of(owned("w", ItemType.TOP, Colour.WHITE, Formality.CASUAL)))
                .isEmpty());
    }

    @Test
    void anotherFormalityIsNotSimilar() {
        assertTrue(Similar.to(NAVY_TOP, List.of(owned("f", ItemType.TOP, Colour.NAVY, Formality.SMART_CASUAL)))
                .isEmpty());
    }

    @Test
    void anItemInTheWashIsStillOwned() {
        Item washing = owned("wash", ItemType.TOP, Colour.NAVY, Formality.CASUAL, ItemStatus.IN_WASH);
        assertEquals(List.of(washing), Similar.to(NAVY_TOP, List.of(washing)));
    }

    @Test
    void navyIsLikeBlackButNotLikeBlue() {
        Item black = owned("black", ItemType.TOP, Colour.BLACK, Formality.CASUAL);
        Item blue = owned("blue", ItemType.TOP, Colour.BLUE, Formality.CASUAL);
        assertEquals(List.of(black), Similar.to(NAVY_TOP, List.of(blue, black)));
    }

    @Test
    void anOwnedItemOfUnknownColourIsNeverSimilar() {
        for (Colour colour : Colour.values()) {
            if (colour == Colour.UNKNOWN) {
                continue;
            }
            Candidate c = candidate(ItemType.TOP, colour, Formality.CASUAL);
            assertTrue(Similar.to(c, List.of(owned("u", ItemType.TOP, Colour.UNKNOWN, Formality.CASUAL)))
                    .isEmpty(), colour.name());
        }
    }

    @Test
    void similarItemsComeInCatalogueOrder() {
        Item a = owned("a", ItemType.TOP, Colour.BROWN, Formality.CASUAL);
        Item other = owned("x", ItemType.TOP, Colour.RED, Formality.CASUAL);
        Item b = owned("b", ItemType.TOP, Colour.BLACK, Formality.CASUAL, ItemStatus.ON_TRIP);
        Item c = owned("c", ItemType.TOP, Colour.GREY, Formality.CASUAL);
        assertEquals(List.of(a, b, c), Similar.to(NAVY_TOP, List.of(a, other, b, c)));
        assertEquals(List.of(c, b, a), Similar.to(NAVY_TOP, List.of(c, b, other, a)));
    }

    @Test
    void everyColourHasAFamily() {
        for (Colour colour : Colour.values()) {
            assertNotNull(ColourFamily.of(colour), colour.name());
        }
        assertEquals(ColourFamily.UNKNOWN, ColourFamily.of(Colour.UNKNOWN));
        for (Colour colour : Colour.values()) {
            if (colour != Colour.UNKNOWN) {
                assertTrue(ColourFamily.of(colour) != ColourFamily.UNKNOWN, colour.name());
            }
        }
    }

    @Test
    void candidateRefusesUnknownFields() {
        Set<Season> summer = Set.of(Season.SUMMER);
        IllegalArgumentException colour = assertThrows(IllegalArgumentException.class, () -> new Candidate(
                Optional.empty(), ItemType.TOP, Colour.UNKNOWN, Pattern.PLAIN, Fabric.COTTON, summer, Formality.CASUAL));
        assertTrue(colour.getMessage().contains("colour"));
        IllegalArgumentException pattern = assertThrows(IllegalArgumentException.class, () -> new Candidate(
                Optional.empty(), ItemType.TOP, Colour.RED, Pattern.UNKNOWN, Fabric.COTTON, summer, Formality.CASUAL));
        assertTrue(pattern.getMessage().contains("pattern"));
        IllegalArgumentException fabric = assertThrows(IllegalArgumentException.class, () -> new Candidate(
                Optional.empty(), ItemType.TOP, Colour.RED, Pattern.PLAIN, Fabric.UNKNOWN, summer, Formality.CASUAL));
        assertTrue(fabric.getMessage().contains("fabric"));
        assertThrows(IllegalArgumentException.class, () -> new Candidate(
                Optional.empty(), ItemType.TOP, Colour.RED, Pattern.PLAIN, Fabric.COTTON, Set.of(), Formality.CASUAL));
    }

    @Test
    void asItemKeepsTheCard() {
        Item item = NAVY_TOP.asItem();
        assertEquals(Candidate.ID, item.id());
        assertEquals("candidate:new", item.id().value());
        assertEquals("striped shirt idea", item.name());
        assertEquals(ItemType.TOP, item.type());
        assertEquals(Colour.NAVY, item.colour());
        assertEquals(Pattern.STRIPED, item.pattern());
        assertEquals(Fabric.LINEN, item.fabric());
        assertEquals(Set.of(Season.SUMMER, Season.SPRING), item.seasons());
        assertEquals(Formality.CASUAL, item.formality());
        assertEquals(ItemStatus.CLEAN, item.status());
    }

    @Test
    void asItemWithoutANameIsCalledCandidate() {
        Candidate unnamed = new Candidate(Optional.empty(), ItemType.SHOES, Colour.WHITE, Pattern.PLAIN,
                Fabric.LEATHER, Set.of(Season.SPRING), Formality.SPORT);
        assertEquals("Candidate", unnamed.asItem().name());
    }
}
