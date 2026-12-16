package wardrobe.domain.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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

/** Every weather reason that lists items names them as a person reads them: "Name (id)"; {@code items} stay ids. */
class WeatherReasonNamesTest {

    private static final Set<Season> SPRING_TO_AUTUMN = EnumSet.of(Season.SPRING, Season.SUMMER, Season.AUTUMN);
    private static final Item SNEAKERS = item("white-sneakers", "White sneakers", ItemType.SHOES, Fabric.COTTON,
            SPRING_TO_AUTUMN);

    @Test
    void shoes_reason_names_the_shoes_in_the_snow() {
        WeatherVerdict v = verdict(Check.SHOES, -5, false, true, List.of(SNEAKERS));
        assertEquals(Code.SHOES_NOT_FOR_SNOW, v.code());
        assertEquals("White sneakers (white-sneakers) is not winter shoes, and it snows at -5 °C", v.reason());
        assertEquals(List.of(new ItemId("white-sneakers")), v.items());
    }

    @Test
    void season_reason_names_the_item() {
        WeatherVerdict v = verdict(Check.SEASON, -5, false, true, List.of(SNEAKERS));
        assertEquals(Code.WRONG_SEASON, v.code());
        assertTrue(v.reason().startsWith("White sneakers (white-sneakers) is not for freezing weather"), v.reason());
        assertEquals(List.of(new ItemId("white-sneakers")), v.items());
    }

    @Test
    void two_items_are_named_each_with_its_id() {
        WeatherVerdict v = verdict(Check.SEASON, -5, false, false, List.of(
                item("a", "A", ItemType.TOP, Fabric.COTTON, Set.of(Season.SUMMER)),
                item("b", "B", ItemType.BOTTOM, Fabric.COTTON, Set.of(Season.SUMMER))));
        assertTrue(v.reason().startsWith("A (a), B (b) are not for "), v.reason());
        assertEquals(List.of(new ItemId("a"), new ItemId("b")), v.items());
    }

    @Test
    void unknown_fabric_reason_names_the_item() {
        WeatherVerdict v = verdict(Check.FABRIC, -5, false, false, List.of(
                item("coat", "Grey coat", ItemType.OUTERWEAR, Fabric.UNKNOWN, EnumSet.allOf(Season.class))));
        assertEquals(Code.UNKNOWN_FABRIC, v.code());
        assertTrue(v.reason().startsWith("the fabric of Grey coat (coat) is not known"), v.reason());
        assertEquals(List.of(new ItemId("coat")), v.items());
    }

    @Test
    void outerwear_not_wanted_reason_names_the_item() {
        WeatherVerdict v = verdict(Check.OUTERWEAR, 30, false, false, List.of(
                item("coat", "Grey coat", ItemType.OUTERWEAR, Fabric.WOOL, EnumSet.allOf(Season.class))));
        assertEquals(Code.OUTERWEAR_NOT_WANTED, v.code());
        assertTrue(v.reason().startsWith("Grey coat (coat) is too warm"), v.reason());
        assertEquals(List.of(new ItemId("coat")), v.items());
    }

    private static WeatherVerdict verdict(Check which, int celsius, boolean rain, boolean snow, List<Item> items) {
        return WeatherCheck.judge(items, new Weather(celsius, rain, snow)).stream()
                .filter(v -> v.check() == which).findFirst().orElseThrow();
    }

    private static Item item(String id, String name, ItemType type, Fabric fabric, Set<Season> seasons) {
        return new Item(new ItemId(id), name, type, Colour.WHITE, Pattern.PLAIN, fabric, seasons,
                Formality.CASUAL, ItemStatus.CLEAN);
    }
}
