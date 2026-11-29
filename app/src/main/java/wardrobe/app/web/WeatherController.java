package wardrobe.app.web;

import java.util.EnumSet;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Season;
import wardrobe.domain.weather.Weather;
import wardrobe.domain.weather.WeatherNeeds;

/**
 * REST adapter: what a day's weather asks of an outfit (contract: {@code api/openapi.yaml},
 * {@code GET /weather/needs}). The band, seasons, outerwear and snow shoes are the domain's {@link WeatherNeeds}; the
 * celsius range is {@link Weather}'s. Bad parameters become a 400 {@link ErrorView} in {@link WeatherErrors}.
 */
@RestController
public class WeatherController {

    /** JSON shape, schema {@code WeatherNeeds}; seasons in the order of {@link Season}. */
    public record WeatherNeedsView(int celsius, String band, List<String> seasons, String outerwear,
                                   boolean snowShoes) {

        static WeatherNeedsView of(WeatherNeeds needs) {
            List<String> seasons = needs.seasons().isEmpty()
                    ? List.of()
                    : EnumSet.copyOf(needs.seasons()).stream().map(Season::name).toList();
            return new WeatherNeedsView(needs.celsius(), needs.band().name(), seasons, needs.outerwear().name(),
                    needs.snowShoes());
        }
    }

    @GetMapping("/weather/needs")
    public WeatherNeedsView needs(@RequestParam int celsius,
                                  @RequestParam(defaultValue = "false") boolean rain,
                                  @RequestParam(defaultValue = "false") boolean snow) {
        return WeatherNeedsView.of(WeatherNeeds.of(new Weather(celsius, rain, snow)));
    }
}
