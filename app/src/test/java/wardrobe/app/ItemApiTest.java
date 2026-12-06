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
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code GET /items/{id}} over real HTTP against the seed catalogue: every item answers as the contract's {@code Item}
 * and equals the same item in {@code GET /items} (its {@code next} included); an unknown id, URL-encoded characters
 * included, is a 404 {@code Error} with code {@code UNKNOWN_ITEM}, never a 500; a blank id is a 400.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ItemApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ITEM = schema("Item");
    static final Schema ERROR = schema("Error");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void everyItemEqualsTheSameItemInTheList() throws Exception {
        HttpResponse<String> list = get("/items");
        assertEquals(200, list.statusCode(), list.body());
        JsonNode items = json.readTree(list.body());
        assertTrue(items.isArray() && !items.isEmpty(), list.body());

        for (JsonNode expected : items) {
            String id = expected.get("id").asString();
            HttpResponse<String> res = get("/items/" + id);
            assertEquals(200, res.statusCode(), id + ": " + res.body());
            valid(ITEM, res.body());
            assertEquals(expected, json.readTree(res.body()), id);
        }
    }

    @Test
    void anItemCarriesItsNextStatuses() throws Exception {
        HttpResponse<String> res = get("/items/blue-jeans");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode jeans = json.readTree(res.body());
        assertEquals("IN_WASH", jeans.get("status").asString(), res.body());
        assertTrue(jeans.get("next").isArray() && !jeans.get("next").isEmpty(), res.body());
    }

    @Test
    void anUnknownIdIs404() throws Exception {
        assertUnknown("/items/no-such-item", "no-such-item");
    }

    @Test
    void anIdWithUrlEncodedCharactersIs404Not500() throws Exception {
        assertUnknown("/items/white%20shirt", "white shirt");
        assertUnknown("/items/caf%C3%A9", "café");
    }

    @Test
    void aBlankIdIs400() throws Exception {
        HttpResponse<String> res = get("/items/%20");

        assertEquals(400, res.statusCode(), res.body());
        valid(ERROR, res.body());
        assertEquals("BAD_REQUEST", json.readTree(res.body()).get("code").asString(), res.body());
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    void assertUnknown(String path, String id) throws Exception {
        HttpResponse<String> res = get(path);

        assertEquals(404, res.statusCode(), path + ": " + res.body());
        valid(ERROR, res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains(id), error.toString());
    }

    static void valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "violated: " + errors + " in " + body);
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
