package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import wardrobe.domain.ItemType;
import wardrobe.domain.avatar.FitNote.Kind;
import wardrobe.domain.avatar.FitNote.Part;

/** A coat sleeve may cover the shirt cuff: outerwear gets extra room on the long side of the sleeve only. */
class FitOuterwearSleeveTest {

    /** An invented figure with an arm of 560 (intent 01, invariant 7). */
    private static final Measurements ARM_560 = new Measurements(1680, 400, 920, 740, 990, 560, 770);

    private static final GarmentSize E = GarmentSize.empty();

    private static List<FitNote> check(ItemType type, int sleeve) {
        return Fit.check(ARM_560, type, E.withSleeve(sleeve));
    }

    @Test
    void allowanceStartingValue() {
        assertEquals(30, Fit.OUTERWEAR_SLEEVE_ALLOWANCE);
    }

    @Test
    void aCoatSleeveUpToTheAllowanceFits() {
        assertEquals(List.of(), check(ItemType.OUTERWEAR, 600));
        assertEquals(List.of(), check(ItemType.OUTERWEAR, 620));
    }

    @Test
    void aCoatSleevePastTheAllowanceIsLong() {
        assertEquals(List.of(new FitNote(Kind.SLEEVE_LONG, Part.SLEEVE)), check(ItemType.OUTERWEAR, 621));
    }

    @Test
    void theShortSideOfACoatSleeveIsUnchanged() {
        assertEquals(List.of(), check(ItemType.OUTERWEAR, 530));
        assertEquals(List.of(new FitNote(Kind.SLEEVE_SHORT, Part.SLEEVE)), check(ItemType.OUTERWEAR, 529));
    }

    @ParameterizedTest
    @EnumSource(value = ItemType.class, names = {"TOP", "DRESS"})
    void otherSleevesKeepTheirTolerance(ItemType type) {
        assertEquals(List.of(), check(type, 590));
        assertEquals(List.of(new FitNote(Kind.SLEEVE_LONG, Part.SLEEVE)), check(type, 591));
        assertEquals(List.of(new FitNote(Kind.SLEEVE_SHORT, Part.SLEEVE)), check(type, 529));
    }
}
