package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import wardrobe.domain.ItemType;
import wardrobe.domain.avatar.FitNote.Kind;
import wardrobe.domain.avatar.FitNote.Part;

/** Outerwear has room for the clothes under it; a straight top, dress or coat is never "too loose at the waist". */
class FitLayerTest {

    private static final Measurements M = TestFigures.MEDIUM; // chest 920, waist 740, hips 990

    private static final GarmentSize E = GarmentSize.empty();

    private static List<FitNote> outerwear(GarmentSize size) {
        return Fit.check(M, ItemType.OUTERWEAR, size);
    }

    @Test
    void layerEaseStartingValue() {
        assertEquals(80, Fit.OUTERWEAR_LAYER_EASE);
    }

    @Test
    void aCoatOverASweaterFits() {
        assertEquals(List.of(), outerwear(E.withChest(1100).withSleeve(570)));
    }

    @Test
    void outerwearChestLimitsAreShiftedByTheLayerEase() {
        assertEquals(List.of(new FitNote(Kind.TOO_TIGHT, Part.CHEST)), outerwear(E.withChest(1039)));
        assertEquals(List.of(), outerwear(E.withChest(1040)));
        assertEquals(List.of(), outerwear(E.withChest(1200)));
        assertEquals(List.of(new FitNote(Kind.TOO_LOOSE, Part.CHEST)), outerwear(E.withChest(1201)));
    }

    @Test
    void outerwearHipsLimitsAreShiftedByTheLayerEase() {
        int min = M.hips() + Fit.MIN_EASE_HIPS + Fit.OUTERWEAR_LAYER_EASE;
        int max = M.hips() + Fit.MAX_EASE + Fit.OUTERWEAR_LAYER_EASE;
        assertEquals(List.of(new FitNote(Kind.TOO_TIGHT, Part.HIPS)), outerwear(E.withHips(min - 1)));
        assertEquals(List.of(), outerwear(E.withHips(min)));
        assertEquals(List.of(), outerwear(E.withHips(max)));
        assertEquals(List.of(new FitNote(Kind.TOO_LOOSE, Part.HIPS)), outerwear(E.withHips(max + 1)));
    }

    @Test
    void outerwearWaistMinimumIsShiftedByTheLayerEase() {
        int min = M.waist() + Fit.MIN_EASE_WAIST + Fit.OUTERWEAR_LAYER_EASE;
        assertEquals(List.of(new FitNote(Kind.TOO_TIGHT, Part.WAIST)), outerwear(E.withWaist(min - 1)));
        assertEquals(List.of(), outerwear(E.withWaist(min)));
    }

    @Test
    void layerEaseIsForOuterwearOnly() {
        assertEquals(List.of(), Fit.check(M, ItemType.TOP, E.withChest(1039)));
        assertEquals(List.of(new FitNote(Kind.TOO_LOOSE, Part.CHEST)), Fit.check(M, ItemType.TOP, E.withChest(1121)));
        assertEquals(List.of(new FitNote(Kind.TOO_LOOSE, Part.CHEST)),
                Fit.check(M, ItemType.DRESS, E.withChest(1121)));
    }

    @Test
    void aStraightTopIsNotTooLooseAtTheWaist() {
        assertEquals(List.of(), Fit.check(M, ItemType.TOP, E.withWaist(1000)));
    }

    @Test
    void aTopTooNarrowAtTheWaistIsStillNoted() {
        assertEquals(List.of(new FitNote(Kind.TOO_TIGHT, Part.WAIST)), Fit.check(M, ItemType.TOP, E.withWaist(759)));
    }

    @ParameterizedTest
    @EnumSource(value = ItemType.class, names = {"TOP", "DRESS", "OUTERWEAR"})
    void noUpperGarmentIsTooLooseAtTheWaist(ItemType type) {
        assertEquals(List.of(), Fit.check(M, type, E.withWaist(3000)));
    }

    @Test
    void trousersCanStillBeTooLooseAtTheWaist() {
        assertEquals(List.of(new FitNote(Kind.TOO_LOOSE, Part.WAIST)), Fit.check(M, ItemType.BOTTOM, E.withWaist(941)));
    }

    @Test
    void notesKeepPartOrder() {
        GarmentSize size = E.withChest(1300).withWaist(100).withHips(100).withSleeve(100);
        assertEquals(List.of(new FitNote(Kind.TOO_LOOSE, Part.CHEST), new FitNote(Kind.TOO_TIGHT, Part.WAIST),
                new FitNote(Kind.TOO_TIGHT, Part.HIPS), new FitNote(Kind.SLEEVE_SHORT, Part.SLEEVE)),
                outerwear(size));
    }
}
