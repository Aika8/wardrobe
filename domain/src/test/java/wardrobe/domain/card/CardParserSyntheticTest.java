package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;

/**
 * AUTO-20261206-11: the fibres polyester, acrylic and nylon (English or Russian) are fabric SYNTHETIC by definition;
 * viscose and blends stay unknown with a doubt, as any word that is not a card word.
 */
class CardParserSyntheticTest {

    @ParameterizedTest
    @ValueSource(strings = {"polyester", "Acrylic", "nylon", "NYLON", "полиэстер", "акрил", "Нейлон",
            "synthetic", "синтетика"})
    void aSyntheticFibreIsSyntheticWithoutDoubt(String value) {
        ParsedCard card = CardParser.read("fabric: " + value + "\n");

        assertEquals(Fabric.SYNTHETIC, card.draft().fabric(), value);
        assertTrue(card.doubts().stream().noneMatch(doubt -> doubt.key().equals("fabric")), value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"viscose", "вискоза", "cotton, polyester", "polyester blend", "elastane"})
    void viscoseAndBlendsStayUnknownWithAnUnreadableDoubt(String value) {
        ParsedCard card = CardParser.read("fabric: " + value + "\n");

        assertEquals(Fabric.UNKNOWN, card.draft().fabric(), value);
        List<Doubt> fabric = card.doubts().stream().filter(doubt -> doubt.key().equals("fabric")).toList();
        assertEquals(List.of(new Doubt("fabric", value, Doubt.Why.UNREADABLE)), fabric, value);
    }

    @ParameterizedTest
    @ValueSource(strings = {"polyester", "nylon", "acrylic"})
    void aFibreWordIsNotAColour(String value) {
        ParsedCard card = CardParser.read("colour: " + value + "\n");

        assertEquals(Colour.UNKNOWN, card.draft().colour(), value);
        assertEquals(List.of(new Doubt("colour", value, Doubt.Why.UNREADABLE)),
                card.doubts().stream().filter(doubt -> doubt.key().equals("colour")).toList(), value);
    }
}
