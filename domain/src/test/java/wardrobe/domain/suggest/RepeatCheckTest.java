package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.suggest.GeneratorItems.id;
import static wardrobe.domain.suggest.GeneratorItems.item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Day;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.suggest.RepeatVerdict.Code;
import wardrobe.domain.wear.WearEvent;

class RepeatCheckTest {

    private static final Day TODAY = Day.of(2026, 11, 26);

    private static final Item TOP = item("top", ItemType.TOP, Colour.WHITE);
    private static final Item JEANS = item("jeans", ItemType.BOTTOM, Colour.BLUE);
    private static final Item SKIRT = item("skirt", ItemType.BOTTOM, Colour.BLACK);
    private static final Item SHOES = item("shoes", ItemType.SHOES, Colour.BLACK);
    private static final Item SCARF = item("scarf", ItemType.ACCESSORY, Colour.RED);
    private static final List<Item> CATALOGUE = List.of(TOP, JEANS, SKIRT, SHOES, SCARF);

    private static final Outfit CANDIDATE = new Outfit(List.of(TOP, JEANS, SHOES));

    private static WearEvent wore(int daysAgo, String... ids) {
        return new WearEvent(TODAY.plusDays(-daysAgo), Arrays.stream(ids).map(GeneratorItems::id).toList());
    }

    private static RepeatVerdict judge(Outfit candidate, int window, WearEvent... wears) {
        return RepeatCheck.judge(candidate, new RepeatContext(CATALOGUE, List.of(wears), TODAY, window));
    }

    @Test
    void sameItemsWornRecentlyRepeat() {
        RepeatVerdict v = judge(CANDIDATE, 7, wore(2, "top", "jeans", "shoes"));
        assertFalse(v.goes());
        assertEquals(Code.REPEATS_OUTFIT, v.code());
        assertEquals(List.of(id("top"), id("jeans"), id("shoes")), v.items());
        assertEquals("worn together on 2026-11-24, 2 days ago", v.reason());
    }

    @Test
    void windowBoundary() {
        assertEquals(Code.REPEATS_OUTFIT, judge(CANDIDATE, 3, wore(2, "top", "jeans", "shoes")).code());
        RepeatVerdict out = judge(CANDIDATE, 3, wore(3, "top", "jeans", "shoes"));
        assertTrue(out.goes());
        assertEquals(Code.FRESH, out.code());
        assertEquals(List.of(), out.items());
    }

    @Test
    void wornTodayCounts() {
        RepeatVerdict v = judge(CANDIDATE, 1, wore(0, "top", "jeans", "shoes"));
        assertEquals(Code.REPEATS_OUTFIT, v.code());
        assertEquals("worn together on 2026-11-26, today", v.reason());
    }

    @Test
    void oneDayAgoIsSingular() {
        assertEquals("worn together on 2026-11-25, 1 day ago",
                judge(CANDIDATE, 7, wore(1, "top", "jeans", "shoes")).reason());
    }

    @Test
    void futureWearIgnored() {
        RepeatVerdict v = judge(CANDIDATE, 7, wore(-1, "top", "jeans", "shoes"));
        assertEquals(Code.FRESH, v.code());
        assertEquals("nothing worn in the last 7 days", v.reason());
    }

    @Test
    void otherOrderStillRepeats() {
        RepeatVerdict v = judge(CANDIDATE, 7, wore(2, "shoes", "top", "jeans"));
        assertEquals(Code.REPEATS_OUTFIT, v.code());
        assertEquals(List.of(id("top"), id("jeans"), id("shoes")), v.items());
    }

    @Test
    void extraAccessoryDoesNotMatter() {
        assertEquals(Code.REPEATS_OUTFIT, judge(CANDIDATE, 7, wore(2, "top", "jeans", "shoes", "scarf")).code());
        Outfit withScarf = new Outfit(List.of(TOP, SCARF, JEANS, SHOES));
        RepeatVerdict v = judge(withScarf, 7, wore(2, "top", "jeans", "shoes"));
        assertEquals(Code.REPEATS_OUTFIT, v.code());
        assertEquals(List.of(id("top"), id("jeans"), id("shoes")), v.items());
    }

    @Test
    void sameScarfWithOtherClothesIsFresh() {
        Outfit withScarf = new Outfit(List.of(TOP, JEANS, SHOES, SCARF));
        RepeatVerdict v = judge(withScarf, 7, wore(1, "top", "skirt", "shoes", "scarf"));
        assertTrue(v.goes());
        assertEquals(Code.FRESH, v.code());
        assertEquals("not worn together in the last 7 days", v.reason());
    }

    @Test
    void subsetOrSupersetIsNotARepeat() {
        assertEquals(Code.FRESH, judge(CANDIDATE, 7, wore(1, "top", "jeans")).code());
        assertEquals(Code.FRESH, judge(CANDIDATE, 7, wore(1, "top", "jeans", "shoes", "skirt")).code());
    }

    @Test
    void idMissingFromCatalogueIgnored() {
        assertEquals(Code.REPEATS_OUTFIT, judge(CANDIDATE, 7, wore(2, "top", "jeans", "shoes", "gone")).code());
    }

    @Test
    void newestMatchingWearNamed() {
        RepeatVerdict v = judge(CANDIDATE, 10,
                wore(5, "top", "jeans", "shoes"), wore(1, "top", "skirt", "shoes"), wore(3, "jeans", "top", "shoes"));
        assertEquals("worn together on 2026-11-23, 3 days ago", v.reason());
    }

    @Test
    void zeroWindowIsFresh() {
        RepeatVerdict v = judge(CANDIDATE, 0, wore(0, "top", "jeans", "shoes"));
        assertEquals(Code.FRESH, v.code());
        assertEquals("repeat check is off (window of 0 days)", v.reason());
    }

    @Test
    void noWearsIsFresh() {
        RepeatVerdict v = judge(CANDIDATE, 7);
        assertEquals(Code.FRESH, v.code());
        assertEquals("nothing worn in the last 7 days", v.reason());
    }

    @Test
    void onlyAccessoriesIsFresh() {
        RepeatVerdict v = judge(new Outfit(List.of(SCARF)), 7, wore(1, "scarf"));
        assertEquals(Code.FRESH, v.code());
        assertEquals("only accessories, nothing to repeat", v.reason());
        assertEquals(Code.FRESH, judge(new Outfit(List.of()), 7, wore(1, "scarf")).code());
    }

    @Test
    void negativeWindowRejected() {
        assertThrows(IllegalArgumentException.class, () -> new RepeatContext(CATALOGUE, List.of(), TODAY, -1));
    }

    @Test
    void contextCopiesLists() {
        ArrayList<WearEvent> wears = new ArrayList<>();
        RepeatContext ctx = new RepeatContext(CATALOGUE, wears, TODAY, 7);
        wears.add(wore(1, "top", "jeans", "shoes"));
        assertEquals(Code.FRESH, RepeatCheck.judge(CANDIDATE, ctx).code());
    }
}
