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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.ItemCatalog;

/**
 * An enum value in a request body is only its name (AUTO-20261214-2): a number or a digit string where the contract
 * says an {@code ItemStatus} or a card enum is refused with 400 {@code BAD_REQUEST}, not read as the enum's ordinal
 * and applied. Runs on its own seed catalogue and restores the shirt, so other tests see the sample unchanged.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class StrictEnumBodyApiTest {

    static final String STATUS = "/items/white-shirt/status";

    @TestConfiguration
    static class SeedItems {
        @Bean
        @Primary
        ItemCatalog seedCatalog() {
            return new InMemoryItemCatalog();
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @AfterEach
    void restoreShirt() throws Exception {
        if (!"CLEAN".equals(shirtStatus())) {
            send("PUT", STATUS, "{\"status\":\"CLEAN\"}");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "\"1\"", "0", "\"0\"", "3"})
    void aStatusByIndexIsRefusedAndNothingChanges(String status) throws Exception {
        assertRefused(send("PUT", STATUS, "{\"status\":" + status + "}"));

        assertEquals("CLEAN", shirtStatus());
    }

    @Test
    void aReturnStatusByIndexIsRefusedAsUnreadable() throws Exception {
        assertRefused(send("POST", "/trips/returns", "{\"items\":[{\"id\":\"white-shirt\",\"status\":1}]}"));

        assertEquals("CLEAN", shirtStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "\"0\""})
    void aCardEnumByIndexIsRefused(String type) throws Exception {
        assertRefused(send("POST", "/buy/check", """
                {"type": %s, "colour": "WHITE", "pattern": "PLAIN", "fabric": "COTTON",
                 "seasons": ["SPRING", "SUMMER"], "formality": "BUSINESS"}""".formatted(type)));
    }

    @Test
    void aStatusByNameIsStillApplied() throws Exception {
        HttpResponse<String> res = send("PUT", STATUS, "{\"status\":\"IN_WASH\"}");

        assertEquals(200, res.statusCode(), res.body());
        assertEquals("IN_WASH", shirtStatus());
    }

    void assertRefused(HttpResponse<String> res) {
        assertEquals(400, res.statusCode(), res.body());
        List<Error> invalid = FitApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(invalid.isEmpty(), invalid.toString());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), res.body());
    }

    String shirtStatus() throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port
                + "/items/white-shirt")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return json.readTree(res.body()).get("status").asString();
    }

    HttpResponse<String> send(String method, String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
