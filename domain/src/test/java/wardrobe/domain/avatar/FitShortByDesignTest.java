package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemType;
import wardrobe.domain.avatar.FitNote.Kind;
import wardrobe.domain.avatar.FitNote.Part;

/**
 * A tee, shorts or a short-sleeved dress are short by design, and {@link Fit} cannot tell that from a misfit: with
 * the sleeve or inseam given it notes it short; left out of the size, no note (DECISIONS.md, AUTO-20261206-12). The
 * size form, when it comes, leaves those fields empty for such clothes.
 */
class FitShortByDesignTest {

    private static final Measurements M = TestFigures.MEDIUM;

    private static final GarmentSize TEE = GarmentSize.empty().withChest(1000).withWaist(900);
    private static final GarmentSize SHORTS = GarmentSize.empty().withWaist(760).withHips(1040);
    private static final GarmentSize SHORT_SLEEVED_DRESS =
            GarmentSize.empty().withChest(1000).withWaist(800).withHips(1060);

    @Test
    void teeWithItsShortSleeveGivenIsNotedShort() {
        assertEquals(List.of(new FitNote(Kind.SLEEVE_SHORT, Part.SLEEVE)),
                Fit.check(M, ItemType.TOP, TEE.withSleeve(200)));
    }

    @Test
    void teeWithoutASleeveGivesNoNote() {
        assertEquals(List.of(), Fit.check(M, ItemType.TOP, TEE));
    }

    @Test
    void shortsWithTheirInseamGivenAreNotedShort() {
        assertEquals(List.of(new FitNote(Kind.LEG_SHORT, Part.INSEAM)),
                Fit.check(M, ItemType.BOTTOM, SHORTS.withInseam(120)));
    }

    @Test
    void shortsWithoutAnInseamGiveNoNote() {
        assertEquals(List.of(), Fit.check(M, ItemType.BOTTOM, SHORTS));
    }

    @Test
    void shortSleevedDressWithItsSleeveGivenIsNotedShort() {
        assertEquals(List.of(new FitNote(Kind.SLEEVE_SHORT, Part.SLEEVE)),
                Fit.check(M, ItemType.DRESS, SHORT_SLEEVED_DRESS.withSleeve(180)));
    }

    @Test
    void shortSleevedDressWithoutASleeveGivesNoNote() {
        assertEquals(List.of(), Fit.check(M, ItemType.DRESS, SHORT_SLEEVED_DRESS));
    }
}
