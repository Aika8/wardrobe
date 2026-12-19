package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.app.AvatarApiTest.MIDDLE;
import static wardrobe.app.AvatarApiTest.item;
import static wardrobe.app.AvatarApiTest.request;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code POST /avatar/dress}: a garment size key the contract ({@code GarmentSize}) does not know is a 400 naming
 * the key and the six known fields, instead of being dropped silently (a sleeve 9 cm short answered «no notes»).
 * Known keys and an empty size still answer 200. Read-only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AvatarSizeKeysTest {

    static final String SIX = "chest, waist, hips, length, sleeve, inseam";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void misspelledSleeveIsRefusedNamingItAndTheSixFields() throws Exception {
        HttpResponse<String> res = post(request(MIDDLE, item("white-shirt", "{\"chest\": 980, \"sleeves\": 480}")));

        assertEquals(400, res.statusCode(), res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), res.body());
        String message = error.get("message").asString();
        assertTrue(message.startsWith("items[0].size.sleeves:"), message);
        assertTrue(message.contains(SIX), message);
    }

    @Test
    void theFirstUnknownKeyOfTheRightItemIsNamed() throws Exception {
        HttpResponse<String> res = post(request(MIDDLE, item("white-shirt", null),
                item("navy-trousers", "{\"waist\": 720, \"rise\": 250, \"colour\": 1}")));

        assertEquals(400, res.statusCode(), res.body());
        String message = json.readTree(res.body()).get("message").asString();
        assertTrue(message.startsWith("items[1].size.rise:"), message);
    }

    @Test
    void anUnknownKeyIsRefusedEvenWhenItsValueIsNull() throws Exception {
        HttpResponse<String> res = post(request(MIDDLE, item("white-shirt", "{\"sleeves\": null}")));

        assertEquals(400, res.statusCode(), res.body());
        assertTrue(json.readTree(res.body()).get("message").asString().startsWith("items[0].size.sleeves:"),
                res.body());
    }

    @Test
    void allSixKnownKeysAnswer200() throws Exception {
        HttpResponse<String> res = post(request(MIDDLE, item("white-shirt",
                "{\"chest\": 980, \"waist\": 800, \"hips\": 1000, \"length\": 700, \"sleeve\": 600, \"inseam\": 1}")));

        assertEquals(200, res.statusCode(), res.body());
    }

    @Test
    void anEmptySizeAnswers200() throws Exception {
        HttpResponse<String> res = post(request(MIDDLE, item("white-shirt", "{}")));

        assertEquals(200, res.statusCode(), res.body());
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/avatar/dress"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
