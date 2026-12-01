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
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.match.Combination;
import wardrobe.domain.suggest.Orphan;
import wardrobe.domain.suggest.Orphans;

/**
 * {@code GET /items/orphans} over real HTTP against a catalogue of invented items (no photos, no brands): a casual
 * outfit that holds together, one lonely FORMAL top, and a winter top whose only winter bottom is in the wash. The
 * body is checked against the contract ({@code api/openapi.yaml}, schema {@code Orphan}); the answer is the domain's
 * own; {@code orphans} is a fixed path, never read as an item id. Read-only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrphansApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ORPHAN = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Orphan"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final Set<Season> SUMMER = Set.of(Season.SUMMER);
    static final Set<Season> WINTER = Set.of(Season.WINTER);
    static final Set<Season> ALL_YEAR = Set.of(Season.WINTER, Season.SPRING, Season.SUMMER, Season.AUTUMN);

    static Item item(String id, ItemType type, Colour colour, Set<Season> seasons, Formality formality,
                     ItemStatus status) {
        return new Item(new ItemId(id), "Invented " + id, type, colour, Pattern.PLAIN, Fabric.COTTON, seasons,
                formality, status);
    }

    static final List<Item> ITEMS = List.of(
            item("casual-top", ItemType.TOP, Colour.WHITE, SUMMER, Formality.CASUAL, ItemStatus.CLEAN),
            item("lonely-formal-top", ItemType.TOP, Colour.BLACK, SUMMER, Formality.FORMAL, ItemStatus.CLEAN),
            item("winter-top", ItemType.TOP, Colour.GREY, WINTER, Formality.CASUAL, ItemStatus.CLEAN),
            item("casual-bottom", ItemType.BOTTOM, Colour.BLACK, SUMMER, Formality.CASUAL, ItemStatus.CLEAN),
            item("winter-bottom", ItemType.BOTTOM, Colour.BLACK, WINTER, Formality.CASUAL, ItemStatus.IN_WASH),
            item("casual-shoes", ItemType.SHOES, Colour.WHITE, ALL_YEAR, Formality.CASUAL, ItemStatus.CLEAN));

    @TestConfiguration
    static class KnownItems {
        @Bean
        @Primary
        ItemCatalog knownItemsCatalog() {
            return new InMemoryItemCatalog(ITEMS);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void theLonelyFormalTopAndTheTopWhoseBottomIsInTheWashAreListed() throws Exception {
        JsonNode body = orphans();

        assertEquals(2, body.size(), body.toString());
        JsonNode formal = body.get(0);
        assertEquals("lonely-formal-top", formal.get("item").get("id").asString());
        assertEquals(List.of("BOTTOM", "SHOES"), strings(formal.get("missing")));
        assertEquals("no clean bottom or shoes go with it", formal.get("reason").asString());

        JsonNode winter = body.get(1);
        assertEquals("winter-top", winter.get("item").get("id").asString());
        assertEquals("CLEAN", winter.get("item").get("status").asString());
        assertEquals(List.of("BOTTOM"), strings(winter.get("missing")));
        assertEquals("no clean bottom goes with it", winter.get("reason").asString());
    }

    @Test
    void theAnswerIsTheDomainsOwnInCatalogueOrder() throws Exception {
        JsonNode body = orphans();
        List<Orphan> expected = new Orphans(Combination.standard()).find(ITEMS);

        assertEquals(expected.size(), body.size(), body.toString());
        for (int i = 0; i < expected.size(); i++) {
            Orphan orphan = expected.get(i);
            JsonNode listed = body.get(i);
            assertEquals(orphan.item().id().value(), listed.get("item").get("id").asString());
            assertEquals(orphan.missing().stream().map(ItemType::name).toList(), strings(listed.get("missing")));
            assertEquals(orphan.reason(), listed.get("reason").asString());
        }
    }

    @Test
    void orphansIsAFixedPathNotAnItemId() throws Exception {
        HttpResponse<String> list = get("/items/orphans");
        assertEquals(200, list.statusCode(), list.body());
        assertTrue(json.readTree(list.body()).isArray(), list.body());

        // Under /items/{id}/… the word is an id like any other, and no item has it.
        HttpResponse<String> matches = get("/items/orphans/matches");
        assertEquals(404, matches.statusCode(), matches.body());
        List<Error> errors = ERROR.validate(matches.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + matches.body());
        assertEquals("UNKNOWN_ITEM", json.readTree(matches.body()).get("code").asString());
    }

    JsonNode orphans() throws Exception {
        HttpResponse<String> res = get("/items/orphans");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode body = json.readTree(res.body());
        assertTrue(body.isArray(), res.body());
        for (JsonNode orphan : body) {
            List<Error> errors = ORPHAN.validate(orphan.toString(), InputFormat.JSON);
            assertTrue(errors.isEmpty(), "Orphan violated: " + errors + " in " + orphan);
        }
        return body;
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(value -> values.add(value.asString()));
        return values;
    }
}
