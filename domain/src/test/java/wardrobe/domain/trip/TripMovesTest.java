package wardrobe.domain.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import wardrobe.domain.ChangeStatus;
import wardrobe.domain.Colour;
import wardrobe.domain.Day;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemType;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.TestItems;
import wardrobe.domain.UnknownItem;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;

class TripMovesTest {
    private static final Day TODAY = Day.of(2026, 12, 1);

    private final List<StatusChange> recorded = new ArrayList<>();
    private final StatusHistory history = new StatusHistory() {
        @Override
        public void record(StatusChange change) {
            recorded.add(change);
        }

        @Override
        public List<StatusChange> all() {
            return List.copyOf(recorded);
        }
    };

    private static List<ItemId> ids(String... ids) {
        return Arrays.stream(ids).map(ItemId::new).toList();
    }

    private static List<ItemStatus> statuses(List<Item> items) {
        return items.stream().map(Item::status).toList();
    }

    private TripMoves moves(TripCatalog catalog) {
        return new TripMoves(catalog, new ChangeStatus(catalog, history, () -> TODAY));
    }

    @Test
    void threeCleanItemsGoOnATripTogetherAndEachChangeIsRecorded() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.CLEAN),
                TestItems.item("b", ItemStatus.CLEAN), TestItems.item("c", ItemStatus.CLEAN));

        List<Item> moved = moves(catalog).depart(ids("c", "a", "b"));

        assertEquals(ids("c", "a", "b"), moved.stream().map(Item::id).toList());
        assertEquals(List.of(ItemStatus.ON_TRIP, ItemStatus.ON_TRIP, ItemStatus.ON_TRIP), statuses(catalog.all()));
        assertEquals(List.of(
                new StatusChange(new ItemId("c"), ItemStatus.CLEAN, ItemStatus.ON_TRIP, TODAY),
                new StatusChange(new ItemId("a"), ItemStatus.CLEAN, ItemStatus.ON_TRIP, TODAY),
                new StatusChange(new ItemId("b"), ItemStatus.CLEAN, ItemStatus.ON_TRIP, TODAY)), recorded);
    }

    @Test
    void oneItemInTheWashKeepsAllThreeAtHome() {
        Item jeans = new Item(new ItemId("b"), "Blue jeans", ItemType.BOTTOM, Colour.BLUE, Pattern.PLAIN,
                Fabric.DENIM, Set.of(Season.SUMMER), Formality.CASUAL, ItemStatus.IN_WASH);
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.CLEAN), jeans,
                TestItems.item("c", ItemStatus.CLEAN));

        TripRefused refused = assertThrows(TripRefused.class, () -> moves(catalog).depart(ids("a", "b", "c")));

        assertEquals(List.of("Blue jeans is IN_WASH: only clean items go on a trip"), refused.problems());
        assertEquals(List.of(ItemStatus.CLEAN, ItemStatus.IN_WASH, ItemStatus.CLEAN), statuses(catalog.all()));
        assertEquals(0, catalog.replaces);
        assertEquals(List.of(), recorded);
    }

    @Test
    void everyItemThatCannotGoIsNamed() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.IN_REPAIR),
                TestItems.item("b", ItemStatus.CLEAN), TestItems.item("c", ItemStatus.ON_TRIP));

        TripRefused refused = assertThrows(TripRefused.class, () -> moves(catalog).depart(ids("a", "b", "c")));

        assertEquals(List.of("test a is IN_REPAIR: only clean items go on a trip",
                "test c is ON_TRIP: only clean items go on a trip"), refused.problems());
        assertEquals(0, catalog.replaces);
    }

    @Test
    void theFirstUnknownIdInInputOrderIsReportedAndNothingMoves() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.CLEAN),
                TestItems.item("b", ItemStatus.IN_WASH));

        UnknownItem unknown = assertThrows(UnknownItem.class,
                () -> moves(catalog).depart(ids("a", "zz", "b", "yy")));

        assertEquals(new ItemId("zz"), unknown.id());
        assertEquals(0, catalog.replaces);
        assertEquals(List.of(), recorded);
    }

    @Test
    void anEmptyListOrAnIdTwiceIsRefusedAndNothingMoves() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.CLEAN),
                TestItems.item("b", ItemStatus.CLEAN));
        TripMoves moves = moves(catalog);

        assertThrows(IllegalArgumentException.class, () -> moves.depart(List.of()));
        assertThrows(IllegalArgumentException.class, () -> moves.depart(ids("a", "b", "a")));
        assertEquals(0, catalog.replaces);
        assertEquals(List.of(), recorded);
    }

    @Test
    void itemsComeBackCleanOrIntoTheWashInInputOrder() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.ON_TRIP),
                TestItems.item("b", ItemStatus.ON_TRIP), TestItems.item("c", ItemStatus.ON_TRIP));
        Map<ItemId, ItemStatus> returns = new LinkedHashMap<>();
        returns.put(new ItemId("c"), ItemStatus.IN_WASH);
        returns.put(new ItemId("a"), ItemStatus.CLEAN);
        returns.put(new ItemId("b"), ItemStatus.IN_WASH);

        List<Item> back = moves(catalog).comeBack(returns);

        assertEquals(ids("c", "a", "b"), back.stream().map(Item::id).toList());
        assertEquals(List.of(ItemStatus.CLEAN, ItemStatus.IN_WASH, ItemStatus.IN_WASH), statuses(catalog.all()));
        assertEquals(List.of(
                new StatusChange(new ItemId("c"), ItemStatus.ON_TRIP, ItemStatus.IN_WASH, TODAY),
                new StatusChange(new ItemId("a"), ItemStatus.ON_TRIP, ItemStatus.CLEAN, TODAY),
                new StatusChange(new ItemId("b"), ItemStatus.ON_TRIP, ItemStatus.IN_WASH, TODAY)), recorded);
    }

    @Test
    void comingBackIntoRepairIsRefusedAndNothingMoves() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.ON_TRIP),
                TestItems.item("b", ItemStatus.ON_TRIP));
        Map<ItemId, ItemStatus> returns = new LinkedHashMap<>();
        returns.put(new ItemId("a"), ItemStatus.CLEAN);
        returns.put(new ItemId("b"), ItemStatus.IN_REPAIR);

        assertThrows(IllegalArgumentException.class, () -> moves(catalog).comeBack(returns));
        assertEquals(List.of(ItemStatus.ON_TRIP, ItemStatus.ON_TRIP), statuses(catalog.all()));
        assertEquals(0, catalog.replaces);
    }

    @Test
    void anItemNotOnATripIsRefusedAndTheOthersStayOnTheTrip() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.ON_TRIP),
                TestItems.item("b", ItemStatus.CLEAN), TestItems.item("c", ItemStatus.ON_TRIP));
        Map<ItemId, ItemStatus> returns = new LinkedHashMap<>();
        returns.put(new ItemId("a"), ItemStatus.CLEAN);
        returns.put(new ItemId("b"), ItemStatus.CLEAN);
        returns.put(new ItemId("c"), ItemStatus.IN_WASH);

        TripRefused refused = assertThrows(TripRefused.class, () -> moves(catalog).comeBack(returns));

        assertEquals(List.of("test b is CLEAN: only items on a trip come back"), refused.problems());
        assertEquals(List.of(ItemStatus.ON_TRIP, ItemStatus.CLEAN, ItemStatus.ON_TRIP), statuses(catalog.all()));
        assertEquals(0, catalog.replaces);
        assertEquals(List.of(), recorded);
    }

    @Test
    void anEmptyReturnIsRefusedAndAnUnknownIdIsReported() {
        TripCatalog catalog = new TripCatalog(TestItems.item("a", ItemStatus.ON_TRIP));
        Map<ItemId, ItemStatus> returns = new LinkedHashMap<>();
        returns.put(new ItemId("a"), ItemStatus.CLEAN);
        returns.put(new ItemId("zz"), ItemStatus.CLEAN);

        assertThrows(IllegalArgumentException.class, () -> moves(catalog).comeBack(Map.of()));
        UnknownItem unknown = assertThrows(UnknownItem.class, () -> moves(catalog).comeBack(returns));
        assertEquals(new ItemId("zz"), unknown.id());
        assertEquals(0, catalog.replaces);
    }
}
