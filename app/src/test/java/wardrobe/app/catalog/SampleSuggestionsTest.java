package wardrobe.app.catalog;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.suggest.SuggestRequest;
import wardrobe.domain.suggest.SuggestResult;
import wardrobe.domain.weather.Weather;

/**
 * The sample wardrobe has at least one suggestion for every occasion and every kind of weather (WR-061), so a demo
 * with the {@code sample} profile never shows an empty "outfit of the day". Plain JUnit: no Spring context.
 */
class SampleSuggestionsTest {

    private static final List<Weather> WEATHERS = List.of(
            new Weather(-10, false, true),
            new Weather(5, true, false),
            new Weather(15, false, false),
            new Weather(22, false, false),
            new Weather(30, false, false));

    static Stream<Arguments> cases() {
        List<Arguments> cases = new ArrayList<>();
        for (Occasion occasion : Occasion.values()) {
            for (Weather weather : WEATHERS) {
                cases.add(Arguments.of(occasion, weather));
            }
        }
        return cases.stream();
    }

    @ParameterizedTest(name = "{0} at {1}")
    @MethodSource("cases")
    void atLeastOneSuggestion(Occasion occasion, Weather weather) {
        SuggestResult result = Suggest.standard().suggest(SampleWardrobe.items(), new SuggestRequest(
                Suggest.TODAY_LIMIT, Optional.empty(), Optional.of(occasion), Optional.of(weather), Optional.empty()));
        assertFalse(result.suggestions().isEmpty(), () -> occasion + " at " + weather + ": no suggestion; rejections "
                + result.rejections() + ", missing " + result.missing());
    }
}
