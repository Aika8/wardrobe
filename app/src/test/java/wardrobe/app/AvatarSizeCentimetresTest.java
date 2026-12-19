package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

/** {@code POST /avatar/dress} refuses a garment girth given in centimetres with a hint; lengths pass. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AvatarSizeCentimetresTest {

    static final String MEASUREMENTS = "{\"height\": 1650, \"shoulders\": 380, \"chest\": 880, \"waist\": 700,"
            + " \"hips\": 960, \"arm\": 580, \"inseam\": 780}";

    final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Test
    void aShirtChestInCentimetresIs400WithAHint() throws Exception {
        HttpResponse<String> res = dress("white-shirt", "{\"chest\": 98, \"sleeve\": 60}");
        assertEquals(400, res.statusCode(), res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), res.body());
        String message = error.get("message").asString();
        assertTrue(message.startsWith("items[0].size.chest: 98 mm is less than 300 mm"), message);
        assertTrue(message.contains("in centimetres? 98 cm is 980 mm"), message);
    }

    @Test
    void trousersWaistAndHipsInCentimetresAre400() throws Exception {
        HttpResponse<String> waist = dress("navy-trousers", "{\"waist\": 72, \"inseam\": 790}");
        assertEquals(400, waist.statusCode(), waist.body());
        assertTrue(json.readTree(waist.body()).get("message").asString()
                .startsWith("items[0].size.waist: 72 mm is less than 300 mm"), waist.body());
        HttpResponse<String> hips = dress("navy-trousers", "{\"waist\": 720, \"hips\": 100}");
        assertEquals(400, hips.statusCode(), hips.body());
        assertTrue(json.readTree(hips.body()).get("message").asString()
                .startsWith("items[0].size.hips: 100 mm is less than 300 mm"), hips.body());
    }

    @Test
    void shortLengthsAndAGirthOf300Pass() throws Exception {
        HttpResponse<String> res = dress("white-shirt", "{\"chest\": 300, \"sleeve\": 60, \"length\": 100}");
        assertEquals(200, res.statusCode(), res.body());
    }

    HttpResponse<String> dress(String id, String size) throws Exception {
        String body = "{\"measurements\": " + MEASUREMENTS + ", \"items\": [{\"id\": \"" + id + "\", \"size\": "
                + size + "}]}";
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/avatar/dress"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
