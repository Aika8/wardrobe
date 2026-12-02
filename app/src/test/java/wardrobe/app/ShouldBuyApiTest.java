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
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;

/**
 * {@code POST /buy/check} over real HTTP on the seed catalogue ({@link InMemoryItemCatalog}), its own instance so no
 * other test's status changes leak in. Every request and answer is checked against the contract
 * ({@code api/openapi.yaml}); nothing is stored.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShouldBuyApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema REQUEST =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/BuyCandidate"));
    static final Schema CHECK =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/BuyCheck"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final String BLACK_SHOES = """
            {"name": "Black shoes", "type": "SHOES", "colour": "BLACK", "pattern": "PLAIN", "fabric": "LEATHER",
             "seasons": ["AUTUMN", "WINTER", "SPRING"], "formality": "BUSINESS"}""";

    static final String WHITE_SHIRT = """
            {"type": "TOP", "colour": "WHITE", "pattern": "PLAIN", "fabric": "COTTON",
             "seasons": ["SPRING", "SUMMER"], "formality": "BUSINESS"}""";

    @TestConfiguration
    static class SeedItems {
        @Bean
        @Primary
        ItemCatalog seedCatalog() {
            return new InMemoryItemCatalog();
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    ItemCatalog catalog;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void blackBusinessShoesFillTheShoesGapsAndAreWorthBuying() throws Exception {
        // Worked out from the seed and the rules:
        // - similar: same type, formality and colour family; the only owned shoes are SPORT sneakers → none.
        // - pairs (clean items, standard rule): White shirt (BUSINESS, WHITE neutral, plain, shares spring/autumn) and
        //   Navy trousers (BUSINESS, NAVY, plain, shares all three) go. Striped T-shirt is CASUAL, 2 steps from
        //   BUSINESS; White sneakers are SPORT, 3 steps; Blue jeans are in the wash → 2 pairs.
        // - outfits {TOP, BOTTOM, SHOES}: tops White shirt, Striped T-shirt; the only clean bottom is Navy trousers;
        //   the tee and the trousers are 2 steps apart → 1 outfit (White shirt, Navy trousers, candidate). The dress
        //   is on a trip, so {DRESS, SHOES} adds none.
        // - gaps (Gaps.find on the seed): SHOES for SMART_CASUAL (e.g. Green dress) and SHOES for BUSINESS (e.g. White
        //   shirt). The candidate is SHOES, and BUSINESS is within one step of both → fills both.
        // - ShouldBuy: pairs ≥ 1 and fills a gap → BUY.
        JsonNode body = check(BLACK_SHOES);

        assertEquals("BUY", body.get("answer").asString(), body.toString());
        assertEquals(0, body.get("similar").size(), body.toString());
        assertEquals(List.of("white-shirt", "navy-trousers"), ids(body.get("pairs"), true));
        assertEquals(1, body.get("outfits").asInt());
        assertEquals("[[\"white-shirt\",\"navy-trousers\",\"candidate:new\"]]", body.get("outfitExamples").toString());

        JsonNode fills = body.get("fills");
        assertEquals(2, fills.size(), fills.toString());
        assertEquals("SMART_CASUAL", fills.get(0).get("formality").asString());
        assertEquals("green-dress", fills.get(0).get("example").get("id").asString());
        assertEquals("BUSINESS", fills.get(1).get("formality").asString());
        assertEquals("white-shirt", fills.get(1).get("example").get("id").asString());

        assertEquals(List.of("NO_SIMILAR", "OPENS_PAIRS", "FILLS_GAP", "FILLS_GAP"), codes(body));
        assertEquals("opens 2 pair(s) with clean items", body.get("reasons").get(1).get("text").asString());
    }

    @Test
    void aSecondWhiteBusinessShirtHasTheWhiteShirtAsSimilar() throws Exception {
        JsonNode body = check(WHITE_SHIRT);

        assertEquals(List.of("white-shirt"), ids(body.get("similar"), false));
        assertEquals("ALREADY_HAVE_SIMILAR", codes(body).get(0));
        assertEquals("already have 1 similar: White shirt", body.get("reasons").get(0).get("text").asString());
        // Pairs with the Navy trousers only (the sneakers are SPORT, the tee CASUAL: too far); fills no gap (a top is
        // not missing anywhere); one similar is below the SKIP threshold → THINK.
        assertEquals(List.of("navy-trousers"), ids(body.get("pairs"), true));
        assertEquals(0, body.get("fills").size());
        assertEquals("THINK", body.get("answer").asString());
    }

    @Test
    void outerwearTakesPartInNoBasicOutfit() throws Exception {
        JsonNode body = check("""
                {"type": "OUTERWEAR", "colour": "GREY", "pattern": "PLAIN", "fabric": "WOOL",
                 "seasons": ["WINTER"], "formality": "CASUAL"}""");

        assertTrue(body.get("outfits").isNull(), body.toString());
        assertEquals(0, body.get("outfitExamples").size());
    }

    @Test
    void nothingIsStored() throws Exception {
        List<Item> before = catalog.all();

        check(BLACK_SHOES);
        check(WHITE_SHIRT);

        assertEquals(before, catalog.all());
    }

    @ParameterizedTest
    @ValueSource(strings = {"colour", "pattern", "fabric"})
    void anUnknownColourPatternOrFabricIsRefused(String field) throws Exception {
        String body = BLACK_SHOES.replaceFirst("\"" + field + "\": \"[A-Z]+\"", "\"" + field + "\": \"UNKNOWN\"");
        assertTrue(body.contains("\"" + field + "\": \"UNKNOWN\""), body);

        HttpResponse<String> res = post(body);

        assertEquals(400, res.statusCode(), res.body());
        assertValid(ERROR, res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString());
        assertTrue(error.get("message").asString().contains(field), res.body());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "not json",
        "{\"type\": \"SHOES\", \"colour\": \"BLACK\", \"pattern\": \"PLAIN\", \"fabric\": \"LEATHER\", \"formality\": \"BUSINESS\"}",
        "{\"type\": \"SHOES\", \"colour\": \"BLACK\", \"pattern\": \"PLAIN\", \"fabric\": \"LEATHER\", \"seasons\": [], \"formality\": \"BUSINESS\"}",
        "{\"type\": \"SHOES\", \"colour\": \"BLACK\", \"pattern\": \"PLAIN\", \"fabric\": \"LEATHER\", \"seasons\": [\"WINTER\", \"WINTER\"], \"formality\": \"BUSINESS\"}",
        "{\"type\": \"HAT\", \"colour\": \"BLACK\", \"pattern\": \"PLAIN\", \"fabric\": \"LEATHER\", \"seasons\": [\"WINTER\"], \"formality\": \"BUSINESS\"}",
        "{\"name\": \" \", \"type\": \"SHOES\", \"colour\": \"BLACK\", \"pattern\": \"PLAIN\", \"fabric\": \"LEATHER\", \"seasons\": [\"WINTER\"], \"formality\": \"BUSINESS\"}"
    })
    void aBadBodyIsA400(String body) throws Exception {
        HttpResponse<String> res = post(body);

        assertEquals(400, res.statusCode(), res.body());
        assertValid(ERROR, res.body());
    }

    JsonNode check(String request) throws Exception {
        assertValid(REQUEST, request);
        HttpResponse<String> res = post(request);
        assertEquals(200, res.statusCode(), res.body());
        assertValid(CHECK, res.body());
        return json.readTree(res.body());
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/buy/check"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    static void assertValid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
    }

    static List<String> ids(JsonNode list, boolean pairs) {
        List<String> ids = new ArrayList<>();
        list.forEach(entry -> ids.add((pairs ? entry.get("item") : entry).get("id").asString()));
        return ids;
    }

    static List<String> codes(JsonNode body) {
        List<String> codes = new ArrayList<>();
        body.get("reasons").forEach(reason -> codes.add(reason.get("code").asString()));
        return codes;
    }
}
