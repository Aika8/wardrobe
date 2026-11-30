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
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.occasion.Occasion;

/**
 * {@code GET /occasions} over real HTTP: every entry matches the contract ({@code api/openapi.yaml}, schema
 * {@code OccasionRange}), and the answer is the domain table {@link Occasion}, entry by entry, in enum order.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OccasionsApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void occasionsAnswerAsTheContractSays() throws Exception {
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/occasions")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        assertTrue(res.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                res.headers().toString());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray(), res.body());

        Schema schema = SCHEMAS.getSchema(
                SchemaLocation.of("classpath:openapi.yaml#/components/schemas/OccasionRange"));
        for (JsonNode entry : array) {
            List<Error> errors = schema.validate(json.writeValueAsString(entry), InputFormat.JSON);
            assertTrue(errors.isEmpty(), "OccasionRange violated: " + errors + " in " + entry);
        }
    }

    @Test
    void oneEntryPerOccasionInEnumOrderFromTheDomainTable() throws Exception {
        HttpResponse<String> res = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/occasions")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        JsonNode array = json.readTree(res.body());

        Occasion[] all = Occasion.values();
        assertEquals(all.length, array.size(), res.body());
        for (int i = 0; i < all.length; i++) {
            JsonNode entry = array.get(i);
            assertEquals(all[i].name(), entry.get("occasion").asString(), "entry " + i + ": " + entry);
            assertEquals(all[i].min().name(), entry.get("min").asString(), "min of " + all[i]);
            assertEquals(all[i].max().name(), entry.get("max").asString(), "max of " + all[i]);
        }
    }
}
