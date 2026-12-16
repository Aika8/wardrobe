package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Formality;
import wardrobe.domain.Season;

/**
 * AUTO-20261203-3: American spellings ({@code color}, {@code gray}, {@code fall}) and a formality written with a
 * space or a hyphen are the card words of docs/cards.md; nothing else is matched loosely.
 */
class CardParserSpellingTest {

    @Test
    void theAmericanColourKeyAndGreyAreReadWithoutDoubt() {
        ParsedCard card = CardParser.read("color: gray\n");

        assertEquals(Colour.GREY, card.draft().colour());
        assertTrue(card.doubts().stream().noneMatch(doubt -> doubt.key().equals("colour")), card.doubts().toString());
    }

    @Test
    void fallIsAutumnAndIsNotCountedTwice() {
        assertEquals(Set.of(Season.AUTUMN), CardParser.parse("seasons: autumn, fall\n").seasons());
    }

    @Test
    void fallReadsAlongsideOtherSeasons() {
        assertEquals(Set.of(Season.WINTER, Season.AUTUMN), CardParser.parse("seasons: fall, winter\n").seasons());
    }

    @ParameterizedTest
    @ValueSource(strings = {"smart casual", "Smart-casual", "SMART CASUAL", "smart_casual"})
    void smartCasualWithASpaceOrAHyphenIsSmartCasual(String value) {
        ParsedCard card = CardParser.read("formality: " + value + "\n");

        assertEquals(Optional.of(Formality.SMART_CASUAL), card.draft().formality(), value);
        assertTrue(card.doubts().stream().noneMatch(doubt -> doubt.key().equals("formality")), value);
    }

    @Test
    void colourAndColorLinesWithDifferentSpellingsConflict() {
        ParsedCard card = CardParser.read("colour: grey\ncolor: gray\n");

        assertEquals(Colour.UNKNOWN, card.draft().colour());
        List<Doubt> colour = card.doubts().stream().filter(doubt -> doubt.key().equals("colour")).toList();
        assertEquals(List.of(new Doubt("colour", "grey | gray", Doubt.Why.CONFLICTING)), colour);
    }

    @Test
    void aNearColourWordStaysUnknown() {
        ParsedCard card = CardParser.read("colour: greyish\n");

        assertEquals(Colour.UNKNOWN, card.draft().colour());
        assertTrue(card.doubts().contains(new Doubt("colour", "greyish", Doubt.Why.UNREADABLE)), card.doubts().toString());
    }

    @Test
    void seasonsJoinedBySlashStayUnknown() {
        ParsedCard card = CardParser.read("seasons: autumn/winter\n");

        assertEquals(Set.of(), card.draft().seasons());
        assertTrue(card.doubts().contains(new Doubt("seasons", "autumn/winter", Doubt.Why.UNREADABLE)),
                card.doubts().toString());
    }

    @Test
    void theWholeReportedCardIsRead() {
        ParsedCard card = CardParser.read("type: top\ncolor: gray\npattern: plain\nfabric: cotton\n"
                + "seasons: autumn, winter, fall\nformality: smart casual\nname: Grey top\n");

        assertEquals(Colour.GREY, card.draft().colour());
        assertEquals(Set.of(Season.WINTER, Season.AUTUMN), card.draft().seasons());
        assertEquals(Optional.of(Formality.SMART_CASUAL), card.draft().formality());
        assertEquals(List.of(), card.doubts());
    }
}
