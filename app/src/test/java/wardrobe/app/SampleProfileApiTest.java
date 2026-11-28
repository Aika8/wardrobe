package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.NestedTestConfiguration;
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

/**
 * With the Spring profile {@code sample}, {@code GET /items} over real HTTP serves the 60 items of
 * {@code SampleWardrobe}, each valid against the contract's {@code Item} schema, in the order of
 * {@code SampleWardrobe.items()}. Nested: a test's own small {@code @Primary} catalogue still wins next to
 * {@code CatalogConfig}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("sample")
class SampleProfileApiTest {

    final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    ItemCatalog catalog;

    @Test
    void sampleProfileServesTheSixtySampleItemsInOrder() throws Exception {
        JsonNode array = items(http, port, json);
        assertEquals(60, array.size(), "sample items");

        Schema schema = ItemsApiTest.SCHEMAS.getSchema(
                SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
        List<String> ids = new ArrayList<>();
        for (JsonNode item : array) {
            List<Error> errors = schema.validate(json.writeValueAsString(item), InputFormat.JSON);
            assertTrue(errors.isEmpty(), "Item violated: " + errors + " in " + item);
            ids.add(item.get("id").asString());
        }
        // SampleWardrobe is package-private (not this task's file): the order is checked against the catalogue the
        // profile built from SampleWardrobe.items(), pinned by its first and last id.
        List<String> expected = catalog.all().stream().map(item -> item.id().value()).toList();
        assertEquals(expected, ids);
        assertEquals("office-white-cotton-shirt", ids.get(0));
        assertEquals("evening-yellow-silk-scarf", ids.get(59));
    }

    static JsonNode items(HttpClient http, int port, JsonMapper json) throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray(), res.body());
        return array;
    }

    /** No profile, and a test's own catalogue as a {@code @Primary} bean: that catalogue is the one served. */
    @Nested
    @NestedTestConfiguration(NestedTestConfiguration.EnclosingConfiguration.OVERRIDE)
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
    @Import(OwnCatalogueNextToCatalogConfig.SmallCatalogue.class)
    class OwnCatalogueNextToCatalogConfig {

        static final Item ONLY = new Item(new ItemId("only-grey-scarf"), "Grey scarf", ItemType.ACCESSORY,
                Colour.GREY, Pattern.PLAIN, Fabric.WOOL, Set.of(Season.WINTER), Formality.CASUAL, ItemStatus.CLEAN);

        @TestConfiguration
        static class SmallCatalogue {
            @Bean
            @Primary
            ItemCatalog smallCatalogue() {
                return new InMemoryItemCatalog(List.of(ONLY));
            }
        }

        @LocalServerPort
        int nestedPort;

        @Autowired
        JsonMapper nestedJson;

        @Autowired
        ItemCatalog catalog;

        @Test
        void aPrimaryTestCatalogueWins() throws Exception {
            assertInstanceOf(InMemoryItemCatalog.class, catalog);
            JsonNode array = items(http, nestedPort, nestedJson);
            assertEquals(1, array.size(), array.toString());
            assertEquals("only-grey-scarf", array.get(0).get("id").asString());
        }
    }
}
