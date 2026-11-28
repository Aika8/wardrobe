package wardrobe.domain.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;

class WeatherNeedsTest {

    @ParameterizedTest
    @ValueSource(ints = {-60, 60, 0, 15})
    void accepts_celsius_inside_the_range(int celsius) {
        assertEquals(celsius, new Weather(celsius, false, false).celsius());
    }

    @ParameterizedTest
    @ValueSource(ints = {-61, 61, Integer.MIN_VALUE, Integer.MAX_VALUE})
    void rejects_celsius_outside_the_range_naming_the_value(int celsius) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Weather(celsius, false, false));
        assertTrue(e.getMessage().contains(String.valueOf(celsius)), e.getMessage());
    }

    @ParameterizedTest
    @CsvSource({
        "-60, FREEZING", "0, FREEZING", "1, COLD",
        "10, COLD", "11, MILD",
        "18, MILD", "19, WARM",
        "25, WARM", "26, HOT", "60, HOT"
    })
    void every_band_boundary_on_both_sides(int celsius, WeatherBand band) {
        assertEquals(band, WeatherBand.of(celsius));
    }

    @Test
    void bands_state_their_seasons_and_outerwear() {
        assertEquals(Set.of(Season.WINTER), WeatherBand.FREEZING.seasons());
        assertEquals(Set.of(Season.AUTUMN, Season.WINTER, Season.SPRING), WeatherBand.COLD.seasons());
        assertEquals(Set.of(Season.SPRING, Season.AUTUMN), WeatherBand.MILD.seasons());
        assertEquals(Set.of(Season.SPRING, Season.SUMMER), WeatherBand.WARM.seasons());
        assertEquals(Set.of(Season.SUMMER), WeatherBand.HOT.seasons());
        assertEquals(Outerwear.REQUIRED, WeatherBand.FREEZING.outerwear());
        assertEquals(Outerwear.REQUIRED, WeatherBand.COLD.outerwear());
        assertEquals(Outerwear.OPTIONAL, WeatherBand.MILD.outerwear());
        assertEquals(Outerwear.OPTIONAL, WeatherBand.WARM.outerwear());
        assertEquals(Outerwear.NOT_WANTED, WeatherBand.HOT.outerwear());
    }

    @Test
    void dry_weather_takes_the_band_as_it_is() {
        WeatherNeeds needs = WeatherNeeds.of(new Weather(15, false, false));
        assertEquals(new WeatherNeeds(15, WeatherBand.MILD, Set.of(Season.SPRING, Season.AUTUMN),
                Outerwear.OPTIONAL, false), needs);
        assertEquals(Outerwear.NOT_WANTED, WeatherNeeds.of(new Weather(30, false, false)).outerwear());
    }

    @ParameterizedTest
    @ValueSource(ints = {19, 25, 26, 40, 15})
    void rain_makes_outerwear_required_in_every_band_heat_too(int celsius) {
        assertEquals(Outerwear.REQUIRED, WeatherNeeds.of(new Weather(celsius, true, false)).outerwear());
    }

    @Test
    void snow_makes_outerwear_required_and_asks_for_snow_shoes() {
        WeatherNeeds needs = WeatherNeeds.of(new Weather(20, false, true));
        assertEquals(Outerwear.REQUIRED, needs.outerwear());
        assertTrue(needs.snowShoes());
        assertFalse(WeatherNeeds.of(new Weather(20, true, false)).snowShoes());
    }

    @Test
    void allows_an_item_when_one_of_its_seasons_suits() {
        WeatherNeeds mild = WeatherNeeds.of(new Weather(15, false, false));
        assertTrue(mild.allowsSeason(item(Season.SUMMER, Season.AUTUMN)));
        assertFalse(mild.allowsSeason(item(Season.SUMMER, Season.WINTER)));
        assertTrue(WeatherNeeds.of(new Weather(-5, false, false)).allowsSeason(item(Season.WINTER)));
        assertFalse(WeatherNeeds.of(new Weather(30, false, false)).allowsSeason(item(Season.WINTER)));
    }

    private static Item item(Season first, Season... more) {
        return new Item(new ItemId("t"), "test t", ItemType.TOP, Colour.BLACK, Pattern.PLAIN, Fabric.COTTON,
                EnumSet.of(first, more), Formality.CASUAL, ItemStatus.CLEAN);
    }
}
