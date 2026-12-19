package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemType;

/** A length or sleeve near the int limit lands on the floor, clamped, instead of wrapping. Figures are invented. */
class PlacementOverflowTest {

    static final List<Figure> FIGURES = List.of(
            Figure.of(TestFigures.SMALL),
            Figure.of(TestFigures.MEDIUM),
            Figure.of(TestFigures.LARGE),
            Figure.of(new Measurements(1650, 380, 880, 700, 960, 580, 760)));

    @Test
    void aHugeLengthPutsTheHemOnTheFloor() {
        for (Figure figure : FIGURES) {
            for (ItemType type : List.of(ItemType.BOTTOM, ItemType.TOP, ItemType.DRESS, ItemType.OUTERWEAR)) {
                Placement.Shape shape = Placement.of(figure, type, GarmentSize.empty().withLength(Integer.MAX_VALUE));
                assertEquals(figure.floor(), shape.bottom(), type.name());
                assertTrue(shape.clamped(), type.name());
            }
        }
    }

    @Test
    void aHugeSleeveEndsOnTheFloor() {
        for (Figure figure : FIGURES) {
            for (ItemType type : List.of(ItemType.TOP, ItemType.DRESS, ItemType.OUTERWEAR)) {
                Placement.Shape shape = Placement.of(figure, type, GarmentSize.empty().withSleeve(Integer.MAX_VALUE));
                assertEquals(OptionalInt.of(figure.floor()), shape.sleeveEnd(), type.name());
                assertTrue(shape.clamped(), type.name());
            }
        }
    }

    @Test
    void aLengthEndingExactlyOnTheFloorIsNotClamped() {
        for (Figure figure : FIGURES) {
            int length = figure.floor() - figure.waist();
            Placement.Shape shape = Placement.of(figure, ItemType.BOTTOM, GarmentSize.empty().withLength(length));
            assertEquals(figure.floor(), shape.bottom());
            assertFalse(shape.clamped());
            Placement.Shape longer = Placement.of(figure, ItemType.BOTTOM, GarmentSize.empty().withLength(length + 1));
            assertEquals(figure.floor(), longer.bottom());
            assertTrue(longer.clamped());
        }
    }
}
