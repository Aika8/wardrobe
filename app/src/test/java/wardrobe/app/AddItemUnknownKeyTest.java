package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 * {@code POST /items} refuses a key the {@code NewItem} schema does not declare ({@code additionalProperties: false}):
 * a complete card with an extra or misspelt key is a 400 {@code BAD_REQUEST} naming that key in {@code fields}, and
 * nothing is added — the key is not silently dropped (intent 01, invariant 5). The same card without it is a 201.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AddItemUnknownKeyTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema NEW_ITEM =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/NewItem"));
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    static Map<String, Object> card() {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("name", "Green linen shirt");
        card.put("type", "TOP");
        card.put("colour", "GREEN");
        card.put("pattern", "PLAIN");
        card.put("fabric", "LINEN");
        card.put("seasons", List.of("SUMMER", "SPRING"));
        card.put("formality", "CASUAL");
        return card;
    }

    @Test
    void anExtraCutIs400NamingItAndAddsNothing() throws Exception {
        refused("cut", "SLIM");
    }

    @Test
    void aMisspeltKeyIs400NamingItAndAddsNothing() throws Exception {
        refused("colur", "RED");
    }

    @Test
    void aKeyNamedOthersIs400NamingItWhateverItsValue() throws Exception {
        refused("others", Map.of("cut", "SLIM"));
        refused("others", Map.of());
        refused("others", null);
        refused("others", "SLIM");
    }

    @Test
    void severalUndeclaredKeysAreNamedInTheOrderOfTheBody() throws Exception {
        Map<String, Object> card = card();
        card.put("zeta", "1");
        card.put("alpha", "2");
        card.put("mid", "3");

        JsonNode error = refusedBody(json.writeValueAsString(card));

        List<String> fields = new ArrayList<>();
        error.get("fields").forEach(f -> fields.add(f.asString()));
        assertEquals(List.of("zeta", "alpha", "mid"), fields, error.toString());
        assertTrue(error.get("message").asString().startsWith("zeta, alpha, mid: "), error.toString());
    }

    @Test
    void theSameCardWithoutTheExtraKeyIs201() throws Exception {
        String body = json.writeValueAsString(card());
        assertTrue(NEW_ITEM.validate(body, InputFormat.JSON).isEmpty(), "a valid NewItem");
        int before = itemIds().size();

        HttpResponse<String> res = post(body);

        assertEquals(201, res.statusCode(), res.body());
        valid(ITEM, res.body());
        assertEquals(before + 1, itemIds().size());
    }

    void refused(String key, Object value) throws Exception {
        Map<String, Object> card = card();
        card.put(key, value);

        JsonNode error = refusedBody(json.writeValueAsString(card));

        List<String> fields = new ArrayList<>();
        error.get("fields").forEach(f -> fields.add(f.asString()));
        assertEquals(List.of(key), fields, error.toString());
        assertTrue(error.get("message").asString().startsWith(key + ": "), error.toString());
    }

    /** Posts a body the contract refuses; asserts a 400 {@code BAD_REQUEST} and that nothing was added. */
    JsonNode refusedBody(String body) throws Exception {
        assertFalse(NEW_ITEM.validate(body, InputFormat.JSON).isEmpty(), "against the contract too");
        List<String> before = itemIds();

        HttpResponse<String> res = post(body);

        assertEquals(400, res.statusCode(), res.body());
        JsonNode error = valid(ERROR, res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), res.body());
        assertEquals(before, itemIds(), "nothing added");
        return error;
    }

    JsonNode valid(Schema schema, String body) throws Exception {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
        return json.readTree(body);
    }

    List<String> itemIds() throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        List<String> ids = new ArrayList<>();
        for (JsonNode item : json.readTree(res.body())) {
            ids.add(item.get("id").asString());
        }
        return ids;
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
