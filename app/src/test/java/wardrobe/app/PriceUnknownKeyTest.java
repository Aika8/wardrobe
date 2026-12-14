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
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code PUT /items/{id}/price} refuses a key the price body does not know ({@code PriceRequest} has
 * {@code additionalProperties: false}): {@code {"tenge": 12000, "currency": "USD"}} is a 400 naming {@code currency}
 * and saying the only field is {@code tenge}, and the price stays as it was (unknown, or the earlier one) — never
 * stored as 12 000 ₸. A body with only {@code tenge} is still accepted. A fresh context per test, so the price book
 * starts empty each time.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PriceUnknownKeyTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema PRICE = schema("ItemPrice");
    static final Schema ERROR = schema("Error");
    static final Schema REQUEST = schema("PriceRequest");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void anUnknownKeyIs400NamingItAndNoPriceIsStored() throws Exception {
        JsonNode error = error(put("white-shirt", "{\"tenge\":12000,\"currency\":\"USD\"}"), 400);

        assertEquals("BAD_REQUEST", error.get("code").asString(), error.toString());
        String message = error.get("message").asString();
        assertTrue(message.startsWith("currency:"), message);
        assertTrue(message.contains("the only field is tenge"), message);
        assertTrue(ok(get("white-shirt")).get("tenge").isNull());
    }

    @Test
    void anUnknownKeyLeavesAnEarlierPriceAsItWas() throws Exception {
        ok(put("white-shirt", "{\"tenge\": 9000}"));

        error(put("white-shirt", "{\"currency\":\"USD\",\"tenge\":12000}"), 400);

        assertEquals(9000L, ok(get("white-shirt")).get("tenge").asLong());
    }

    @Test
    void theFirstUnknownKeyInBodyOrderIsNamed() throws Exception {
        JsonNode error = error(put("white-shirt", "{\"amount\":1,\"tenge\":12000,\"currency\":\"USD\"}"), 400);

        assertTrue(error.get("message").asString().startsWith("amount:"), error.toString());
    }

    @Test
    void aBodyWithOnlyTengeIsStillAccepted() throws Exception {
        JsonNode set = ok(put("white-shirt", "{\"tenge\":12000}"));

        assertEquals(12000L, set.get("tenge").asLong(), set.toString());
    }

    @Test
    void theContractRefusesTheUnknownKeyToo() {
        valid(REQUEST, "{\"tenge\":12000}");
        assertTrue(!REQUEST.validate("{\"tenge\":12000,\"currency\":\"USD\"}", InputFormat.JSON).isEmpty());
    }

    // --- helpers (copied from PriceApiTest) --------------------------------------------------------------------

    static void valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "violated: " + errors + " in " + body);
    }

    URI uri(String id) {
        return URI.create("http://localhost:" + port + "/items/" + id + "/price");
    }

    HttpResponse<String> get(String id) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(id)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> put(String id, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode ok(HttpResponse<String> res) throws Exception {
        assertEquals(200, res.statusCode(), res.request().uri() + ": " + res.body());
        valid(PRICE, res.body());
        return json.readTree(res.body());
    }

    JsonNode error(HttpResponse<String> res, int status) throws Exception {
        assertEquals(status, res.statusCode(), res.request().uri() + ": " + res.body());
        valid(ERROR, res.body());
        return json.readTree(res.body());
    }
}
