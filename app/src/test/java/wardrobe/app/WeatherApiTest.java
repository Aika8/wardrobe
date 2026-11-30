package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.Season;
import wardrobe.domain.weather.Weather;
import wardrobe.domain.weather.WeatherBand;
import wardrobe.domain.weather.WeatherNeeds;

/**
 * {@code GET /weather/needs} over real HTTP: one request per band, each answer the domain's {@link WeatherNeeds} with
 * seasons in enum order, every body valid against the contract ({@code api/openapi.yaml}); a missing, non-integer or
 * out-of-range celsius and a non-boolean rain or snow give 400 {@code Error} naming the parameter.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WeatherApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema NEEDS =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/WeatherNeeds"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void freezingWithSnow() throws Exception {
        JsonNode body = asTheDomainSays(-5, false, true, WeatherBand.FREEZING);
        assertEquals("REQUIRED", body.get("outerwear").asString());
        assertTrue(body.get("snowShoes").asBoolean(), body.toString());
    }

    @Test
    void cold() throws Exception {
        asTheDomainSays(5, false, false, WeatherBand.COLD);
    }

    @Test
    void mild() throws Exception {
        JsonNode body = asTheDomainSays(15, false, false, WeatherBand.MILD);
        assertEquals("OPTIONAL", body.get("outerwear").asString());
    }

    @Test
    void warm() throws Exception {
        asTheDomainSays(22, false, false, WeatherBand.WARM);
    }

    @Test
    void hotWithRain() throws Exception {
        JsonNode body = asTheDomainSays(30, true, false, WeatherBand.HOT);
        assertEquals("REQUIRED", body.get("outerwear").asString(), "rain asks for a raincoat even in the heat");
        assertEquals("[\"SUMMER\"]", body.get("seasons").toString());
    }

    @Test
    void rainAndSnowDefaultToFalse() throws Exception {
        HttpResponse<String> response = get("celsius=30");
        assertEquals(200, response.statusCode(), response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("NOT_WANTED", body.get("outerwear").asString(), body.toString());
        assertEquals(false, body.get("snowShoes").asBoolean(), body.toString());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "''                      | celsius",
            "rain=true               | celsius",
            "celsius=                | celsius",
            "celsius=warm            | celsius",
            "celsius=1.5             | celsius",
            "celsius=61              | celsius",
            "celsius=-61             | celsius",
            "celsius=99999999999     | celsius",
            "celsius=10&rain=maybe   | rain",
            "celsius=10&snow=2       | snow"})
    void badInputIsA400NamingTheParameter(String query, String parameter) throws Exception {
        HttpResponse<String> response = get(query);
        assertEquals(400, response.statusCode(), query + " → " + response.body());
        assertValid(ERROR, response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString());
        assertTrue(body.get("message").asString().contains(parameter), body.toString());
    }

    @Test
    void theRangeEndsAreAccepted() throws Exception {
        assertEquals(200, get("celsius=-60").statusCode());
        assertEquals(200, get("celsius=60").statusCode());
    }

    private JsonNode asTheDomainSays(int celsius, boolean rain, boolean snow, WeatherBand band) throws Exception {
        HttpResponse<String> response = get("celsius=" + celsius + "&rain=" + rain + "&snow=" + snow);
        assertEquals(200, response.statusCode(), response.body());
        assertValid(NEEDS, response.body());
        JsonNode body = json.readTree(response.body());

        WeatherNeeds expected = WeatherNeeds.of(new Weather(celsius, rain, snow));
        assertEquals(band, expected.band(), "the test's band for " + celsius);
        assertEquals(expected.celsius(), body.get("celsius").asInt());
        assertEquals(expected.band().name(), body.get("band").asString());
        assertEquals(expected.outerwear().name(), body.get("outerwear").asString());
        assertEquals(expected.snowShoes(), body.get("snowShoes").asBoolean());
        List<String> seasons = new ArrayList<>();
        body.get("seasons").forEach(s -> seasons.add(s.asString()));
        assertEquals(EnumSet.copyOf(expected.seasons()).stream().map(Season::name).toList(), seasons,
                "seasons in enum order");
        return body;
    }

    private HttpResponse<String> get(String query) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/weather/needs?" + query))
                .GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static void assertValid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + body);
    }
}
