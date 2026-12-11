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
import java.util.Arrays;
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
 * {@code POST /items} refuses a {@code null} inside {@code seasons} (the contract's items are season names, never null):
 * a complete card with {@code [null, "SUMMER"]} or {@code [null]} is a 400 {@code BAD_REQUEST} with {@code fields}
 * {@code ["seasons"]}, and nothing is added — the null is not silently dropped (intent 01, invariant 5). The same card
 * with {@code ["SUMMER"]} is a 201.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AddItemNullSeasonTest {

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

    static Map<String, Object> card(List<String> seasons) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("name", "Green linen shirt");
        card.put("type", "TOP");
        card.put("colour", "GREEN");
        card.put("pattern", "PLAIN");
        card.put("fabric", "LINEN");
        card.put("seasons", seasons);
        card.put("formality", "CASUAL");
        return card;
    }

    @Test
    void aNullBesideASeasonIs400NamingSeasonsAndAddsNothing() throws Exception {
        refused(Arrays.asList(null, "SUMMER"));
    }

    @Test
    void onlyANullIs400NamingSeasonsNotAnIncompleteCard() throws Exception {
        refused(Arrays.asList((String) null));
    }

    @Test
    void severalNullsNameSeasonsOnce() throws Exception {
        refused(Arrays.asList(null, "SUMMER", null));
    }

    @Test
    void theSameCardWithOnlySummerIs201() throws Exception {
        String body = json.writeValueAsString(card(List.of("SUMMER")));
        assertTrue(NEW_ITEM.validate(body, InputFormat.JSON).isEmpty(), "a valid NewItem");
        int before = itemIds().size();

        HttpResponse<String> res = post(body);

        assertEquals(201, res.statusCode(), res.body());
        JsonNode item = valid(ITEM, res.body());
        List<String> seasons = new ArrayList<>();
        item.get("seasons").forEach(s -> seasons.add(s.asString()));
        assertEquals(List.of("SUMMER"), seasons, res.body());
        assertEquals(before + 1, itemIds().size());
    }

    /** Posts the card with these seasons; asserts a 400 {@code BAD_REQUEST} naming only seasons, nothing added. */
    void refused(List<String> seasons) throws Exception {
        String body = json.writeValueAsString(card(seasons));
        assertFalse(NEW_ITEM.validate(body, InputFormat.JSON).isEmpty(), "against the contract too");
        List<String> before = itemIds();

        HttpResponse<String> res = post(body);

        assertEquals(400, res.statusCode(), res.body());
        JsonNode error = valid(ERROR, res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), res.body());
        List<String> fields = new ArrayList<>();
        error.get("fields").forEach(f -> fields.add(f.asString()));
        assertEquals(List.of("seasons"), fields, res.body());
        assertEquals(before, itemIds(), "nothing added");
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
