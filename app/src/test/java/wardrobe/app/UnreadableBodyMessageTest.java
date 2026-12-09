package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An unreadable body answers 400 {@code BAD_REQUEST} with an example of the body of the path it was sent to, over
 * real HTTP: {@code POST /cards/parse} names {@code answer} and not the status example; the status, avatar and
 * outfit-check paths keep their own examples.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UnreadableBodyMessageTest {

    static final String STATUS_MESSAGE =
            "the body must be JSON like {\"status\": \"IN_WASH\"} with one of CLEAN, IN_WASH, IN_REPAIR, ON_TRIP";
    static final String AVATAR_MESSAGE = "the body must be JSON like {\"measurements\": {\"height\": 1650, ...},"
            + " \"items\": [{\"id\": \"white-shirt\", \"size\": {\"chest\": 960}}]} with whole millimetres";
    static final String OUTFITS_MESSAGE = "the body must be JSON like {\"items\": [\"white-shirt\", \"navy-trousers\"]}";

    static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int port;

    @ParameterizedTest
    @ValueSource(strings = {"[]", "null", "{\"answer\": {}}", "{\"answer\": [1]}", "{"})
    void anUnreadableCardBodyNamesTheAnswer(String body) throws Exception {
        String message = badRequest("POST", "/cards/parse", body);
        assertTrue(message.contains("\"answer\""), message);
        assertFalse(message.contains("status"), message);
        assertFalse(message.contains("IN_WASH"), message);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "null", "{\"status\": \"DIRTY\"}"})
    void theStatusPathKeepsTheStatusExample(String body) throws Exception {
        assertEquals(STATUS_MESSAGE, badRequest("PUT", "/items/white-shirt/status", body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "null"})
    void theAvatarPathKeepsItsExample(String body) throws Exception {
        assertEquals(AVATAR_MESSAGE, badRequest("POST", "/avatar/dress", body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "null"})
    void theOutfitCheckPathKeepsItsExample(String body) throws Exception {
        assertEquals(OUTFITS_MESSAGE, badRequest("POST", "/outfits/check", body));
    }

    private String badRequest(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> res;
        try (HttpClient client = HttpClient.newHttpClient()) {
            res = client.send(request, HttpResponse.BodyHandlers.ofString());
        }
        assertEquals(400, res.statusCode(), res.body());
        JsonNode error = JSON.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString());
        return error.get("message").asString();
    }
}
