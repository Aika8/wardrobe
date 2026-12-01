package wardrobe.app.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.suggest.RepeatContext;
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.suggest.SuggestRequest;
import wardrobe.domain.wear.WearLog;
import wardrobe.domain.weather.Weather;

/**
 * REST adapter: the outfit of the day (contract: {@code api/openapi.yaml}, {@code GET /outfits/today}). Asks
 * {@link Suggest#standard()} for at most {@link Suggest#TODAY_LIMIT} outfits for the occasion and weather, with a
 * {@link RepeatContext} of the catalogue, the {@link WearLog}, today from the server's {@link Clock} and
 * {@link Suggest#DEFAULT_REPEAT_DAYS}; {@link SuggestionViews} shapes the answer. It decides nothing itself: what is
 * suggested and what counts as a repeat are {@link Suggest}'s, the celsius range is {@link Weather}'s. Bad or missing
 * parameters become a 400 in {@link TodayErrors}.
 */
@RestController
public class TodayController {

    private final ItemCatalog catalog;
    private final WearLog wearLog;
    private final Clock clock;
    private final Suggest suggest = Suggest.standard();

    public TodayController(ItemCatalog catalog, WearLog wearLog, Clock clock) {
        this.catalog = catalog;
        this.wearLog = wearLog;
        this.clock = clock;
    }

    @GetMapping("/outfits/today")
    public SuggestionViews.SuggestResultView today(
            @RequestParam Occasion occasion,
            @RequestParam int celsius,
            @RequestParam(defaultValue = "false") boolean rain,
            @RequestParam(defaultValue = "false") boolean snow) {
        Weather weather = new Weather(celsius, rain, snow);
        Day today = new Day(LocalDate.now(clock).toEpochDay());
        var items = catalog.all();
        RepeatContext repeat = new RepeatContext(items, wearLog.all(), today, Suggest.DEFAULT_REPEAT_DAYS);
        SuggestRequest request = new SuggestRequest(Suggest.TODAY_LIMIT, Optional.empty(), Optional.of(occasion),
                Optional.of(weather), Optional.of(repeat));
        return SuggestionViews.of(suggest.suggest(items, request));
    }
}
