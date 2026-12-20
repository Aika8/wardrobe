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
 * {@code PUT /items/{id}/card} over real HTTP, every request and answer checked against the contract
 * ({@code api/openapi.yaml}, schema {@code CardFields}): a full card replaces the item's card and keeps its id and
 * status; an {@code UNKNOWN} value is a 400 {@code INCOMPLETE_CARD} (decided by the domain's {@code ConfirmCard}) and
 * leaves the item as it was; a missing or null field is a 400 {@code BAD_REQUEST} naming it; an unknown id is a 404
 * {@code UNKNOWN_ITEM}. Editing changes the shared catalogue, so the context is thrown away after each test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ItemCardApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema CARD_FIELDS =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/CardFields"));
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    /** The seed card of {@code beige-coat} (IN_REPAIR), with the colour changed to brown. */
    static Map<String, Object> brownCoat() {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("name", "Beige coat");
        card.put("type", "OUTERWEAR");
        card.put("colour", "BROWN");
        card.put("pattern", "PLAIN");
        card.put("fabric", "WOOL");
        card.put("seasons", List.of("AUTUMN", "WINTER"));
        card.put("formality", "SMART_CASUAL");
        return card;
    }

    @Test
    void aNewColourKeepsTheIdAndTheStatus() throws Exception {
        JsonNode before = item("beige-coat");
        assertEquals("IN_REPAIR", before.get("status").asString());
        assertEquals("BEIGE", before.get("colour").asString());

        HttpResponse<String> res = put("beige-coat", validRequest(brownCoat()));

        assertEquals(200, res.statusCode(), res.body());
        JsonNode edited = valid(ITEM, res.body());
        assertEquals("beige-coat", edited.get("id").asString());
        assertEquals("IN_REPAIR", edited.get("status").asString());
        assertEquals("BROWN", edited.get("colour").asString());
        assertEquals("Beige coat", edited.get("name").asString());
        assertEquals(before.get("seasons"), edited.get("seasons"));
        assertEquals(edited, item("beige-coat"), "GET /items/{id} shows the edit");
        assertEquals(edited, inList("beige-coat"), "GET /items shows the edit");
    }

    @Test
    void anUnknownColourIs400IncompleteCardAndTheItemIsUnchanged() throws Exception {
        JsonNode before = inList("beige-coat");
        Map<String, Object> card = brownCoat();
        card.put("colour", "UNKNOWN");

        HttpResponse<String> res = put("beige-coat", validRequest(card));

        JsonNode error = error(res, 400, "INCOMPLETE_CARD");
        assertEquals(List.of("colour"), strings(error.get("fields")), error.toString());
        assertEquals(before, inList("beige-coat"), "the item is unchanged in GET /items");
    }

    @Test
    void aMissingFieldIs400BadRequestNamingItAndTheItemIsUnchanged() throws Exception {
        JsonNode before = inList("beige-coat");
        Map<String, Object> card = brownCoat();
        card.remove("fabric");
        String body = json.writeValueAsString(card);
        assertFalse(CARD_FIELDS.validate(body, InputFormat.JSON).isEmpty(), "against the contract too");

        JsonNode error = error(put("beige-coat", body), 400, "BAD_REQUEST");

        assertEquals(List.of("fabric"), strings(error.get("fields")), error.toString());
        assertEquals(before, inList("beige-coat"), "the item is unchanged in GET /items");
    }

    @Test
    void nullFieldsAreRefusedAsMissing() throws Exception {
        Map<String, Object> card = brownCoat();
        card.put("name", null);
        card.put("seasons", null);

        JsonNode error = error(put("beige-coat", json.writeValueAsString(card)), 400, "BAD_REQUEST");

        assertEquals(List.of("name", "seasons"), strings(error.get("fields")), error.toString());
    }

    @Test
    void anUnknownIdIs404UnknownItem() throws Exception {
        error(put("no-such-item", validRequest(brownCoat())), 404, "UNKNOWN_ITEM");
    }

    @Test
    void anUnknownKeyOrWordIs400BadRequest() throws Exception {
        Map<String, Object> withStatus = brownCoat();
        withStatus.put("status", "CLEAN");
        Map<String, Object> badWord = brownCoat();
        badWord.put("type", "COAT");
        for (Map<String, Object> card : List.of(withStatus, badWord)) {
            String body = json.writeValueAsString(card);
            assertFalse(CARD_FIELDS.validate(body, InputFormat.JSON).isEmpty(), "against the contract too: " + body);
            error(put("beige-coat", body), 400, "BAD_REQUEST");
        }
        assertEquals("IN_REPAIR", inList("beige-coat").get("status").asString());
        assertEquals("BEIGE", inList("beige-coat").get("colour").asString());
    }

    String validRequest(Map<String, Object> card) throws Exception {
        String body = json.writeValueAsString(card);
        List<Error> errors = CARD_FIELDS.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "CardFields violated: " + errors + " in " + body);
        return body;
    }

    JsonNode error(HttpResponse<String> res, int status, String code) throws Exception {
        assertEquals(status, res.statusCode(), res.body());
        JsonNode error = valid(ERROR, res.body());
        assertEquals(code, error.get("code").asString(), res.body());
        return error;
    }

    JsonNode valid(Schema schema, String body) throws Exception {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
        return json.readTree(body);
    }

    JsonNode item(String id) throws Exception {
        HttpResponse<String> res = get("/items/" + id);
        assertEquals(200, res.statusCode(), res.body());
        return valid(ITEM, res.body());
    }

    JsonNode inList(String id) throws Exception {
        HttpResponse<String> res = get("/items");
        assertEquals(200, res.statusCode(), res.body());
        for (JsonNode item : json.readTree(res.body())) {
            if (item.get("id").asString().equals(id)) {
                return valid(ITEM, item.toString());
            }
        }
        throw new AssertionError(id + " is not in GET /items");
    }

    HttpResponse<String> put(String id, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items/" + id + "/card"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(v -> values.add(v.asString()));
        return values;
    }
}
