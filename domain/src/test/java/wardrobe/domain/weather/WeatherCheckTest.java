package wardrobe.domain.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.weather.WeatherVerdict.Check;
import wardrobe.domain.weather.WeatherVerdict.Code;

class WeatherCheckTest {

    private static final Set<Code> SEEN = EnumSet.noneOf(Code.class);

    private static final Set<Season> ALL = EnumSet.allOf(Season.class);

    // --- the shape ---

    @Test
    void always_four_verdicts_in_order_each_naming_the_temperature() {
        for (int celsius : new int[] {-60, -5, 5, 15, 22, 30, 60}) {
            List<WeatherVerdict> verdicts = check(celsius, true, true, List.of(
                    item("t", ItemType.TOP, Fabric.UNKNOWN, ALL)));
            assertEquals(List.of(Check.SEASON, Check.OUTERWEAR, Check.FABRIC, Check.SHOES),
                    verdicts.stream().map(WeatherVerdict::check).toList());
            for (WeatherVerdict v : verdicts) {
                assertTrue(v.reason().contains(celsius + " °C"), v.reason());
            }
        }
        assertEquals(4, check(15, false, false, List.of()).size());
    }

    // --- SEASON ---

    @Test
    void season_fits_when_every_item_passes_accessories_too() {
        WeatherVerdict v = verdict(Check.SEASON, 30, false, false, List.of(
                item("top", ItemType.TOP, Fabric.COTTON, Set.of(Season.SUMMER)),
                item("hat", ItemType.ACCESSORY, Fabric.COTTON, Set.of(Season.SUMMER, Season.WINTER))));
        assertVerdict(v, true, Code.SEASON_FITS, List.of());
    }

    @Test
    void wrong_season_lists_the_items_that_do_not_pass_accessories_too() {
        WeatherVerdict v = verdict(Check.SEASON, 30, false, false, List.of(
                item("top", ItemType.TOP, Fabric.COTTON, Set.of(Season.SUMMER)),
                item("scarf", ItemType.ACCESSORY, Fabric.WOOL, Set.of(Season.WINTER)),
                item("coat", ItemType.OUTERWEAR, Fabric.WOOL, Set.of(Season.WINTER, Season.AUTUMN))));
        assertVerdict(v, false, Code.WRONG_SEASON, List.of(id("scarf"), id("coat")));
    }

    // --- OUTERWEAR ---

    @Test
    void outerwear_missing_in_the_cold_says_the_temperature() {
        WeatherVerdict v = verdict(Check.OUTERWEAR, 5, false, false, List.of(
                item("top", ItemType.TOP, Fabric.WOOL, ALL)));
        assertVerdict(v, false, Code.OUTERWEAR_MISSING, List.of());
        assertFalse(v.reason().contains("rain"), v.reason());
    }

    @Test
    void outerwear_missing_in_warm_rain_says_rain() {
        WeatherVerdict v = verdict(Check.OUTERWEAR, 22, true, false, List.of(
                item("top", ItemType.TOP, Fabric.COTTON, ALL)));
        assertVerdict(v, false, Code.OUTERWEAR_MISSING, List.of());
        assertTrue(v.reason().contains("rain"), v.reason());
    }

    @Test
    void rain_in_the_heat_wants_a_raincoat() {
        assertVerdict(verdict(Check.OUTERWEAR, 30, true, false, List.of()),
                false, Code.OUTERWEAR_MISSING, List.of());
        assertVerdict(verdict(Check.OUTERWEAR, 30, true, false, List.of(
                item("raincoat", ItemType.OUTERWEAR, Fabric.SYNTHETIC, ALL))),
                true, Code.OUTERWEAR_OK, List.of(id("raincoat")));
    }

    @Test
    void outerwear_missing_in_snow_says_snow() {
        WeatherVerdict v = verdict(Check.OUTERWEAR, 15, false, true, List.of());
        assertVerdict(v, false, Code.OUTERWEAR_MISSING, List.of());
        assertTrue(v.reason().contains("snow"), v.reason());
    }

    @Test
    void outerwear_not_wanted_in_dry_heat_lists_it() {
        WeatherVerdict v = verdict(Check.OUTERWEAR, 26, false, false, List.of(
                item("top", ItemType.TOP, Fabric.COTTON, ALL),
                item("jacket", ItemType.OUTERWEAR, Fabric.DENIM, ALL)));
        assertVerdict(v, false, Code.OUTERWEAR_NOT_WANTED, List.of(id("jacket")));
    }

