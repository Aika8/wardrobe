package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ItemType;

/** Trousers whose size gives an inseam but no length are drawn down to that inseam. Measurements are invented. */
class PlacementInseamTest {

    static final Figure FIGURE = Figure.of(new Measurements(1650, 380, 880, 700, 960, 580, 760));

    static Placement.Shape place(ItemType type, GarmentSize size) {
        return Placement.of(FIGURE, type, size);
    }

    @Test
    void aLongInseamPassesTheFloorAndIsClamped() {
        Placement.Shape shape = place(ItemType.BOTTOM, GarmentSize.empty().withInseam(860));
        assertEquals(Math.min(FIGURE.crotch() + 860, FIGURE.floor()), shape.bottom());
        assertTrue(FIGURE.crotch() + 860 > FIGURE.floor());
        assertTrue(shape.clamped());
    }

    @Test
    void aShortInseamEndsAtCrotchPlusInseam() {
        Placement.Shape shape = place(ItemType.BOTTOM, GarmentSize.empty().withInseam(700));
        assertEquals(FIGURE.crotch() + 700, shape.bottom());
        assertTrue(shape.bottom() < FIGURE.floor());
        assertTrue(shape.bottom() > FIGURE.knee());
        assertFalse(shape.clamped());
    }

    @Test
    void aHugeInseamDoesNotWrapAndLandsOnTheFloor() {
        Placement.Shape shape = place(ItemType.BOTTOM, GarmentSize.empty().withInseam(Integer.MAX_VALUE));
        assertEquals(FIGURE.floor(), shape.bottom());
        assertTrue(shape.clamped());
    }

    @Test
    void lengthWinsOverInseam() {
        Placement.Shape shape = place(ItemType.BOTTOM, GarmentSize.empty().withInseam(700).withLength(900));
        assertEquals(FIGURE.waist() + 900, shape.bottom());
    }

    @Test
    void neitherInseamNorLengthStaysAtTheAnkle() {
        assertEquals(FIGURE.ankle(), place(ItemType.BOTTOM, GarmentSize.empty()).bottom());
    }

    @Test
    void otherTypesIgnoreTheInseam() {
        for (ItemType type : List.of(ItemType.TOP, ItemType.DRESS, ItemType.OUTERWEAR)) {
            assertEquals(place(type, GarmentSize.empty()), place(type, GarmentSize.empty().withInseam(700)), type.name());
            assertEquals(place(type, GarmentSize.empty().withLength(600)),
                    place(type, GarmentSize.empty().withLength(600).withInseam(700)), type.name());
        }
    }
}
