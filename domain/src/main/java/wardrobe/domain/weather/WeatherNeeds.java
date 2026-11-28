package wardrobe.domain.weather;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import wardrobe.domain.Item;
import wardrobe.domain.Season;

/**
 * What a day's weather asks of an outfit: the band, the seasons of item that suit it, whether outerwear is needed
 * and whether shoes must be for snow. Rain or snow make outerwear {@link Outerwear#REQUIRED} in every band, the heat
 * too (a raincoat).
 */
public record WeatherNeeds(int celsius, WeatherBand band, Set<Season> seasons, Outerwear outerwear,
                           boolean snowShoes) {

    public WeatherNeeds {
        Objects.requireNonNull(band, "band");
        Objects.requireNonNull(outerwear, "outerwear");
        seasons = Set.copyOf(Objects.requireNonNull(seasons, "seasons"));
    }

    public static WeatherNeeds of(Weather weather) {
        Objects.requireNonNull(weather, "weather");
        WeatherBand band = WeatherBand.of(weather.celsius());
        Outerwear outerwear = weather.rain() || weather.snow() ? Outerwear.REQUIRED : band.outerwear();
        return new WeatherNeeds(weather.celsius(), band, band.seasons(), outerwear, weather.snow());
    }

    /** Whether at least one of the item's seasons suits the weather. */
    public boolean allowsSeason(Item item) {
        return !Collections.disjoint(item.seasons(), seasons);
    }
}
