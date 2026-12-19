package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import wardrobe.domain.ItemType;
import wardrobe.domain.card.Doubt.Why;

/** AUTO-20261208-5: the garment words a model uses for ordinary items are read; the ambiguous ones still are not. */
class CardParserMoreGarmentsTest {

    private static List<Doubt> typeDoubts(ParsedCard card) {
        return card.doubts().stream().filter(doubt -> doubt.key().equals("type")).toList();
    }

    @ParameterizedTest(name = "type: {0} → {1}")
    @CsvSource({
        "tops, TOP", "tee, TOP", "tees, TOP", "turtleneck, TOP", "turtlenecks, TOP",
        "топ, TOP", "топы, TOP", "водолазка, TOP", "водолазки, TOP",
        "leggings, BOTTOM", "joggers, BOTTOM", "леггинсы, BOTTOM", "лосины, BOTTOM",
        "blazer, OUTERWEAR", "blazers, OUTERWEAR", "puffer, OUTERWEAR", "puffers, OUTERWEAR",
        "parka, OUTERWEAR", "parkas, OUTERWEAR", "пиджак, OUTERWEAR", "пиджаки, OUTERWEAR",
        "жакет, OUTERWEAR", "жакеты, OUTERWEAR", "блейзер, OUTERWEAR", "блейзеры, OUTERWEAR",
        "пуховик, OUTERWEAR", "пуховики, OUTERWEAR", "шуба, OUTERWEAR", "шубы, OUTERWEAR",
        "trainers, SHOES", "heel, SHOES", "heels, SHOES", "loafer, SHOES", "loafers, SHOES",
        "лоферы, SHOES", "кеды, SHOES",
        "tote, ACCESSORY", "totes, ACCESSORY", "clutch, ACCESSORY", "clutches, ACCESSORY",
        "cap, ACCESSORY", "caps, ACCESSORY", "beanie, ACCESSORY", "beanies, ACCESSORY",
        "glove, ACCESSORY", "gloves, ACCESSORY", "клатч, ACCESSORY", "клатчи, ACCESSORY",
        "кепка, ACCESSORY", "кепки, ACCESSORY", "перчатки, ACCESSORY",
        "Loafers, SHOES", "ПУХОВИК, OUTERWEAR",
        "black leather loafers, SHOES", "running jacket, OUTERWEAR", "чёрные кеды, SHOES"})
    void theWordReadsAsItsTypeWithNoDoubt(String word, ItemType expected) {
        ParsedCard card = CardParser.read("type: " + word);

        assertEquals(Optional.of(expected), card.draft().type());
        assertEquals(List.of(), typeDoubts(card));
    }

    @ParameterizedTest(name = "type: {0} stays unknown")
    @CsvSource({"jumpsuit", "костюм", "vest"})
    void theWordStaysUnknownWithAnUnreadableDoubt(String word) {
        ParsedCard card = CardParser.read("type: " + word);

        assertEquals(Optional.empty(), card.draft().type());
        assertEquals(List.of(new Doubt("type", word, Why.UNREADABLE)), typeDoubts(card));
    }
}
