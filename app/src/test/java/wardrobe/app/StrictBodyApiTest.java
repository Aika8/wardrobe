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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Request bodies are read as strictly as the contract describes them (AUTO-20261130-2, issue #109): a field the
 * request schema does not name ({@code additionalProperties: false}) and a number where an item id must be a string
 * are refused with 400 {@code Error}, not dropped or coerced into an id that is then answered 404. A body the contract
 * allows is still answered 200. Uses the sample catalogue.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StrictBodyApiTest {

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @ValueSource(strings = {"/outfits/check", "/outfits/fit"})
    void anUnknownFieldIsRefused(String path) throws Exception {
        assertRefused(post(path, "{\"items\":[\"white-shirt\"],\"extra\":1}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/outfits/check", "/outfits/fit"})
    void aNumberItemIdIsRefusedNotLookedUp(String path) throws Exception {
        assertRefused(post(path, "{\"items\":[5]}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/outfits/check", "/outfits/fit"})
    void aBooleanItemIdIsRefused(String path) throws Exception {
        assertRefused(post(path, "{\"items\":[true]}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/outfits/check", "/outfits/fit"})
    void aBodyTheContractAllowsIsStillAnswered(String path) throws Exception {
        HttpResponse<String> res = post(path, "{\"items\":[\"white-shirt\",\"navy-trousers\"]}");

        assertEquals(200, res.statusCode(), res.body());
    }

    void assertRefused(HttpResponse<String> res) {
        assertEquals(400, res.statusCode(), res.body());
        List<Error> invalid = FitApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(invalid.isEmpty(), invalid.toString());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), res.body());
    }

    HttpResponse<String> post(String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
