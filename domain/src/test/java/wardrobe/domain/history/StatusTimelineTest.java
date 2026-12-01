package wardrobe.domain.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static wardrobe.domain.ItemStatus.CLEAN;
import static wardrobe.domain.ItemStatus.IN_REPAIR;
import static wardrobe.domain.ItemStatus.IN_WASH;
import static wardrobe.domain.ItemStatus.ON_TRIP;
import static wardrobe.domain.TestItems.item;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;

class StatusTimelineTest {
    private static final Day ASOF = Day.of(2026, 12, 10);

    private static StatusChange change(String id, ItemStatus from, ItemStatus to, Day on) {
        return new StatusChange(new ItemId(id), from, to, on);
    }

    private static Day dec(int day) {
        return Day.of(2026, 12, day);
    }

    @Test
    void noChangeIsSinceUnknown() {
        assertEquals(Optional.empty(), StatusTimeline.since(item("a", IN_WASH), List.of()));
        assertEquals(Optional.empty(), StatusTimeline.since(item("a", IN_WASH),
                List.of(change("b", CLEAN, IN_WASH, dec(1)))));
    }

    @Test
    void sinceAfterOneChange() {
        var changes = List.of(change("a", CLEAN, IN_WASH, dec(1)));
        assertEquals(Optional.of(dec(1)), StatusTimeline.since(item("a", IN_WASH), changes));
    }

    @Test
    void sinceAfterTwoChanges() {
        var changes = List.of(change("a", CLEAN, IN_WASH, dec(1)), change("a", IN_WASH, CLEAN, dec(3)));
        assertEquals(Optional.of(dec(3)), StatusTimeline.since(item("a", CLEAN), changes));
    }

    @Test
    void sinceAfterThreeChangesTakesTheLastAmongOtherItems() {
        var changes = List.of(change("a", CLEAN, IN_WASH, dec(1)), change("b", CLEAN, ON_TRIP, dec(2)),
                change("a", IN_WASH, IN_REPAIR, dec(3)), change("a", IN_REPAIR, IN_WASH, dec(5)),
                change("b", ON_TRIP, CLEAN, dec(6)));
        assertEquals(Optional.of(dec(5)), StatusTimeline.since(item("a", IN_WASH), changes));
    }

    @Test
    void lastChangeDisagreeingWithCurrentStatusIsSinceUnknown() {
        var changes = List.of(change("a", CLEAN, IN_WASH, dec(1)), change("a", IN_WASH, CLEAN, dec(3)));
        assertEquals(Optional.empty(), StatusTimeline.since(item("a", IN_WASH), changes));
    }

    @Test
    void longInBoundaryIsInclusive() {
        var changes = List.of(change("a", CLEAN, IN_REPAIR, dec(3)));   // 7 days before ASOF
        var items = List.of(item("a", IN_REPAIR));
        assertEquals(List.of(new Stuck.Entry(items.get(0), dec(3), 7)),
                StatusTimeline.longIn(items, changes, IN_REPAIR, 7, ASOF).known());
        assertEquals(1, StatusTimeline.longIn(items, changes, IN_REPAIR, 6, ASOF).known().size());
        assertEquals(List.of(), StatusTimeline.longIn(items, changes, IN_REPAIR, 8, ASOF).known());
    }

    @Test
    void zeroDaysTakesAChangeOnTheDayAskedAbout() {
        var items = List.of(item("a", IN_WASH));
        var stuck = StatusTimeline.longIn(items, List.of(change("a", CLEAN, IN_WASH, ASOF)), IN_WASH, 0, ASOF);
        assertEquals(List.of(new Stuck.Entry(items.get(0), ASOF, 0)), stuck.known());
    }

    @Test
    void longestFirstTiesInCatalogueOrderUnknownApart() {
        Item c = item("c", IN_WASH);
        Item a = item("a", IN_WASH);
        Item b = item("b", IN_WASH);
        Item noHistory = item("n", IN_WASH);
        Item otherStatus = item("o", CLEAN);
        Item u = item("u", IN_WASH);
        var changes = List.of(change("a", CLEAN, IN_WASH, dec(5)), change("b", CLEAN, IN_WASH, dec(1)),
                change("c", CLEAN, IN_WASH, dec(5)), change("u", CLEAN, IN_WASH, dec(2)),
                change("u", IN_WASH, CLEAN, dec(4)), change("o", CLEAN, IN_WASH, dec(1)));
        var stuck = StatusTimeline.longIn(List.of(c, noHistory, a, otherStatus, u, b), changes, IN_WASH, 2, ASOF);
        assertEquals(List.of(new Stuck.Entry(b, dec(1), 9), new Stuck.Entry(c, dec(5), 5),
                new Stuck.Entry(a, dec(5), 5)), stuck.known());
        assertEquals(List.of(noHistory, u), stuck.sinceUnknown());
    }

    @Test
    void futureDatedChangeMakesSinceUnknownNotNegative() {
        Item a = item("a", ON_TRIP);
        var stuck = StatusTimeline.longIn(List.of(a), List.of(change("a", CLEAN, ON_TRIP, dec(11))), ON_TRIP, 0,
                ASOF);
        assertEquals(List.of(), stuck.known());
        assertEquals(List.of(a), stuck.sinceUnknown());
    }

    @Test
    void cleanWorksTheSameAsTheOthers() {
        Item a = item("a", CLEAN);
        Item seed = item("s", CLEAN);
        var changes = List.of(change("a", CLEAN, IN_WASH, dec(1)), change("a", IN_WASH, CLEAN, dec(2)));
        var stuck = StatusTimeline.longIn(List.of(seed, a), changes, CLEAN, 8, ASOF);
        assertEquals(List.of(new Stuck.Entry(a, dec(2), 8)), stuck.known());
        assertEquals(List.of(seed), stuck.sinceUnknown());
    }

    @Test
    void negativeDaysIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> StatusTimeline.longIn(List.of(), List.of(), IN_WASH, -1, ASOF));
    }
}
