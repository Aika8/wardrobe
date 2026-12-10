package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
 * {@code POST /items} over real HTTP, every request and answer checked against the contract
 * ({@code api/openapi.yaml}): a complete card is a 201 with {@code Location} and a CLEAN {@code Item} that comes last
 * in {@code GET /items}; the same name twice gives two ids; an incomplete card is a 400 {@code INCOMPLETE_CARD} naming
 * the unknown keys (decided by the domain's {@code ConfirmCard}); a word that is not an enum name is a 400
 * {@code BAD_REQUEST}. Adding changes the shared catalogue, so the context is thrown away after each test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AddItemApiTest {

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
    void aCompleteCardIs201AndTheItemIsLastInTheList() throws Exception {
        HttpResponse<String> res = post(validRequest(card()));

        assertEquals(201, res.statusCode(), res.body());
        JsonNode item = valid(ITEM, res.body());
        String id = item.get("id").asString();
        assertEquals("/items/" + id, URI.create(res.headers().firstValue("Location").orElseThrow()).getPath());
        assertEquals("Green linen shirt", item.get("name").asString());
        assertEquals("TOP", item.get("type").asString());
        assertEquals("GREEN", item.get("colour").asString());
        assertEquals("PLAIN", item.get("pattern").asString());
        assertEquals("LINEN", item.get("fabric").asString());
        assertEquals(List.of("SPRING", "SUMMER"), strings(item.get("seasons")));
        assertEquals("CASUAL", item.get("formality").asString());
        assertEquals("CLEAN", item.get("status").asString());

        List<String> ids = itemIds();
        assertEquals(id, ids.getLast(), ids.toString());
        HttpResponse<String> one = get("/items/" + id);
        assertEquals(200, one.statusCode(), one.body());
        assertEquals(item, valid(ITEM, one.body()));
    }

    @Test
    void theSameNameTwiceGivesTwoIds() throws Exception {
        HttpResponse<String> first = post(validRequest(card()));
        HttpResponse<String> second = post(validRequest(card()));

        assertEquals(201, first.statusCode(), first.body());
        assertEquals(201, second.statusCode(), second.body());
        String a = valid(ITEM, first.body()).get("id").asString();
        String b = valid(ITEM, second.body()).get("id").asString();
        assertNotEquals(a, b);
        List<String> ids = itemIds();
        assertEquals(List.of(a, b), ids.subList(ids.size() - 2, ids.size()));
    }

    @Test
    void missingFabricAndUnknownColourAre400IncompleteCardNamingBoth() throws Exception {
        Map<String, Object> card = card();
        card.remove("fabric");
        card.put("colour", "UNKNOWN");
        int before = itemIds().size();

        HttpResponse<String> res = post(validRequest(card));

        JsonNode error = error(res, "INCOMPLETE_CARD");
        assertEquals(List.of("colour", "fabric"), strings(error.get("fields")), error.toString());
        assertEquals(before, itemIds().size(), "nothing added");
    }

    @Test
    void anEmptyCardNamesEveryKey() throws Exception {
        JsonNode error = error(post(validRequest(Map.of())), "INCOMPLETE_CARD");

        assertEquals(List.of("type", "colour", "pattern", "fabric", "seasons", "formality", "name"),
                strings(error.get("fields")), error.toString());
    }

    @Test
    void anUnknownEnumWordIs400BadRequestNamingTheKey() throws Exception {
        Map<String, Object> card = card();
        card.put("type", "SHIRT");
        card.put("seasons", List.of("SUMMER", "summer"));
        String body = json.writeValueAsString(card);
        assertFalse(NEW_ITEM.validate(body, InputFormat.JSON).isEmpty(), "against the contract too");
        int before = itemIds().size();

        JsonNode error = error(post(body), "BAD_REQUEST");

        assertEquals(List.of("type", "seasons"), strings(error.get("fields")), error.toString());
        assertEquals(before, itemIds().size(), "nothing added");
    }

    @Test
    void anUnreadableBodyIs400BadRequest() throws Exception {
        for (String body : List.of("not json", "", "{\"seasons\": \"SUMMER\"}", "{\"type\": {\"x\": 1}}")) {
            error(post(body), "BAD_REQUEST");
        }
    }

    String validRequest(Map<String, Object> card) throws Exception {
        String body = json.writeValueAsString(card);
        List<Error> errors = NEW_ITEM.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "NewItem violated: " + errors + " in " + body);
        return body;
    }

    JsonNode error(HttpResponse<String> res, String code) throws Exception {
        assertEquals(400, res.statusCode(), res.body());
        JsonNode error = valid(ERROR, res.body());
        assertEquals(code, error.get("code").asString(), res.body());
        return error;
    }

    JsonNode valid(Schema schema, String body) throws Exception {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
        return json.readTree(body);
    }

    List<String> itemIds() throws Exception {
        HttpResponse<String> res = get("/items");
        assertEquals(200, res.statusCode(), res.body());
        List<String> ids = new ArrayList<>();
        for (JsonNode item : json.readTree(res.body())) {
            valid(ITEM, item.toString());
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
