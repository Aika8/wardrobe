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
import java.util.List;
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
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.buy.Gap;
import wardrobe.domain.buy.Gaps;

/**
 * {@code GET /wardrobe/gaps} over real HTTP on the seed catalogue ({@link InMemoryItemCatalog}), its own instance so
 * no other test's status changes leak in. The body is checked against the contract ({@code api/openapi.yaml}, schema
 * {@code Gaps}); the answer is the domain's own ({@link Gaps#find}), in its order. Read-only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GapsApiTest {

    static final Schema GAPS = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Gaps"));

    @TestConfiguration
    static class SeedItems {
        @Bean
        @Primary
        ItemCatalog seedCatalog() {
            return new InMemoryItemCatalog();
        }
    }

    @Autowired
    ItemCatalog catalog;

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void theSeedLacksShoesForSmartCasualAndForBusiness() throws Exception {
        JsonNode gaps = gaps().get("gaps");

        // The green dress (SMART_CASUAL) and the business shirt and trousers have no shoes that go with them: the
        // only shoes are SPORT sneakers. The casual tee and jeans go with each other and with the sneakers.
        assertEquals(2, gaps.size(), gaps.toString());
        JsonNode smart = gaps.get(0);
        assertEquals("SHOES", smart.get("slot").asString());
        assertEquals("SMART_CASUAL", smart.get("formality").asString());
        assertEquals("green-dress", smart.get("example").get("id").asString());
        assertEquals("ON_TRIP", smart.get("example").get("status").asString());

        JsonNode business = gaps.get(1);
        assertEquals("SHOES", business.get("slot").asString());
        assertEquals("BUSINESS", business.get("formality").asString());
        assertEquals("white-shirt", business.get("example").get("id").asString());
        assertEquals("no SHOES that go with BUSINESS (e.g. White shirt)", business.get("message").asString());
    }

    @Test
    void theAnswerIsTheDomainsOwnInItsOrder() throws Exception {
        JsonNode gaps = gaps().get("gaps");
        List<Gap> expected = Gaps.find(catalog.all());

        assertEquals(expected.size(), gaps.size(), gaps.toString());
        for (int i = 0; i < expected.size(); i++) {
            Gap gap = expected.get(i);
            JsonNode listed = gaps.get(i);
            assertEquals(gap.slot().name(), listed.get("slot").asString());
            assertEquals(gap.formality().name(), listed.get("formality").asString());
            assertEquals(gap.example().id().value(), listed.get("example").get("id").asString());
            assertEquals(gap.message(), listed.get("message").asString());
        }
    }

    JsonNode gaps() throws Exception {
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/wardrobe/gaps")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        List<Error> errors = GAPS.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "Gaps violated: " + errors + " in " + res.body());
        return json.readTree(res.body());
    }
}
