package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
 * {@code POST /outfits/fit} refuses an empty key name like any unknown key (400 {@code BAD_REQUEST}), but keeps to the
 * contract's {@code Error} schema, whose {@code fields} items have {@code minLength: 1} (AUTO-20261213-12): at the top
 * level {@code fields} is left out, inside {@code weather} it names {@code weather}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FitEmptyKeyTest {

    @TestConfiguration
    static class InventedItems {
        @Bean
        @Primary
        ItemCatalog inventedCatalog() {
            return new InMemoryItemCatalog(FitApiTest.ITEMS);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void anEmptyKeyIsRefusedWithoutAnEmptyField() throws Exception {
        JsonNode error = refused("{\"items\":[\"white-shirt\"],\"\":1}");

        assertEquals("an empty key is not a field of this request; the fields are items, occasion, weather",
                error.get("message").asString(), error.toString());
        assertNull(error.get("fields"), error.toString());
    }

    @Test
    void anEmptyWeatherKeyNamesTheWeather() throws Exception {
        JsonNode error = refused("{" + FitUnknownKeysTest.ITEMS
                + ", \"weather\": {\"celsius\": -15, \"rain\": false, \"snow\": true, \"\": 3}}");

        assertTrue(error.get("message").asString().startsWith("weather: an empty key"), error.toString());
        assertTrue(error.get("message").asString().contains("celsius, rain, snow"), error.toString());
        assertEquals(List.of("weather"), FitApiTest.strings(error.get("fields")));
    }

    JsonNode refused(String body) throws Exception {
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/outfits/fit"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(400, res.statusCode(), res.body());
        List<Error> invalid = FitApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(invalid.isEmpty(), invalid.toString());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString());
        return error;
    }
}