    @Test
    void outerwear_ok_when_optional_either_way_and_when_required_and_there() {
        assertVerdict(verdict(Check.OUTERWEAR, 15, false, false, List.of()), true, Code.OUTERWEAR_OK, List.of());
        assertVerdict(verdict(Check.OUTERWEAR, 25, false, false, List.of(
                item("jacket", ItemType.OUTERWEAR, Fabric.DENIM, ALL))),
                true, Code.OUTERWEAR_OK, List.of(id("jacket")));
        assertVerdict(verdict(Check.OUTERWEAR, 0, false, false, List.of(
                item("coat", ItemType.OUTERWEAR, Fabric.WOOL, ALL))),
                true, Code.OUTERWEAR_OK, List.of(id("coat")));
        assertVerdict(verdict(Check.OUTERWEAR, 30, false, false, List.of()), true, Code.OUTERWEAR_OK, List.of());
    }

    // --- FABRIC ---

    @Test
    void too_heavy_for_heat_judges_top_bottom_dress_outerwear_not_shoes_or_accessories() {
        WeatherVerdict v = verdict(Check.FABRIC, 26, false, false, List.of(
                item("top", ItemType.TOP, Fabric.WOOL, ALL),
                item("trousers", ItemType.BOTTOM, Fabric.LEATHER, ALL),
                item("dress", ItemType.DRESS, Fabric.WOOL, ALL),
                item("coat", ItemType.OUTERWEAR, Fabric.WOOL, ALL),
                item("boots", ItemType.SHOES, Fabric.LEATHER, ALL),
                item("bag", ItemType.ACCESSORY, Fabric.LEATHER, ALL),
                item("skirt", ItemType.BOTTOM, Fabric.DENIM, ALL)));
        assertVerdict(v, false, Code.TOO_HEAVY_FOR_HEAT,
                List.of(id("top"), id("trousers"), id("dress"), id("coat")));
    }

    @Test
    void too_heavy_wins_over_unknown_fabric() {
        WeatherVerdict v = verdict(Check.FABRIC, 30, false, false, List.of(
                item("odd", ItemType.TOP, Fabric.UNKNOWN, ALL),
                item("coat", ItemType.OUTERWEAR, Fabric.WOOL, ALL)));
        assertVerdict(v, false, Code.TOO_HEAVY_FOR_HEAT, List.of(id("coat")));
    }

    @Test
    void too_light_for_cold_judges_outerwear_only() {
        WeatherVerdict v = verdict(Check.FABRIC, 0, false, false, List.of(
                item("top", ItemType.TOP, Fabric.SILK, ALL),
                item("mac", ItemType.OUTERWEAR, Fabric.COTTON, ALL)));
        assertVerdict(v, false, Code.TOO_LIGHT_FOR_COLD, List.of(id("mac")));
    }

    @Test
    void unknown_fabric_of_a_judged_item_is_never_vouched_for() {
        assertVerdict(verdict(Check.FABRIC, 30, false, false, List.of(
                item("odd", ItemType.DRESS, Fabric.UNKNOWN, ALL),
                item("top", ItemType.TOP, Fabric.LINEN, ALL))),
                false, Code.UNKNOWN_FABRIC, List.of(id("odd")));
        assertVerdict(verdict(Check.FABRIC, -10, false, false, List.of(
                item("odd", ItemType.OUTERWEAR, Fabric.UNKNOWN, ALL))),
                false, Code.UNKNOWN_FABRIC, List.of(id("odd")));
    }

    @Test
    void unknown_fabric_of_an_item_not_judged_does_not_matter() {
        assertVerdict(verdict(Check.FABRIC, 30, false, false, List.of(
                item("sandals", ItemType.SHOES, Fabric.UNKNOWN, ALL),
                item("bag", ItemType.ACCESSORY, Fabric.UNKNOWN, ALL),
                item("top", ItemType.TOP, Fabric.LINEN, ALL))),
                true, Code.FABRIC_OK, List.of());
        assertVerdict(verdict(Check.FABRIC, -10, false, false, List.of(
                item("top", ItemType.TOP, Fabric.UNKNOWN, ALL),
                item("coat", ItemType.OUTERWEAR, Fabric.WOOL, ALL))),
                true, Code.FABRIC_OK, List.of());
    }

