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
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code GET /items?type=…&colour=…&season=…&q=…} over real HTTP: each filter alone and together, repeatable values
 * as alternatives, words in the name (Cyrillic too, URL-encoded), and an unknown value or a too-long {@code q} as a
 * 400 {@code Error} naming the parameter. Every body is checked against the contract. Read-only; it asserts on
 * type, colour, season and name, which no other test changes.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SearchApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void typeAloneGivesOnlyThatType() throws Exception {
        List<JsonNode> bottoms = items("?type=BOTTOM");

        assertFalse(bottoms.isEmpty());
        for (JsonNode item : bottoms) {
            assertEquals("BOTTOM", item.get("type").asString(), item.toString());
        }
        assertTrue(ids(bottoms).contains("navy-trousers"), ids(bottoms).toString());
        assertEquals(ids(all().stream().filter(i -> "BOTTOM".equals(i.get("type").asString())).toList()), ids(bottoms),
                "every bottom, in the catalogue's order");
    }

    @Test
    void repeatedTypeIsAnAlternative() throws Exception {
        List<JsonNode> some = items("?type=TOP&type=DRESS");

        assertFalse(some.isEmpty());
        for (JsonNode item : some) {
            String type = item.get("type").asString();
            assertTrue(type.equals("TOP") || type.equals("DRESS"), item.toString());
        }
        assertEquals(ids(all().stream().filter(i -> List.of("TOP", "DRESS").contains(i.get("type").asString()))
                .toList()), ids(some));
    }

    @Test
    void colourAlone() throws Exception {
        List<JsonNode> navy = items("?colour=NAVY");

        assertFalse(navy.isEmpty());
        for (JsonNode item : navy) {
            assertEquals("NAVY", item.get("colour").asString(), item.toString());
        }
    }

    @Test
    void seasonAndTypeTogether() throws Exception {
        List<JsonNode> warm = items("?season=WINTER&type=OUTERWEAR");

        assertFalse(warm.isEmpty());
        for (JsonNode item : warm) {
            assertEquals("OUTERWEAR", item.get("type").asString(), item.toString());
            assertTrue(seasons(item).contains("WINTER"), item.toString());
        }
        assertTrue(ids(warm).contains("beige-coat"), ids(warm).toString());
        assertTrue(items("?season=SUMMER&type=OUTERWEAR").stream().noneMatch(i -> i.get("id").asString()
                .equals("beige-coat")), "the coat is worn in autumn and winter only");
    }

    @Test
    void wordsFindTheNameIgnoringCase() throws Exception {
        List<String> found = ids(items("?q=navy"));
        assertTrue(found.contains("navy-trousers"), found.toString());
        for (JsonNode item : items("?q=navy")) {
            assertTrue(item.get("name").asString().toLowerCase().contains("navy"), item.toString());
        }
        assertEquals(found, ids(items("?q=" + encode("  NAVY  "))));
        assertTrue(ids(items("?q=" + encode("trousers navy"))).contains("navy-trousers"), "every word, any order");
        assertTrue(ids(items("?q=" + encode("navy jeans"))).isEmpty(), "every word must occur");
    }

    @Test
    void allFiltersTogether() throws Exception {
        List<String> found = ids(items("?type=BOTTOM&colour=NAVY&season=WINTER&status=CLEAN&q=trousers"));
        assertTrue(found.contains("navy-trousers"), found.toString());
        assertTrue(ids(items("?type=BOTTOM&colour=BLUE&q=trousers")).isEmpty());
    }

    @Test
    void emptyValuesDoNotFilter() throws Exception {
        List<String> all = ids(all());
        assertEquals(all, ids(items("?type=&colour=&season=&q=")));
        assertEquals(all, ids(items("?q=" + encode("   "))));
    }

    @Test
    void cyrillicWordsAreDecodedAndCountedAsCharacters() throws Exception {
        assertTrue(items("?q=" + encode("пальто")).isEmpty(), "no Cyrillic names in the seed: nothing, not an error");

        String hundred = "ё".repeat(100);
        assertTrue(items("?q=" + encode(hundred)).isEmpty(), "100 Cyrillic characters (200 bytes) are allowed");
        badRequest("?q=" + encode(hundred + "ё"), "q");
    }

    @Test
    void textOver100CharactersIs400() throws Exception {
        items("?q=" + "a".repeat(100));
        badRequest("?q=" + "a".repeat(101), "q");
    }

    @Test
    void unknownValuesAre400NamingTheParameter() throws Exception {
        badRequest("?colour=TEAL", "colour");
        badRequest("?type=SKIRT", "type");
        badRequest("?type=top", "type");
        badRequest("?type=TOP,DRESS", "type");
        badRequest("?season=MONSOON", "season");
        badRequest("?type=TOP&colour=TEAL", "colour");
        badRequest("?status=LOST&type=TOP", "status");
    }

    void badRequest(String query, String parameter) throws Exception {
        HttpResponse<String> res = get(query);

        assertEquals(400, res.statusCode(), query + " → " + res.body());
        List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), query);
        assertTrue(error.get("message").asString().contains(parameter), res.body());
        assertEquals(List.of(parameter), strings(error.get("fields")), res.body());
    }

    List<JsonNode> all() throws Exception {
        return items("");
    }

    List<JsonNode> items(String query) throws Exception {
        HttpResponse<String> res = get(query);
        assertEquals(200, res.statusCode(), query + " → " + res.body());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray(), res.body());
        List<JsonNode> list = new ArrayList<>();
        for (JsonNode item : array) {
            List<Error> errors = ITEM.validate(json.writeValueAsString(item), InputFormat.JSON);
            assertTrue(errors.isEmpty(), "Item violated: " + errors + " in " + item);
            list.add(item);
        }
        return list;
    }

    HttpResponse<String> get(String query) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items" + query)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static List<String> ids(List<JsonNode> items) {
        return items.stream().map(item -> item.get("id").asString()).toList();
    }

    static List<String> seasons(JsonNode item) {
        return strings(item.get("seasons"));
    }

    static List<String> strings(JsonNode array) {
        List<String> list = new ArrayList<>();
        if (array != null) {
            array.forEach(node -> list.add(node.asString()));
        }
        return list;
    }
}
