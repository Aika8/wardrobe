package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

/** AUTO-20261206-10: Russian keys of a card answer are read as the English keys of docs/cards.md. */
class CardParserRussianKeysTest {

    @Test
    void anAnswerWhollyInRussianGivesTheWholeCardWithoutDoubt() {
        ParsedCard card = CardParser.read("""
                тип: верх
                цвет: белый
                узор: однотонный
                ткань: хлопок
                сезоны: лето
                формальность: повседневный
                название: Футболка
                """);

        CardDraft draft = card.draft();
        assertEquals(Optional.of(ItemType.TOP), draft.type());
        assertEquals(Colour.WHITE, draft.colour());
        assertEquals(Pattern.PLAIN, draft.pattern());
        assertEquals(Fabric.COTTON, draft.fabric());
        assertEquals(Set.of(Season.SUMMER), draft.seasons());
        assertEquals(Optional.of(Formality.CASUAL), draft.formality());
        assertEquals(Optional.of("Футболка"), draft.name());
        assertEquals(List.of(), card.doubts());
    }

    @Test
    void aCapitalisedRussianKeyIsRead() {
        assertEquals(Colour.WHITE, CardParser.read("Цвет: белый\n").draft().colour());
    }

    @Test
    void theOtherRussianWordsForAKeyAreRead() {
        CardDraft draft = CardParser.read("рисунок: однотонный\nматериал: хлопок\nсезон: зима\n").draft();

        assertEquals(Pattern.PLAIN, draft.pattern());
        assertEquals(Fabric.COTTON, draft.fabric());
        assertEquals(Set.of(Season.WINTER), draft.seasons());
    }

    @Test
    void aRussianAndAnEnglishColourInOneAnswerConflictUnderTheEnglishKey() {
        ParsedCard card = CardParser.read("цвет: белый\ncolour: black\n");

        assertEquals(Colour.UNKNOWN, card.draft().colour());
        assertTrue(card.doubts().contains(new Doubt("colour", "белый | black", Doubt.Why.CONFLICTING)),
                card.doubts().toString());
    }

    @Test
    void styleIsNotAKey() {
        ParsedCard card = CardParser.read("стиль: деловой\n");

        assertEquals(Optional.empty(), card.draft().formality());
        assertTrue(card.doubts().contains(new Doubt("formality", "", Doubt.Why.MISSING)), card.doubts().toString());
    }

    @Test
    void doubtsKeepTheEnglishKeys() {
        ParsedCard card = CardParser.read("цвет: голубоватый\n");

        assertTrue(card.doubts().stream().allMatch(doubt -> Set.of(
                "name", "type", "colour", "pattern", "fabric", "seasons", "formality").contains(doubt.key())),
                card.doubts().toString());
        assertTrue(card.doubts().stream().anyMatch(doubt -> doubt.key().equals("colour")
                && doubt.why() == Doubt.Why.UNREADABLE), card.doubts().toString());
    }
}
