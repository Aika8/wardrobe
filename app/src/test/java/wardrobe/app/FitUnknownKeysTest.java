package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.ItemCatalog;

/**
 * {@code POST /outfits/fit} refuses a body key the contract does not name ({@code FitRequest} and {@code Weather} have
 * {@code additionalProperties: false}): 400 {@code BAD_REQUEST} naming the key and the known ones, the key in
 * {@code fields}. A body of known keys only is answered as before. Uses {@link FitApiTest}'s invented catalogue.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FitUnknownKeysTest {

    @TestConfiguration
    static class InventedItems {
        @Bean
        @Primary
        ItemCatalog inventedCatalog() {
            return new InMemoryItemCatalog(FitApiTest.ITEMS);
        }
    }

    static final String ITEMS = "\"items\": [\"fit-shirt\", \"fit-trousers\", \"fit-boots\"]";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aMisspeltOccasionIsRefused() throws Exception {
        JsonNode error = refused("{" + ITEMS + ", \"ocasion\": \"OFFICE\"}");

        assertTrue(error.get("message").asString().startsWith("ocasion:"), error.toString());
        assertTrue(error.get("message").asString().contains("items, occasion, weather"), error.toString());
        assertEquals(List.of("ocasion"), FitApiTest.strings(error.get("fields")));
    }

    @Test
    void aTopLevelCelsiusIsRefused() throws Exception {
        JsonNode error = refused("{" + ITEMS + ", \"celsius\": -15}");

        assertTrue(error.get("message").asString().startsWith("celsius:"), error.toString());
        assertTrue(error.get("message").asString().contains("items, occasion, weather"), error.toString());
        assertEquals(List.of("celsius"), FitApiTest.strings(error.get("fields")));
    }

    @Test
    void theFirstUnknownKeyInBodyOrderIsNamed() throws Exception {
        JsonNode error = refused("{\"ocasion\": \"OFFICE\", " + ITEMS + ", \"celsius\": -15}");

        assertEquals(List.of("ocasion"), FitApiTest.strings(error.get("fields")));
    }

    @Test
    void anUnknownWeatherKeyIsRefused() throws Exception {
        JsonNode error = refused(
                "{" + ITEMS + ", \"weather\": {\"celsius\": -15, \"rain\": false, \"snow\": true, \"wind\": 3}}");

        assertTrue(error.get("message").asString().startsWith("weather.wind:"), error.toString());
        assertTrue(error.get("message").asString().contains("celsius, rain, snow"), error.toString());
        assertEquals(List.of("weather.wind"), FitApiTest.strings(error.get("fields")));
    }

    @Test
    void anEmptyKeyIsRefusedWithoutAnEmptyField() throws Exception {
        JsonNode error = refused("{\"items\":[\"white-shirt\"],\"\":1}");

        assertEquals("an empty key is not a field of this request; the fields are items, occasion, weather",
                error.get("message").asString(), error.toString());
        assertTrue(error.get("fields") == null, error.toString());
    }

    @Test
    void anEmptyWeatherKeyNamesTheWeather() throws Exception {
        JsonNode error = refused(
                "{" + ITEMS + ", \"weather\": {\"celsius\": -15, \"rain\": false, \"snow\": true, \"\": 3}}");

        assertTrue(error.get("message").asString().startsWith("weather: an empty key"), error.toString());
        assertTrue(error.get("message").asString().contains("celsius, rain, snow"), error.toString());
        assertEquals(List.of("weather"), FitApiTest.strings(error.get("fields")));
    }

    @Test
    void aBodyOfKnownKeysIsAnsweredAsBefore() throws Exception {
        String body = "{" + ITEMS + ", \"occasion\": \"OFFICE\","
                + " \"weather\": {\"celsius\": -15, \"rain\": false, \"snow\": true}}";
        HttpResponse<String> res = post(body);

        assertEquals(200, res.statusCode(), res.body());
        List<Error> invalid = FitApiTest.ANSWER.validate(res.body(), InputFormat.JSON);
        assertTrue(invalid.isEmpty(), invalid.toString());
        JsonNode answer = json.readTree(res.body());
        assertEquals(false, answer.get("ok").asBoolean(), answer.toString()); // no coat at -15 °C with snow
    }

    JsonNode refused(String body) throws Exception {
        HttpResponse<String> res = post(body);
        assertEquals(400, res.statusCode(), res.body());
        List<Error> invalid = FitApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(invalid.isEmpty(), invalid.toString());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString());
        return error;
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/outfits/fit"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
