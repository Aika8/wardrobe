package wardrobe.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.ItemStatus.IN_REPAIR;
import static wardrobe.domain.ItemStatus.IN_WASH;
import static wardrobe.domain.ItemStatus.ON_TRIP;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A refused status change says what is allowed instead, from the one table in {@link ItemStatus#next()}. */
class IllegalStatusChangeMessageTest {

    private static ItemId id(String value) {
        return new ItemId(value);
    }

    @Test
    void aRefusedChangeNamesWhereTheItemCanGo() {
        assertEquals(
                "item white-shirt cannot go from IN_WASH to ON_TRIP; from IN_WASH it can go to CLEAN or IN_REPAIR",
                new IllegalStatusChange(id("white-shirt"), IN_WASH, ON_TRIP).getMessage());
    }

    @Test
    void theSameStatusIsAlready() {
        assertEquals("item white-shirt is already IN_WASH",
                new IllegalStatusChange(id("white-shirt"), IN_WASH, IN_WASH).getMessage());
    }

    @Test
    void everyRefusedPairNamesFromNextInEnumOrder() {
        int refused = 0;
        for (ItemStatus from : ItemStatus.values()) {
            for (ItemStatus to : ItemStatus.values()) {
                if (from.canBecome(to)) {
                    continue;
                }
                refused++;
                String message = new IllegalStatusChange(id("beige-coat"), from, to).getMessage();
                if (from == to) {
                    assertEquals("item beige-coat is already " + from, message);
                } else {
                    assertEquals("item beige-coat cannot go from " + from + " to " + to
                            + "; from " + from + " it can go to " + expectedList(from), message);
                }
            }
        }
        assertTrue(refused > ItemStatus.values().length, "the table refuses more than the same-status pairs");
    }

    @Test
    void otherRefusedChangesListTwoNames() {
        assertEquals("item beige-coat cannot go from IN_REPAIR to ON_TRIP; from IN_REPAIR it can go to CLEAN or IN_WASH",
                new IllegalStatusChange(id("beige-coat"), IN_REPAIR, ON_TRIP).getMessage());
        assertEquals("item c cannot go from ON_TRIP to IN_REPAIR; from ON_TRIP it can go to CLEAN or IN_WASH",
                new IllegalStatusChange(id("c"), ON_TRIP, IN_REPAIR).getMessage());
    }

    /** Independent of the class under test: walks the enum in declaration order and keeps what next() allows. */
    private static String expectedList(ItemStatus from) {
        List<String> names = new ArrayList<>();
        for (ItemStatus s : ItemStatus.values()) {
            if (from.next().contains(s)) {
                names.add(s.name());
            }
        }
        if (names.size() == 1) {
            return names.get(0);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + " or " + names.get(names.size() - 1);
    }
}
