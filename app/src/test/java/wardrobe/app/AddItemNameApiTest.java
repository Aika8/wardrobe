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
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * AUTO-20261210-15: {@code POST /items} refuses a name the domain's {@code ConfirmCard} refuses (over 80 characters,
 * or a line break inside) with a 400 {@code BAD_REQUEST}, {@code fields: ["name"]}, and adds nothing; a complete card
 * with a normal name is still a 201, and an incomplete card with a long name is still {@code INCOMPLETE_CARD}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AddItemNameApiTest {

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aNameOf500LettersIs400BadRequestNamingNameAndAddsNothing() throws Exception {
        int before = items().size();
        Map<String, Object> card = AddItemApiTest.card();
        card.put("name", "a".repeat(500));

        HttpResponse<String> res = post(card);

        JsonNode error = error(res);
        assertEquals("BAD_REQUEST", error.get("code").asString());
        assertEquals(List.of("name"), AddItemApiTest.strings(error.get("fields")));
        assertTrue(error.get("message").asString().startsWith("name: an item name has 1–80 characters"),
                res.body());
        assertEquals(before, items().size());
    }

    @Test
    void aLineBreakInsideTheNameIs400NamingName() throws Exception {
        int before = items().size();
        Map<String, Object> card = AddItemApiTest.card();
        card.put("name", "Green\nlinen shirt");

        JsonNode error = error(post(card));

        assertEquals(List.of("name"), AddItemApiTest.strings(error.get("fields")));
        assertEquals(before, items().size());
    }

    @Test
    void eightyCyrillicLettersAre201() throws Exception {
        Map<String, Object> card = AddItemApiTest.card();
        card.put("name", "ё".repeat(80));

        HttpResponse<String> res = post(card);

        assertEquals(201, res.statusCode(), res.body());
        assertEquals("ё".repeat(80), json.readTree(res.body()).get("name").asString());
    }

    @Test
    void aNormalNameIsStill201() throws Exception {
        int before = items().size();

        HttpResponse<String> res = post(AddItemApiTest.card());

        assertEquals(201, res.statusCode(), res.body());
        assertEquals(before + 1, items().size());
    }

    @Test
    void anIncompleteCardWithALongNameIsStillIncomplete() throws Exception {
        JsonNode error = error(post(Map.of("name", "a".repeat(500))));

        assertEquals("INCOMPLETE_CARD", error.get("code").asString());
    }

    JsonNode error(HttpResponse<String> res) throws Exception {
        assertEquals(400, res.statusCode(), res.body());
        List<Error> errors = AddItemApiTest.ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + res.body());
        return json.readTree(res.body());
    }

    JsonNode items() throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return json.readTree(res.body());
    }

    HttpResponse<String> post(Map<String, Object> card) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(card)))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
