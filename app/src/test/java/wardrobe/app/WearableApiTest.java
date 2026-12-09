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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;

/**
 * {@code GET /items} carries {@code wearable}, and it is the server's rule ({@link Item#availableForOutfit()},
 * invariant 1) for the catalogue's item — never derived from a status string here or in the client.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WearableApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    ItemCatalog catalog;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void everyItemSaysWhetherItCanBeWornAsTheDomainDecides() throws Exception {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray() && !array.isEmpty(), res.body());
        assertEquals(catalog.all().size(), array.size(), res.body());

        Schema schema = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
        Set<Boolean> seen = new HashSet<>();
        for (JsonNode node : array) {
            List<Error> errors = schema.validate(json.writeValueAsString(node), InputFormat.JSON);
            assertTrue(errors.isEmpty(), "Item violated: " + errors + " in " + node);
            assertTrue(node.has("wearable") && node.get("wearable").isBoolean(), "no boolean wearable in " + node);

            Item item = catalog.find(new ItemId(node.get("id").asString()))
                    .orElseThrow(() -> new AssertionError("not in the catalogue: " + node));
            assertEquals(item.availableForOutfit(), node.get("wearable").asBoolean(), node.toString());
            seen.add(node.get("wearable").asBoolean());
        }
        assertEquals(Set.of(true, false), seen, "the sample has both wearable and unwearable items: " + res.body());
    }
}
