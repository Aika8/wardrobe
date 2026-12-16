package wardrobe.domain.buy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import wardrobe.domain.Colour;

/**
 * Which colours are neutral is written twice: the {@link Colour} constructor flag (combination rules) and the
 * neutral families of {@link ColourFamily#of} ("do I already own something like it?"). The two tables must agree,
 * so tuning one without the other turns this red.
 */
class ColourFamilyNeutralTest {

    @ParameterizedTest
    @EnumSource(Colour.class)
    void neutralFamilyExactlyWhenColourIsNeutral(Colour colour) {
        ColourFamily family = ColourFamily.of(colour);
        boolean neutralFamily = family == ColourFamily.DARK_NEUTRAL || family == ColourFamily.LIGHT_NEUTRAL;
        assertEquals(colour.neutral(), neutralFamily,
                () -> colour + " is in family " + family + " but its neutral flag is " + colour.neutral());
    }

    @Test
    void unknownColourHasUnknownFamily() {
        assertEquals(ColourFamily.UNKNOWN, ColourFamily.of(Colour.UNKNOWN),
                () -> "UNKNOWN is in family " + ColourFamily.of(Colour.UNKNOWN) + ", neutral flag "
                        + Colour.UNKNOWN.neutral());
    }
}
