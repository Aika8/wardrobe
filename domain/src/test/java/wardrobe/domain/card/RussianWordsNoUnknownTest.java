package wardrobe.domain.card;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.card.Doubt.Why;

/**
 * AUTO-20261208-4: the Russian word table is Aika's to extend, and {@code CardParser} skips {@code UNKNOWN} only on
 * the English path; so no word of the table may read as an {@code UNKNOWN} constant, or a field would be left unknown
 * with no doubt (intent 01, invariant 5).
 */
class RussianWordsNoUnknownTest {

    @Test
    void noWordOfTheTableIsAnUnknownConstant() throws ReflectiveOperationException {
        Field field = RussianWords.class.getDeclaredField("WORDS");
        field.setAccessible(true);
        Map<?, ?> words = (Map<?, ?>) field.get(null);

        assertFalse(words.isEmpty(), "the word table is empty: the reflection read the wrong field");
        for (Map.Entry<?, ?> entry : words.entrySet()) {
            Enum<?> constant = (Enum<?>) entry.getValue();
            assertFalse("UNKNOWN".equals(constant.name()),
                    "«" + entry.getKey() + "» reads as " + constant.getDeclaringClass().getSimpleName() + ".UNKNOWN");
        }
    }

    @Test
    void aRussianUnknownColourIsAnUnreadableDoubtWithTheRawValue() {
        ParsedCard read = CardParser.read("colour: неизвестный");

        assertEquals(Colour.UNKNOWN, read.draft().colour());
        assertEquals(List.of(new Doubt("colour", "неизвестный", Why.UNREADABLE)),
                read.doubts().stream().filter(doubt -> doubt.key().equals("colour")).toList());
    }
}
