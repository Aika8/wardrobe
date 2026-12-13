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
 * {@code GET /items/{id}/similar} over real HTTP (WR-157), every body checked against the contract.
 *
 * <p>The seed catalogue, by the rule of WR-068 (same type, same colour family, same formality): the only two items of
 * one type are the two TOPs, white-shirt (WHITE → LIGHT_NEUTRAL, BUSINESS) and striped-tee (WHITE → LIGHT_NEUTRAL,
 * CASUAL); their formality differs, so no seed item is like another and every seed item answers count 0. Adding a
 * BEIGE BUSINESS TOP (BEIGE → LIGHT_NEUTRAL, like white-shirt) makes white-shirt and the new top each other's one
 * similar item; striped-tee stays at 0. Adds items, so the context is not shared.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class SimilarApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema OWNED_LIKE =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/OwnedLike"));
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final List<String> SEED = List.of("white-shirt", "navy-trousers", "blue-jeans", "striped-tee",
            "beige-coat", "green-dress", "white-sneakers");

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void theSeedHasNoTwoSimilarItemsAndAnAddedTwinIsCountedBothWays() throws Exception {
        for (String id : SEED) {
            JsonNode body = similar(id);
            assertTrue(body.get("known").asBoolean(), body.toString());
            assertEquals(0, body.get("count").asInt(), id + ": " + body);
            assertEquals(0, body.get("items").size(), body.toString());
        }

        String added = add();

        JsonNode ofAdded = similar(added);
        assertTrue(ofAdded.get("known").asBoolean(), ofAdded.toString());
        assertEquals(1, ofAdded.get("count").asInt(), ofAdded.toString());
        assertEquals(List.of("white-shirt"), ids(ofAdded), "the item itself is never counted");

        JsonNode ofShirt = similar("white-shirt");
        assertEquals(1, ofShirt.get("count").asInt(), ofShirt.toString());
        assertEquals(List.of(added), ids(ofShirt));

        assertEquals(0, similar("striped-tee").get("count").asInt(), "another formality is not similar");
    }

    @Test
    void anUnknownIdIs404UnknownItem() throws Exception {
        HttpResponse<String> res = get("/items/nobody/similar");

        assertEquals(404, res.statusCode(), res.body());
        JsonNode error = valid(ERROR, res.body());
        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
    }

    private String add() throws Exception {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("name", "Beige office blouse");
        card.put("type", "TOP");
        card.put("colour", "BEIGE");
        card.put("pattern", "PLAIN");
        card.put("fabric", "SILK");
        card.put("seasons", List.of("SPRING"));
        card.put("formality", "BUSINESS");
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(card))).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, res.statusCode(), res.body());
        return valid(ITEM, res.body()).get("id").asString();
    }

    private JsonNode similar(String id) throws Exception {
        HttpResponse<String> res = get("/items/" + id + "/similar");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode body = valid(OWNED_LIKE, res.body());
        assertEquals(body.get("items").size(), body.get("count").asInt(), body.toString());
        return body;
    }

    private static List<String> ids(JsonNode body) {
        List<String> ids = new ArrayList<>();
        body.get("items").forEach(item -> ids.add(item.get("id").asString()));
        return ids;
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), () -> errors + " in " + body);
        return json.readTree(body);
    }
}
