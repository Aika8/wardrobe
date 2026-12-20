package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/**
 * AUTO-20261210-15: an item name has 1–{@value ConfirmCard#MAX_NAME} code points after trimming and no control
 * character; a longer name, or one with a line break or a tab inside, is refused, never cut. The check comes after the
 * unknown fields, so an incomplete card is still reported as incomplete first.
 */
class ConfirmCardNameTest {

    private static final ItemId ID = new ItemId("coat-1");

    private static CardDraft draft(String name) {
        return new CardDraft(Optional.of(name), Optional.of(ItemType.OUTERWEAR), Colour.NAVY, Pattern.PLAIN,
                Fabric.WOOL, EnumSet.of(Season.WINTER), Optional.of(Formality.SMART_CASUAL));
    }

    private static void assertRefused(Corrections corrections) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ConfirmCard.confirm(ID, CardDraft.unknown(), corrections));
        assertTrue(e.getMessage().startsWith("name:"), e.getMessage());
    }

    private static Corrections complete(String name) {
        return Corrections.none().withName(name).withType(ItemType.OUTERWEAR).withColour(Colour.NAVY)
                .withPattern(Pattern.PLAIN).withFabric(Fabric.WOOL).withSeasons(EnumSet.of(Season.WINTER))
                .withFormality(Formality.SMART_CASUAL);
    }

    @Test
    void theLimitIs80() {
        assertEquals(80, ConfirmCard.MAX_NAME);
    }

    @Test
    void aCyrillicNameOf80CodePointsIsConfirmed() {
        String name = "ё".repeat(80);
        assertEquals(80, name.codePointCount(0, name.length()));

        assertEquals(name, ConfirmCard.confirm(ID, draft(name), Corrections.none()).name());
        assertEquals(name, ConfirmCard.confirm(ID, CardDraft.unknown(), complete(name)).name());
    }

    @Test
    void eightyEmojiAreEightyCharactersNotOneHundredSixty() {
        String name = "👗".repeat(80);
        assertEquals(160, name.length());

        assertEquals(name, ConfirmCard.confirm(ID, CardDraft.unknown(), complete(name)).name());
    }

    @Test
    void spacesAroundTheNameDoNotCount() {
        String name = "  " + "ж".repeat(80) + "\n";

        assertEquals("ж".repeat(80), ConfirmCard.confirm(ID, CardDraft.unknown(), complete(name)).name());
    }

    @Test
    void eightyOneCodePointsAreRefused() {
        assertRefused(complete("ё".repeat(81)));
    }

    @Test
    void aLongNameFromTheDraftIsRefusedToo() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ConfirmCard.confirm(ID, draft("a".repeat(500)), Corrections.none()));
        assertTrue(e.getMessage().startsWith("name:"), e.getMessage());
    }

    @Test
    void aNewlineInsideIsRefused() {
        assertRefused(complete("Wool\ncoat"));
    }

    @Test
    void aTabInsideIsRefused() {
        assertRefused(complete("Wool\tcoat"));
    }

    @Test
    void anIncompleteCardIsStillIncompleteFirst() {
        IncompleteCard e = assertThrows(IncompleteCard.class,
                () -> ConfirmCard.confirm(ID, CardDraft.unknown(), Corrections.none().withName("a".repeat(500))));

        assertEquals(List.of("type", "colour", "pattern", "fabric", "seasons", "formality"), e.keys());
    }
}