    @Test
    void fabric_is_not_judged_between_freezing_and_hot() {
        for (int celsius : new int[] {1, 10, 15, 18, 25}) {
            WeatherVerdict v = verdict(Check.FABRIC, celsius, false, false, List.of(
                    item("odd", ItemType.TOP, Fabric.UNKNOWN, ALL),
                    item("coat", ItemType.OUTERWEAR, Fabric.COTTON, ALL)));
            assertVerdict(v, true, Code.FABRIC_OK, List.of());
            assertEquals("fabric weight is not judged at " + celsius + " °C", v.reason());
        }
    }

    @Test
    void fabric_boundaries_on_both_sides() {
        List<Item> heavy = List.of(item("coat", ItemType.OUTERWEAR, Fabric.WOOL, ALL));
        assertEquals(Code.FABRIC_OK, verdict(Check.FABRIC, 25, false, false, heavy).code());
        assertEquals(Code.TOO_HEAVY_FOR_HEAT, verdict(Check.FABRIC, 26, false, false, heavy).code());
        List<Item> light = List.of(item("mac", ItemType.OUTERWEAR, Fabric.LINEN, ALL));
        assertEquals(Code.FABRIC_OK, verdict(Check.FABRIC, 1, false, false, light).code());
        assertEquals(Code.TOO_LIGHT_FOR_COLD, verdict(Check.FABRIC, 0, false, false, light).code());
    }

    // --- SHOES ---

    @Test
    void shoes_not_for_snow_lists_shoes_without_winter() {
        WeatherVerdict v = verdict(Check.SHOES, -3, false, true, List.of(
                item("boots", ItemType.SHOES, Fabric.LEATHER, Set.of(Season.WINTER, Season.AUTUMN)),
                item("sneakers", ItemType.SHOES, Fabric.SYNTHETIC, Set.of(Season.SPRING, Season.SUMMER))));
        assertVerdict(v, false, Code.SHOES_NOT_FOR_SNOW, List.of(id("sneakers")));
    }

    @Test
    void shoes_ok_says_which_case() {
        WeatherVerdict dry = verdict(Check.SHOES, -3, false, false, List.of(
                item("sneakers", ItemType.SHOES, Fabric.SYNTHETIC, Set.of(Season.SUMMER))));
        assertVerdict(dry, true, Code.SHOES_OK, List.of(id("sneakers")));
        assertTrue(dry.reason().contains("no snow"), dry.reason());

        WeatherVerdict winter = verdict(Check.SHOES, -3, false, true, List.of(
                item("boots", ItemType.SHOES, Fabric.LEATHER, Set.of(Season.WINTER))));
        assertVerdict(winter, true, Code.SHOES_OK, List.of(id("boots")));
        assertTrue(winter.reason().contains("winter shoes"), winter.reason());

        WeatherVerdict none = verdict(Check.SHOES, -3, false, true, List.of(
                item("coat", ItemType.OUTERWEAR, Fabric.WOOL, ALL)));
        assertVerdict(none, true, Code.SHOES_OK, List.of());
        assertTrue(none.reason().contains("no shoes"), none.reason());
    }

    @AfterAll
    static void every_code_has_a_test() {
        Set<Code> missing = new HashSet<>(EnumSet.allOf(Code.class));
        missing.removeAll(SEEN);
        assertEquals(Set.of(), missing, "codes without a test");
    }

    // --- helpers ---

    private static List<WeatherVerdict> check(int celsius, boolean rain, boolean snow, List<Item> items) {
        List<WeatherVerdict> verdicts = WeatherCheck.judge(items, new Weather(celsius, rain, snow));
        verdicts.forEach(v -> SEEN.add(v.code()));
        return verdicts;
    }

    private static WeatherVerdict verdict(Check which, int celsius, boolean rain, boolean snow, List<Item> items) {
        return check(celsius, rain, snow, items).stream().filter(v -> v.check() == which).findFirst().orElseThrow();
    }

    private static void assertVerdict(WeatherVerdict v, boolean goes, Code code, List<ItemId> items) {
        assertEquals(code, v.code(), v.reason());
        assertEquals(goes, v.goes(), v.reason());
        assertEquals(items, v.items(), v.reason());
        assertTrue(v.reason().contains(" °C"), v.reason());
    }

    private static Item item(String id, ItemType type, Fabric fabric, Set<Season> seasons) {
        return new Item(id(id), "test " + id, type, Colour.BLACK, Pattern.PLAIN, fabric, seasons,
                Formality.CASUAL, ItemStatus.CLEAN);
    }

    private static ItemId id(String value) {
        return new ItemId(value);
    }
}
