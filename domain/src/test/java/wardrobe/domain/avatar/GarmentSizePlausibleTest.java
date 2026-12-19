package wardrobe.domain.avatar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** A garment girth below 300 mm is refused with a centimetres hint; lengths are not checked. */
class GarmentSizePlausibleTest {

    private static String refused(GarmentSize size) {
        return assertThrows(IllegalArgumentException.class, size::requirePlausible).getMessage();
    }

    @Test
    void chestInCentimetresIsRefusedWithAHint() {
        assertEquals("chest: 98 mm is less than 300 mm for a garment girth; in centimetres? 98 cm is 980 mm",
                refused(GarmentSize.empty().withChest(98)));
    }

    @Test
    void waistAndHipsInCentimetresAreRefusedWithAHint() {
        assertEquals("waist: 72 mm is less than 300 mm for a garment girth; in centimetres? 72 cm is 720 mm",
                refused(GarmentSize.empty().withWaist(72)));
        assertEquals("hips: 100 mm is less than 300 mm for a garment girth; in centimetres? 100 cm is 1000 mm",
                refused(GarmentSize.empty().withHips(100)));
    }

    @Test
    void theFirstOfChestWaistHipsIsNamed() {
        assertEquals("chest: 90 mm is less than 300 mm for a garment girth; in centimetres? 90 cm is 900 mm",
                refused(GarmentSize.empty().withHips(100).withWaist(80).withChest(90)));
        assertEquals("waist: 299 mm is less than 300 mm for a garment girth; in centimetres? 299 cm is 2990 mm",
                refused(GarmentSize.empty().withChest(960).withWaist(299).withHips(100)));
    }

    @Test
    void minGirthItselfPasses() {
        assertEquals(300, GarmentSize.MIN_GIRTH);
        GarmentSize size = GarmentSize.empty().withChest(300).withWaist(300).withHips(300);
        assertSame(size, size.requirePlausible());
    }

    @Test
    void lengthsAreNotChecked() {
        GarmentSize size = GarmentSize.empty().withSleeve(60).withInseam(50).withLength(100);
        assertSame(size, size.requirePlausible());
        GarmentSize empty = GarmentSize.empty();
        assertSame(empty, empty.requirePlausible());
    }

    @Test
    void theConstructorStillTakesASmallGirth() {
        assertEquals(98, GarmentSize.empty().withChest(98).chest().getAsInt());
    }
}
