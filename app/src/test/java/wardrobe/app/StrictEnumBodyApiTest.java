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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An enum name in a request body is read only when it is exact (AUTO-20261214-7, issue #328): Jackson would trim
 * {@code "IN_WASH "} and apply it, but the contract's enums are exact string lists, so a padded name is refused with
 * 400 {@code Error} and nothing changes. An exact name is still answered 200. Uses the sample catalogue and changes
 * {@code navy-trousers}, so the context is thrown away afterwards.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class StrictEnumBodyApiTest {

    static final String CANDIDATE = """
            {"type": "SHOES", "colour": "%s", "pattern": "PLAIN", "fabric": "LEATHER",
             "seasons": [%s], "formality": "BUSINESS"}""";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @ValueSource(strings = {"IN_WASH ", " IN_WASH", "\tIN_WASH", "IN_WASH\n", " "})
    void aPaddedStatusIsRefusedAndTheItemStaysAsItWas(String status) throws Exception {
        HttpResponse<String> res = send("PUT", "/items/white-shirt/status",
                "{\"status\":" + json.writeValueAsString(status) + "}");

        assertRefused(res);
        assertEquals("CLEAN", get("/items/white-shirt").get("status").asString());
    }

    @Test
    void anExactStatusIsStillApplied() throws Exception {
        HttpResponse<String> res = send("PUT", "/items/navy-trousers/status", "{\"status\":\"IN_WASH\"}");

        assertEquals(200, res.statusCode(), res.body());
        assertEquals("IN_WASH", json.readTree(res.body()).get("status").asString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"WHITE ", " WHITE"})
    void aPaddedColourIsRefused(String colour) throws Exception {
        assertRefused(send("POST", "/buy/check", CANDIDATE.formatted(colour, "\"WINTER\"")));
    }

    @Test
    void aPaddedSeasonInAListIsRefused() throws Exception {
        assertRefused(send("POST", "/buy/check", CANDIDATE.formatted("WHITE", "\"WINTER \"")));
    }

    @Test
    void exactNamesAreStillAnswered() throws Exception {
        HttpResponse<String> res = send("POST", "/buy/check", CANDIDATE.formatted("WHITE", "\"WINTER\""));

        assertEquals(200, res.statusCode(), res.body());
    }

    void assertRefused(HttpResponse<String> res) {
        assertEquals(400, res.statusCode(), res.body());
        List<Error> invalid = FitApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(invalid.isEmpty(), invalid.toString());
        assertEquals("BAD_REQUEST", json.readTree(res.body()).get("code").asString(), res.body());
    }

    JsonNode get(String path) throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return json.readTree(res.body());
    }

    HttpResponse<String> send(String method, String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
